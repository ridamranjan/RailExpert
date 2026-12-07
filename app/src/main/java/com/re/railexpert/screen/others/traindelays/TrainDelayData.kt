package com.re.railexpert.screen.others.traindelays

import com.re.railexpert.screen.track.trackValue
import org.json.JSONObject
import java.io.IOException

internal data class StationDelay(
    val code: String, val name: String, val arrivalMinutes: Double?, val departureMinutes: Double?
)

internal data class TrainDelayReport(
    val trainName: String,
    val period: String,
    val totalRuns: Int?,
    val averageMinutes: Double?,
    val destinationArrivalMinutes: Double?,
    val stations: List<StationDelay>
)

internal fun JSONObject.delayReport(number: String): TrainDelayReport {
    if (trackValue("trainNo") != number) throw IOException("RailKit returned delay history for a different train.")
    val window = optJSONObject("period")
    val summary = optJSONObject("summary")
    val rows = optJSONArray("stations") ?: throw IOException("The station delay history could not be read.")
    val stations = (0 until rows.length()).mapNotNull { index ->
        val item = rows.optJSONObject(index) ?: return@mapNotNull null
        if (item.optBoolean("intermediate") || item.optBoolean("isIntermediate") ||
            !item.optBoolean("isHalt", true) || item.trackValue("type").equals("intermediate", ignoreCase = true)
        ) return@mapNotNull null
        val code = item.trackValue("stationCode").takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val arrival = item.optJSONObject("arrival").finiteMinutes("averageDelayMinutes")
        val departure = item.optJSONObject("departure").finiteMinutes("averageDelayMinutes")
        if (arrival == null && departure == null) return@mapNotNull null
        StationDelay(code, item.trackValue("stationName").ifBlank { code }, arrival, departure)
    }
    return TrainDelayReport(
        trainName = trackValue("trainName"),
        period = listOfNotNull(window?.trackValue("fromDate"), window?.trackValue("toDate"))
            .filter(String::isNotBlank).joinToString(" to "),
        totalRuns = summary?.optInt("totalRuns", -1)?.takeIf { it >= 0 },
        averageMinutes = summary.finiteMinutes("averageDelayMinutes"),
        destinationArrivalMinutes = summary.finiteMinutes("averageDestinationArrivalDelayMinutes"),
        stations = stations
    )
}

private fun JSONObject?.finiteMinutes(key: String): Double? = this?.optDouble(key)?.takeIf(Double::isFinite)
