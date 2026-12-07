package com.re.railexpert.screen.track

import com.re.railexpert.backend.api.TrackApi
import com.re.railexpert.data.station.StationEntry
import org.json.JSONObject
import org.json.JSONArray
import kotlinx.coroutines.CancellationException
import java.io.IOException
import java.time.LocalDate
import java.time.MonthDay
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

internal val trackZone: ZoneId = ZoneId.of("Asia/Kolkata")
private val clockPattern = Regex("""^((?:[01]\d|2[0-3]):[0-5]\d)(?:\s+(\d{2}-[A-Za-z]{3}))?""")
private val stationDate = DateTimeFormatter.ofPattern("dd-MMM", Locale.ENGLISH)

internal fun trackClock(value: String): String? = clockPattern.find(value.trim())?.groupValues?.get(1)

internal class TrackLookup(
    private val api: TrackApi,
    private val timetable: SampleTrain,
    private val origin: LocalDate?
) {
    suspend fun report(): SampleTrain {
        val date = origin ?: return fallback("No usable running schedule was returned.")
        val outsideNtes = date.isBefore(LocalDate.now(trackZone).minusDays(5))
        if (!outsideNtes) {
            val ntes = api.live(timetable.number, date)
            if (ntes != null) return ntes.toTrackRun(timetable.number, date).withTimetableCoordinates(timetable)
        }
        val v2 = try {
            api.live(timetable.number, date, v2 = true)?.toV2TrackRun(timetable.number, date)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            if (!outsideNtes) throw failure
            return fallback("Outside the NTES reporting window. RailKit v2 could not provide a report.")
        }
        return v2?.withTimetableCoordinates(timetable) ?: fallback(if (outsideNtes) "Outside the NTES reporting window. RailKit v2 has no report."
            else "NTES and RailKit v2 have no live report for this run.")
    }

    fun fallback(note: String): SampleTrain = timetable.copy(timetable = TrackTimetable(origin, note))
}

internal fun SampleTrain.withTimetableCoordinates(timetable: SampleTrain): SampleTrain {
    val byStation = timetable.route.associateBy { it.station.canonicalCode }
    return copy(route = route.map { stop ->
        val scheduled = byStation[stop.station.canonicalCode]
        if (stop.mapPoint() == null && scheduled?.mapPoint() != null) {
            stop.copy(latitude = scheduled.latitude, longitude = scheduled.longitude)
        } else stop
    })
}

internal suspend fun TrackApi.lookup(number: String): TrackLookup {
    val data = info(number)
    val info = data.getJSONObject("trainInfo")
    if (info.trackValue("train_no") != number) throw IOException("RailKit returned a different train.")
    val route = data.getJSONArray("route")
    val stops = List(route.length()) { index ->
        val row = route.getJSONObject(index)
        val code = row.getString("stnCode")
        val coordinates = row.optJSONObject("coordinates")
        TrackStop(
            station = StationEntry(code, row.trackValue("stnName").ifBlank { code }),
            arrival = trackClock(row.trackValue("arrival")),
            departure = trackClock(row.trackValue("departure")),
            day = row.optInt("day", 1).coerceAtLeast(1),
            platform = row.trackValue("platform").takeIf { it.isNotBlank() && it != "0" },
            distance = row.optDouble("distance", 0.0).toInt(),
            latitude = coordinates?.optDouble("latitude")?.takeIf { it.isFinite() && it in -90.0..90.0 },
            longitude = coordinates?.optDouble("longitude")?.takeIf { it.isFinite() && it in -180.0..180.0 }
        )
    }
    if (stops.isEmpty()) throw IOException("RailKit did not return a timetable for this train.")
    val departure = (trackClock(info.trackValue("from_time")) ?: stops.first().departure)
        ?.let(java.time.LocalTime::parse)
    val origin = scheduledOriginDate(info.trackValue("running_days"), departure, java.time.ZonedDateTime.now(trackZone))
    val train = SampleTrain(number, info.trackValue("train_name").ifBlank { number }, stops)
    return TrackLookup(this, train, origin)
}

internal fun scheduledOriginDate(
    runningDays: String,
    departure: java.time.LocalTime?,
    now: java.time.ZonedDateTime
): LocalDate? {
    if (!runningDays.matches(Regex("[01]{7}"))) return null
    val indiaTime = now.withZoneSameInstant(trackZone)
    val today = indiaTime.toLocalDate()
    for (daysAgo in 0L..7L) {
        val date = today.minusDays(daysAgo)
        if (runningDays[date.dayOfWeek.value - 1] == '0') continue
        if (daysAgo == 0L && departure != null && indiaTime.toLocalTime() < departure) continue
        return date
    }
    return null
}

internal fun JSONObject.toTrackRun(number: String, date: LocalDate): SampleTrain {
    val timeline = getJSONArray("timeline")
    var day = 1
    var lastClock: String? = null
    val stops = List(timeline.length()) { index ->
        val row = timeline.getJSONObject(index)
        val arrival = row.optJSONObject("arrival")
        val departure = row.optJSONObject("departure")
        val scheduledArrival = arrival?.trackValue("scheduled").orEmpty()
        val scheduledDeparture = departure?.trackValue("scheduled").orEmpty()
        val clock = trackClock(scheduledArrival) ?: trackClock(scheduledDeparture)
        val stamp = clockPattern.find(scheduledArrival)?.groupValues?.get(2).orEmpty()
            .ifBlank { clockPattern.find(scheduledDeparture)?.groupValues?.get(2).orEmpty() }
        val stampedDay = runCatching {
            val monthDay = MonthDay.parse(stamp, stationDate)
            val candidates = (-1L..1L).map { monthDay.atYear(date.plusYears(it).year) }
            val closest = candidates.minBy { kotlin.math.abs(ChronoUnit.DAYS.between(date, it)) }
            ChronoUnit.DAYS.between(date, closest).toInt() + 1
        }.getOrNull()
        if (stampedDay != null) day = maxOf(day, stampedDay)
        else if (clock != null && lastClock?.let { clock < it } == true) day++
        lastClock = trackClock(scheduledDeparture) ?: clock ?: lastClock

        val code = row.getString("stationCode")
        val coordinates = row.optJSONObject("coordinates")
        TrackStop(
            station = StationEntry(code, row.trackValue("stationName").ifBlank { code }),
            arrival = trackClock(scheduledArrival),
            departure = trackClock(scheduledDeparture),
            day = day,
            platform = row.trackValue("platform").takeIf { it.isNotBlank() && it != "0" },
            intermediate = row.trackValue("type") == "intermediate",
            distance = row.optDouble("distanceKm", 0.0).toInt(),
            observedArrival = trackClock(arrival?.trackValue("actual").orEmpty()),
            observedDeparture = trackClock(departure?.trackValue("actual").orEmpty()),
            latitude = coordinates?.optDouble("latitude")?.takeIf { it.isFinite() && it in -90.0..90.0 },
            longitude = coordinates?.optDouble("longitude")?.takeIf { it.isFinite() && it in -180.0..180.0 }
        )
    }
    if (stops.isEmpty()) throw IOException("NTES did not return a route for this train.")
    val progress = optJSONObject("progress")
    val journeyStatus = progress?.trackValue("journeyStatus").orEmpty()
    val code = trackValue("currentStationCode")
    val index = progress?.optInt("currentStationIndex", -1) ?: -1
    val current = when {
        index in stops.indices && stops[index].station.code == code -> index
        code.isNotBlank() -> stops.indexOfFirst { it.station.code == code }
        else -> index.takeIf { it in stops.indices } ?: -1
    }
    return SampleTrain(number, trackValue("trainName").ifBlank { number }, stops, live = LiveTrackReport(
        date, current, trackValue("statusNote"), trackValue("lastUpdate"), trackValue("trainDelay"), journeyStatus
    ))
}

internal fun JSONObject.toV2TrackRun(number: String, date: LocalDate): SampleTrain? {
    val info = optJSONObject("trainInfo") ?: optJSONArray("trainInfo")?.let { rows ->
        (0 until rows.length()).asSequence().mapNotNull(rows::optJSONObject)
            .firstOrNull { it.trackValue("number") == number }
    } ?: return null
    val reportedDate = listOf(DateTimeFormatter.ISO_LOCAL_DATE, DateTimeFormatter.ofPattern("dd-MM-uuuu", Locale.ROOT),
        DateTimeFormatter.ofPattern("dd-MMM-uuuu", Locale.ENGLISH)).firstNotNullOfOrNull {
        runCatching { LocalDate.parse(trackValue("startDate"), it) }.getOrNull()
    }
    if (reportedDate != date || info.trackValue("number") != number) return null
    val status = trackValue("status")
    val position = optJSONObject("currentLocation")
    val station = position?.trackValue("stnCode").orEmpty()
    val note = trackValue("statusText").ifBlank { position?.trackValue("status").orEmpty() }
    val terminal = status.lowercase(Locale.ROOT) in setOf("cancelled", "canceled", "terminated", "completed")
    if (!terminal && (!optBoolean("isLive", true) || (note.isBlank() && station.isBlank()))) return null
    val route = optJSONArray("route") ?: return null
    val timeline = JSONArray()
    for (index in 0 until route.length()) {
        val row = route.optJSONObject(index) ?: continue
        val code = row.trackValue("stnCode").ifBlank { row.trackValue("stationCode") }
        if (code.isBlank()) continue
        timeline.put(JSONObject().apply {
            put("stationCode", code)
            put("stationName", row.trackValue("stnName"))
            put("type", if (row.optBoolean("isHalt", true)) "stoppage" else "intermediate")
            put("arrival", row.optJSONObject("arrival"))
            put("departure", row.optJSONObject("departure"))
            put("distanceKm", row.trackValue("distanceKm"))
            put("platform", row.trackValue("platform"))
            put("coordinates", row.optJSONObject("coordinates"))
        })
    }
    if (timeline.length() == 0) return null
    val updated = trackValue("lastUpdatedAt")
    val report = JSONObject().apply {
        put("timeline", timeline)
        put("trainName", info.trackValue("name"))
        put("statusNote", note.ifBlank { status })
        put("lastUpdate", updated)
        put("currentStationCode", station)
        put("progress", JSONObject().put("journeyStatus", status))
    }.toTrackRun(number, date)
    return report.copy(live = report.live?.copy(source = "RailKit v2"))
}

internal fun JSONObject.trackValue(key: String): String = if (isNull(key)) "" else optString(key).trim()
