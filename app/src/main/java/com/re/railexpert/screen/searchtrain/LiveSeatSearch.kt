package com.re.railexpert.screen.searchtrain

import androidx.compose.runtime.mutableStateMapOf
import com.re.railexpert.backend.api.SeatApi
import com.re.railexpert.backend.api.TrackApi
import com.re.railexpert.backend.api.seatClasses
import com.re.railexpert.data.station.StationEntry
import com.re.railexpert.screen.track.SampleTrain
import com.re.railexpert.screen.track.TrackStop
import com.re.railexpert.screen.track.trackClock
import com.re.railexpert.screen.track.trackValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import org.json.JSONObject
import java.io.IOException
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale

private const val AvailabilityLifetime = 5 * 60 * 1_000L
private val boardingDates = listOf(DateTimeFormatter.ISO_LOCAL_DATE,
    DateTimeFormatter.ofPattern("d-M-uuuu", Locale.ROOT).withResolverStyle(ResolverStyle.STRICT))

internal data class SeatSchedule(val classes: List<String>, val originDays: String, val boardingDay: Int?) {
    fun runsOn(boarding: LocalDate): Boolean {
        if (boardingDay == null || !originDays.matches(Regex("[01]{7}"))) return true
        val origin = boarding.minusDays((boardingDay - 1).toLong())
        return originDays[origin.dayOfWeek.value - 1] == '1'
    }
}

internal data class SeatResult(val quote: MockSeat?, val checkedAt: Long, val message: String? = null)
private data class SeatKey(val train: String, val cabin: String, val date: LocalDate)
private data class ScheduleFailure(val at: Long, val exception: Exception)

internal class LiveSeatSearch(
    private val railway: TrackApi,
    private val seats: SeatApi,
    private val from: StationEntry,
    private val to: StationEntry,
    private val quota: SeatQuota
) {
    private val connections = Semaphore(3)
    private val scheduleLocks = mutableMapOf<String, Mutex>()
    private val seatLocks = mutableMapOf<Pair<String, String>, Mutex>()
    private val schedules = mutableStateMapOf<String, SeatSchedule>()
    private val scheduleFailures = mutableMapOf<String, ScheduleFailure>()
    private val quotes = mutableStateMapOf<SeatKey, SeatResult>()
    private val failures = mutableStateMapOf<SeatKey, SeatResult>()

    suspend fun journeys(): List<SeatJourney> {
        val rows = railway.between(from.canonicalCode, to.canonicalCode)
        return (0 until rows.length()).mapNotNull { index ->
            val row = rows.optJSONObject(index) ?: return@mapNotNull null
            val number = row.trackValue("train_no")
            if (!number.matches(Regex("[0-9]{5}")) ||
                row.trackValue("from_stn_code") != from.canonicalCode ||
                row.trackValue("to_stn_code") != to.canonicalCode) return@mapNotNull null
            val segmentClasses = row.trackValue("classes_of_travel")
            val classes = segmentClasses.split(',').map { it.trim().uppercase(Locale.ROOT) }.toSet()
            SeatJourney(
                SampleTrain(number, row.trackValue("train_name").ifBlank { number }, emptyList()),
                TrackStop(from, null, trackClock(row.trackValue("from_time"))),
                TrackStop(to, trackClock(row.trackValue("to_time")), null),
                seatClasses.filter { it in classes },
                row.trackValue("travel_time").ifBlank { null },
                segmentClassesKnown = segmentClasses.isNotBlank()
            )
        }.distinctBy { it.train.number }
    }

    fun knownSchedule(journey: SeatJourney): SeatSchedule? = schedules[journey.train.number]

    suspend fun schedule(journey: SeatJourney, refreshSince: Long = 0): SeatSchedule {
        val number = journey.train.number
        return scheduleLocks.getOrPut(number, ::Mutex).withLock {
            schedules[number]?.let { return@withLock it }
            scheduleFailures[number]?.let {
                if (it.at >= refreshSince && System.currentTimeMillis() - it.at < 60_000) throw it.exception
            }
            try {
                val response = connections.withPermit { railway.info(number) }
                val info = response.getJSONObject("trainInfo")
                if (info.trackValue("train_no") != number) throw IOException("A different train was returned.")
                val route = response.getJSONArray("route")
                val stops = (0 until route.length()).mapNotNull(route::optJSONObject)
                val boarding = stops.indexOfFirst { it.trackValue("stnCode") == from.canonicalCode }
                val arrival = stops.indexOfFirst { it.trackValue("stnCode") == to.canonicalCode }
                val cabins = info.optJSONArray("classes")?.let { rows ->
                    (0 until rows.length()).map { rows.optString(it).trim().uppercase(Locale.ROOT) }.toSet()
                }
                val schedule = if (boarding >= 0 && arrival > boarding) {
                    SeatSchedule(bookableClasses(cabins, journey.classes.takeIf { journey.segmentClassesKnown }),
                        info.trackValue("running_days"), stops[boarding].optInt("day").takeIf { it > 0 })
                } else SeatSchedule(emptyList(), "", null)
                schedules[number] = schedule
                scheduleFailures.remove(number)
                schedule
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                scheduleFailures[number] = ScheduleFailure(System.currentTimeMillis(), failure)
                throw failure
            }
        }
    }

    fun result(journey: SeatJourney, cabin: String, date: LocalDate): SeatResult? {
        val key = SeatKey(journey.train.number, cabin, date)
        val result = quotes[key]
        val failure = failures[key]
        return if (failure != null && result != null) result.copy(message = failure.message) else failure ?: result
    }

    fun summary(date: LocalDate): MockSeatStatus? =
        quotes.asSequence().filter { it.key.date == date }.mapNotNull { it.value.quote?.status }.minOrNull()

    suspend fun check(journey: SeatJourney, cabin: String, date: LocalDate, refreshSince: Long) {
        val number = journey.train.number
        val key = SeatKey(number, cabin, date)
        seatLocks.getOrPut(number to cabin, ::Mutex).withLock {
            val current = failures[key] ?: quotes[key]
            val now = System.currentTimeMillis()
            if (current != null && current.checkedAt >= refreshSince && now - current.checkedAt < AvailabilityLifetime) {
                return@withLock
            }
            try {
                val verified = schedule(journey, refreshSince)
                if (cabin !in verified.classes || !verified.runsOn(date)) return@withLock
                val data = connections.withPermit { seats.availability(number, from.canonicalCode, to.canonicalCode,
                    date, cabin, quota.name) }
                val checkedAt = System.currentTimeMillis()
                val returned = data?.seatQuotes().orEmpty()
                for ((reportedDate, quote) in returned) {
                    val reportedKey = key.copy(date = reportedDate)
                    quotes[reportedKey] = SeatResult(quote, checkedAt)
                    failures.remove(reportedKey)
                }
                if (date !in returned) {
                    failures[key] = SeatResult(null, checkedAt, "No availability reported for this date.")
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                failures[key] = SeatResult(null, System.currentTimeMillis(),
                    (failure as? IOException)?.message ?: "Could not read seat availability.")
            }
        }
    }

    suspend fun checkSummary(journeys: List<SeatJourney>, date: LocalDate, refreshSince: Long) {
        val cutoff = maxOf(System.currentTimeMillis() - AvailabilityLifetime, refreshSince)
        if (quotes.any { it.key.date == date && it.value.checkedAt >= cutoff }) return
        for (journey in journeys) {
            val schedule = try {
                schedule(journey, refreshSince)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                continue
            }
            val cabin = schedule.classes.firstOrNull()
            if (cabin != null && schedule.runsOn(date)) {
                check(journey, cabin, date, refreshSince)
                return
            }
        }
    }
}

internal fun bookableClasses(timetable: Set<String>?, segment: List<String>?): List<String> =
    seatClasses.filter { cabin -> (timetable != null || segment != null) &&
        (timetable == null || cabin in timetable) && (segment == null || cabin in segment) }

internal fun JSONObject.seatQuotes(): Map<LocalDate, MockSeat> {
    val fare = optJSONObject("fare")?.trackValue("totalFare")?.takeIf { it.toBigDecimalOrNull() != null }
    val rows = getJSONArray("availability")
    return (0 until rows.length()).mapNotNull { index ->
        val row = rows.optJSONObject(index) ?: return@mapNotNull null
        val dateText = row.trackValue("date")
        val date = boardingDates.firstNotNullOfOrNull { runCatching { LocalDate.parse(dateText, it) }.getOrNull() }
            ?: return@mapNotNull null
        val raw = row.trackValue("status")
        val label = row.trackValue("availabilityText").ifBlank { raw }
        val status = seatStatus(label) ?: seatStatus(raw) ?: MockSeatStatus.UNKNOWN
        val chance = row.optInt("predictionPercentage", -1).takeIf { it in 0..100 }
            ?: Regex("""(?<![\d.-])(\d{1,3})\s*%""").find(row.trackValue("prediction"))?.groupValues?.get(1)
                ?.toIntOrNull()?.takeIf { it in 0..100 }
        date to MockSeat(status, label.ifBlank { status.dateLabel }, fare, chance)
    }.toMap()
}

private fun seatStatus(text: String): MockSeatStatus? {
    val value = text.uppercase(Locale.ROOT).replace(Regex("""[\s_/-]+"""), "")
    val kind = value.takeWhile { !it.isDigit() }
    return when {
        kind.startsWith("REGRET") || kind in setOf("NOTAVAILABLE", "UNAVAILABLE", "CANCELLED", "TRAINCANCELLED",
            "CLOSED", "BOOKINGCLOSED", "CHARTPREPARED", "NA", "NOTBOOKABLE", "TRAINNOTRUNNING", "NOSERVICE") ->
            MockSeatStatus.UNAVAILABLE
        kind in setOf("AVAILABLE", "AVAIL", "AVL", "CNF", "CONFIRMED", "CONFIRM") -> when (value.drop(kind.length).toIntOrNull()) {
            0 -> MockSeatStatus.UNAVAILABLE
            in 1..5 -> MockSeatStatus.FEW
            else -> MockSeatStatus.AVAILABLE
        }
        kind == "RAC" || kind == "RESERVATIONAGAINSTCANCELLATION" -> MockSeatStatus.RAC
        kind.endsWith("WL") || kind in setOf("WAITLIST", "WAITLISTED", "WAITINGLIST") -> MockSeatStatus.WAITLIST
        else -> null
    }
}
