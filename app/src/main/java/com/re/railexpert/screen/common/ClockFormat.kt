package com.re.railexpert.screen.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAccessor
import java.util.Locale

internal enum class ClockFormat(val label: String, val sample: String, private val pattern: String) {
    HOUR_24("24-hour", "20:35", "HH:mm"),
    HOUR_12("12-hour", "8:35 PM", "h:mm a");

    private val minutes = DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH)
    private val seconds = DateTimeFormatter.ofPattern(pattern.replace("mm", "mm:ss"), Locale.ENGLISH)

    fun format(time: TemporalAccessor, withSeconds: Boolean = false): String =
        (if (withSeconds) seconds else minutes).format(time)

    fun formatText(value: String, includeSeconds: Boolean = true): String {
        val text = stripRailwayZoneLabel(value)
        return clockToken.replace(text) { token ->
            if (durationSuffix.containsMatchIn(text.substring(token.range.last + 1)) ||
                durationPrefix.containsMatchIn(text.substring(0, token.range.first))) return@replace token.value
            val (hour, minute, second, meridiem) = token.destructured
            val rawHour = hour.toInt()
            val displayHour = if (meridiem.isEmpty()) rawHour else {
                if (rawHour !in 1..12) return@replace token.value
                rawHour % 12 + if (meridiem.equals("PM", ignoreCase = true)) 12 else 0
            }
            format(LocalTime.of(displayHour, minute.toInt(), second.toIntOrNull() ?: 0), includeSeconds && second.isNotEmpty())
        }
    }
}

private val clockToken = Regex(
    """(?<![\d:])([01]?\d|2[0-3]):([0-5]\d)(?::([0-5]\d))?(?:\s*([ap]m)\b)?(?![\d:])""",
    RegexOption.IGNORE_CASE
)
private val durationSuffix = Regex(
    """^\s*(?:(?:hrs?\.?|hours?|mins?\.?|minutes?)\s+)?(?:late|early|delay)\b""", RegexOption.IGNORE_CASE
)
private val durationPrefix = Regex(
    """\b(?:duration|running time|late by|early by|delay(?:ed)?\s+(?:by|of))\s*[:·]?\s*$""", RegexOption.IGNORE_CASE
)
private val railwayZoneLabel = Regex("""[ \t]*(?:\(\s*IST\s*\)|(?<!\p{L})IST\b)""", RegexOption.IGNORE_CASE)

internal fun stripRailwayZoneLabel(value: String): String = railwayZoneLabel.replace(value, "").trimEnd()

internal val LocalClockFormat = staticCompositionLocalOf { ClockFormat.HOUR_24 }

@Composable
internal fun railwayTime(time: TemporalAccessor, withSeconds: Boolean = false): String =
    LocalClockFormat.current.format(time, withSeconds)

@Composable
internal fun timetableTime(time: String?): String =
    time?.let { LocalClockFormat.current.formatText(it) } ?: "—"

@Composable
internal fun railwayTextTime(value: String): String = LocalClockFormat.current.formatText(value)
