package com.re.railexpert.screen.pnr

import android.content.SharedPreferences
import java.util.concurrent.TimeUnit

internal enum class RetentionPreset(val days: Int?, val label: String) {
    DAYS_7(7, "7 days"),
    DAYS_15(15, "15 days"),
    DAYS_30(30, "30 days (Default)"),
    DAYS_60(60, "60 days"),
    DAYS_90(90, "90 days"),
    CUSTOM(null, "Custom"),
    NEVER(null, "Never automatically delete")
}

internal enum class DurationUnit(val label: String, val short: String, val max: Int, val seconds: Long) {
    YEARS("Years", "y", 99, 365 * 86_400L),
    MONTHS("Months", "mo", 11, 30 * 86_400L),
    DAYS("Days", "d", 31, 86_400L),
    HOURS("Hours", "h", 23, 3_600L),
    MINUTES("Minutes", "min", 59, 60L),
    SECONDS("Seconds", "s", 59, 1L)
}

internal data class BinRetention(
    val preset: RetentionPreset = RetentionPreset.DAYS_30,
    val parts: List<Int> = listOf(0, 0, 0, 3, 0, 0)
) {
    val durationMillis: Long? get() = when (preset) {
        RetentionPreset.NEVER -> null
        RetentionPreset.CUSTOM -> TimeUnit.SECONDS.toMillis(DurationUnit.entries.sumOf { it.seconds * parts[it.ordinal] })
        else -> TimeUnit.DAYS.toMillis(requireNotNull(preset.days).toLong())
    }

    val shortLabel: String get() = when (preset) {
        RetentionPreset.NEVER -> "Never"
        RetentionPreset.CUSTOM -> DurationUnit.entries.mapNotNull { unit ->
            parts[unit.ordinal].takeIf { it != 0 }?.let { "$it${unit.short}" }
        }.joinToString(" ")
        else -> "${preset.days} days"
    }

    val label: String get() = if (preset == RetentionPreset.CUSTOM) "Custom · $shortLabel" else preset.label

    fun isShorterThan(current: BinRetention): Boolean =
        (durationMillis ?: Long.MAX_VALUE) < (current.durationMillis ?: Long.MAX_VALUE)

    fun save(preferences: SharedPreferences) {
        preferences.edit().putString("binRetention", preset.name)
            .putString("binRetentionParts", parts.joinToString(",")).apply()
    }

    companion object {
        fun load(preferences: SharedPreferences): BinRetention {
            val preset = RetentionPreset.entries.find { it.name == preferences.getString("binRetention", null) }
                ?: RetentionPreset.DAYS_30
            val raw = preferences.getString("binRetentionParts", null)?.split(',')
            val parts = DurationUnit.entries.mapNotNull { unit ->
                raw?.getOrNull(unit.ordinal)?.toIntOrNull()?.takeIf { it in 0..unit.max }
            }
            return if (parts.size == DurationUnit.entries.size && parts.any { it > 0 }) {
                BinRetention(preset, parts)
            } else {
                BinRetention(preset)
            }
        }
    }
}
