package com.re.railexpert.screen.others.upcomingtrains

import com.re.railexpert.screen.track.trackClock
import com.re.railexpert.screen.track.trackValue
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalTime

internal data class BoardTiming(
    val scheduled: String?,
    val expected: String?,
    val delayMinutes: Int?,
    val delayLabel: String?,
    val delayed: Boolean = (delayMinutes ?: 0) > 0
) {
    val showsExpected get() = expected != null && expected != scheduled
    val onTime get() = !delayed && (scheduled == null || !showsExpected) &&
        (delayMinutes == 0 || delayLabel.equals("On time", ignoreCase = true) || scheduled != null && scheduled == expected)

    fun sortTime(anchor: LocalTime): Int {
        val clock = (expected ?: scheduled)?.let(LocalTime::parse) ?: return Int.MAX_VALUE
        val delta = (clock.toSecondOfDay() - anchor.toSecondOfDay()) / 60
        val relative = Math.floorMod(delta + 720, 1_440) - 720
        return relative - if (expected != null && scheduled != null) delayMinutes ?: 0 else 0
    }
}

internal data class BoardTrain(
    val key: String,
    val number: String,
    val name: String,
    val route: String,
    val platform: String?,
    val arrival: BoardTiming?,
    val departure: BoardTiming?,
    val cancelled: Boolean = false
) {
    val delay get() = maxOf(arrival?.delayMinutes ?: 0, departure?.delayMinutes ?: 0)
    val delayed get() = arrival?.delayed == true || departure?.delayed == true
    val onTime get() = !cancelled && !delayed && listOfNotNull(arrival, departure).let { times ->
        times.isNotEmpty() && times.all(BoardTiming::onTime)
    }
}

internal fun JSONArray.boardTrains(): List<BoardTrain> = (0 until length()).mapNotNull { index ->
    val row = optJSONObject(index) ?: return@mapNotNull null
    val number = row.trackValue("trainNo").takeIf { it.isNotBlank() } ?: return@mapNotNull null
    val origin = row.trackValue("sourceName").ifBlank { row.trackValue("source") }
    val destination = row.trackValue("destName").ifBlank { row.trackValue("dest") }
    BoardTrain(
        key = "$number/${row.trackValue("runDate")}/$index",
        number = number,
        name = row.trackValue("trainName").ifBlank { number },
        route = listOf(origin, destination).filter(String::isNotBlank).joinToString(" → "),
        platform = row.trackValue("platform").takeUnless { it in setOf("", "0", "-", "--") },
        arrival = row.optJSONObject("arrival")?.boardTiming(),
        departure = row.optJSONObject("departure")?.boardTiming(),
        cancelled = row.trackValue("cancelled").lowercase() in setOf("true", "yes", "1", "cancelled", "canceled")
    )
}

private val hoursPattern = Regex("""(\d+)\s*(?:hours?|hrs?|h)\b""", RegexOption.IGNORE_CASE)
private val minutesPattern = Regex("""(\d+)\s*(?:minutes?|mins?|m)\b""", RegexOption.IGNORE_CASE)

private val clockDuration = Regex("""^\+?(\d+):([0-5]\d)(?::[0-5]\d)?\s*(?:hours?|hrs?|h)?$""", RegexOption.IGNORE_CASE)

internal fun boardDelayLabel(minutes: Int): String {
    if (minutes <= 0) return "On time"
    val hours = minutes / 60
    val remainder = minutes % 60
    return listOfNotNull(
        hours.takeIf { it > 0 }?.let { if (it == 1) "1 hr" else "$it hrs" },
        remainder.takeIf { it > 0 }?.let { "$it min" }
    ).joinToString(" ") + " late"
}

private fun JSONObject.boardTiming(): BoardTiming? {
    val scheduled = trackClock(trackValue("scheduled"))
    val expected = trackClock(trackValue("actual"))
    if (scheduled == null && expected == null) return null
    val text = trackValue("delay")
    val hours = hoursPattern.find(text)?.groupValues?.get(1)?.toIntOrNull()
    val minutes = minutesPattern.find(text)?.groupValues?.get(1)?.toIntOrNull()
    val duration = clockDuration.matchEntire(text)?.destructured
    val delay = when {
        duration != null -> duration.component1().toIntOrNull()?.let { it * 60 + duration.component2().toInt() }
        hours != null || minutes != null -> (hours ?: 0) * 60 + (minutes ?: 0)
        else -> text.toIntOrNull()
    }
    val delayed = optBoolean("delayed") || (delay ?: 0) > 0
    val label = when {
        delay != null && delay >= 0 -> boardDelayLabel(delay)
        text.isNotBlank() -> text
        !isNull("delayed") && !delayed -> "On time"
        else -> null
    }
    return BoardTiming(scheduled, expected, delay, label, delayed)
}
