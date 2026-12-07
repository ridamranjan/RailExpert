package com.re.railexpert.screen.others.farepricecalculator

import com.re.railexpert.backend.api.TrackApi
import com.re.railexpert.backend.api.seatClasses
import com.re.railexpert.data.station.StationEntry
import com.re.railexpert.data.train.TrainEntry
import com.re.railexpert.screen.track.trackTrains
import com.re.railexpert.screen.track.trackValue
import org.json.JSONObject
import java.io.IOException
import java.time.LocalDate
import java.util.Locale

internal enum class FareQuota(val label: String) {
    GN("General"), TQ("Tatkal"), LD("Ladies"), SS("Lower Berth / Senior Citizen")
}

internal data class FareStop(val station: StationEntry, val distance: Int?, val boardingDay: Int? = null)
internal data class FareRoute(
    val train: TrainEntry, val stops: List<FareStop>, val classes: List<String>, val runningDays: String = ""
) {
    fun segment(from: String?, to: String?): Pair<FareStop, FareStop>? {
        val start = stops.indexOfFirst { it.station.canonicalCode == from }
        val end = stops.indexOfLast { it.station.canonicalCode == to }
        return if (start in 0 until end) stops[start] to stops[end] else null
    }

    fun runsOn(boardingDate: LocalDate, stop: FareStop): Boolean {
        val day = stop.boardingDay ?: return true
        if (!runningDays.matches(Regex("[01]{7}"))) return true
        val originDate = boardingDate.minusDays((day - 1).toLong())
        return runningDays[originDate.dayOfWeek.value - 1] == '1'
    }

    fun nextBoardingDate(fromDate: LocalDate, stop: FareStop): LocalDate? =
        (0L..6L).asSequence().map(fromDate::plusDays).firstOrNull { runsOn(it, stop) }
}

internal val sampleFareRoutes = trackTrains.map { train ->
    FareRoute(TrainEntry(train.number, train.name),
        train.route.filterNot { it.intermediate }.map { FareStop(it.station, it.distance) },
        if (train.number == "12002") listOf("CC", "EC") else listOf("SL", "3A", "2A", "1A"))
}

internal suspend fun TrackApi.fareRoute(number: String): FareRoute {
    val data = info(number)
    val info = data.getJSONObject("trainInfo")
    if (info.trackValue("train_no") != number) throw IOException("RailKit returned a different train.")
    val rows = data.getJSONArray("route")
    val stops = (0 until rows.length()).mapNotNull { index ->
        val row = rows.optJSONObject(index) ?: return@mapNotNull null
        val code = row.trackValue("stnCode")
        if (code.isBlank()) return@mapNotNull null
        FareStop(StationEntry(code, row.trackValue("stnName").ifBlank { code }),
            row.trackValue("distance").toIntOrNull(), row.optInt("day").takeIf { it > 0 })
    }
    val classes = info.optJSONArray("prs_classes") ?: info.optJSONArray("classes")
    val published = (0 until (classes?.length() ?: 0)).map { classes?.optString(it)?.uppercase(Locale.ROOT) }.toSet()
    if (stops.size < 2) throw IOException("No usable route was returned for this train.")
    return FareRoute(TrainEntry(number, info.trackValue("train_name").ifBlank { number }),
        stops, seatClasses.filter { it in published }, info.trackValue("running_days"))
}

internal suspend fun TrackApi.fareTrains(from: String, to: String): List<TrainEntry> {
    val rows = between(from, to)
    return (0 until rows.length()).mapNotNull { index ->
        val row = rows.optJSONObject(index) ?: return@mapNotNull null
        val number = row.trackValue("train_no")
        if (!number.matches(Regex("[0-9]{5}")) || row.trackValue("from_stn_code") != from ||
            row.trackValue("to_stn_code") != to) return@mapNotNull null
        TrainEntry(number, row.trackValue("train_name").ifBlank { number })
    }.distinctBy(TrainEntry::number)
}

internal data class FareBreakdown(val lines: List<Pair<String, String>>, val total: String, val distance: Int?)

internal fun JSONObject.fareBreakdown(): FareBreakdown {
    val total = trackValue("totalFare").takeIf { it.toBigDecimalOrNull()?.signum() == 1 }
        ?: throw IOException("RailKit did not return a total fare.")
    val labels = mapOf(
        "baseFare" to "Base fare", "reservation" to "Reservation charge", "superfast" to "Superfast charge",
        "fuelAmount" to "Fuel charge", "concession" to "Concession", "tatkalFare" to "Tatkal charge",
        "gst" to "GST", "otherCharge" to "Other charges", "catering" to "Catering", "dynamicFare" to "Dynamic fare"
    )
    val lines = labels.mapNotNull { (field, label) ->
        val amount = trackValue(field).toBigDecimalOrNull() ?: return@mapNotNull null
        if (amount.signum() == 0) null else label to amount.stripTrailingZeros().toPlainString()
    }
    return FareBreakdown(lines, total, trackValue("distance").toIntOrNull())
}
