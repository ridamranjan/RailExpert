package com.re.railexpert.screen.others.cancelledtrains

import androidx.compose.ui.graphics.Color
import com.re.railexpert.screen.track.trackValue
import com.re.railexpert.screen.common.stripRailwayZoneLabel
import org.json.JSONObject
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

internal enum class DisruptionType(val label: String, val ink: Color, val source: String) {
    FULL("Fully cancelled", Color(0xFFEF5266), "fullyCancelledTrains"),
    PARTIAL("Partially cancelled", Color(0xFFEAB943), "partiallyCancelledTrains"),
    DIVERTED("Diverted", Color(0xFF9A76F0), "divertedTrains"),
    RESCHEDULED("Rescheduled", Color(0xFF24BAA7), "rescheduledTrains")
}

internal data class Disruption(
    val key: String,
    val number: String,
    val name: String,
    val type: DisruptionType,
    val date: String,
    val route: String,
    val details: List<Pair<String, String>>,
    val reportedAt: LocalDateTime? = null
) {
    val label get() = "$number · $name"
    fun matches(query: String): Boolean = label.contains(query, ignoreCase = true) ||
        route.contains(query, ignoreCase = true) || details.any { it.second.contains(query, ignoreCase = true) }
}

private val reportTime = DateTimeFormatter.ofPattern("dd-MM-uuuu HH:mm:ss", Locale.ROOT)

internal fun JSONObject.disruptions(): List<Disruption> = DisruptionType.entries.flatMap { type ->
    val rows = optJSONArray(type.source) ?: return@flatMap emptyList()
    (0 until rows.length()).mapNotNull { index ->
        val row = rows.optJSONObject(index) ?: return@mapNotNull null
        val number = row.trackValue("trainNo").takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val date = row.trackValue("journeyDate")
        val route = row.optJSONObject("route")
        val start = route?.optJSONObject("source")
        val end = route?.optJSONObject("destination")
        val cancelled = row.optJSONObject("cancelledSegment")
        val diversion = row.optJSONObject("diversion")
        val segment = cancelled ?: diversion
        val via = diversion?.optJSONArray("route")
        val reported = row.trackValue("reportedAt")
        val details = listOf(
            "From" to start.stationLabel(), "To" to end.stationLabel(),
            (if (cancelled != null) "Cancelled segment" else "Diversion") to
                routeLabel(segment?.optJSONObject("from").stationLabel(), segment?.optJSONObject("to").stationLabel()),
            "Via" to via?.let { stations ->
                (0 until stations.length()).map { stations.optJSONObject(it).stationLabel() }
                    .filter(String::isNotBlank).joinToString(", ")
            }.orEmpty(),
            "Scheduled departure" to row.trackValue("originalStart"),
            "Revised departure" to row.trackValue("revisedDeparture").ifBlank { row.trackValue("newStartDate") },
            "Notice" to row.trackValue("message"),
            "Reason" to row.trackValue("reason"),
            "Reported" to reported
        ).filter { it.second.isNotBlank() }
        Disruption("$number/$date/${type.name}/$index", number, row.trackValue("trainName"), type, date,
            routeLabel(start.stationCode(), end.stationCode()).ifBlank {
                routeLabel(segment?.optJSONObject("from").stationCode(), segment?.optJSONObject("to").stationCode())
            }, details, runCatching { LocalDateTime.parse(stripRailwayZoneLabel(reported), reportTime) }.getOrNull())
    }
}

private fun JSONObject?.stationCode(): String = this?.trackValue("code").orEmpty()
private fun JSONObject?.stationLabel(): String {
    val code = stationCode()
    val name = this?.trackValue("name").orEmpty()
    return if (code.isNotBlank() && name.isNotBlank()) "$name ($code)" else code.ifBlank { name }
}

private fun routeLabel(start: String, end: String): String =
    listOf(start, end).filter(String::isNotBlank).joinToString(" → ")
