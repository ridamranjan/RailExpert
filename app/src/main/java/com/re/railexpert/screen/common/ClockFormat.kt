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
}

internal val LocalClockFormat = staticCompositionLocalOf { ClockFormat.HOUR_24 }

@Composable
internal fun railwayTime(time: TemporalAccessor, withSeconds: Boolean = false): String =
    LocalClockFormat.current.format(time, withSeconds)

@Composable
internal fun timetableTime(time: String?): String =
    if (time == null) "—" else if (LocalClockFormat.current == ClockFormat.HOUR_24) time
    else runCatching { ClockFormat.HOUR_12.format(LocalTime.parse(time)) }.getOrDefault(time)
