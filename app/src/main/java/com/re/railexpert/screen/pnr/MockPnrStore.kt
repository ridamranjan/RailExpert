package com.re.railexpert.screen.pnr

import com.re.railexpert.screen.common.railwayTime
import androidx.compose.runtime.Composable
import android.content.Context
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

internal enum class PnrLocation { ACTIVE, BIN }
internal enum class JourneyPhase(val title: String) {
    ONGOING("Ongoing journeys"), UPCOMING("Upcoming journeys"), PAST("Past journeys")
}

internal data class MockReservation(
    val pnr: String,
    val checkedAt: Long,
    val revision: Int,
    val location: PnrLocation = PnrLocation.ACTIVE,
    val binnedAt: Long = 0,
    val firstCheckedAt: Long = checkedAt
) {
    val departure: ZonedDateTime get() = Instant.ofEpochMilli(firstCheckedAt).atZone(railwayZone)
        .toLocalDate().plusDays(3).atTime(15, 20).atZone(railwayZone)
    val arrival: ZonedDateTime get() = departure.plusDays(2).withHour(4).withMinute(0)

    fun phase(now: ZonedDateTime): JourneyPhase = when {
        now < departure -> JourneyPhase.UPCOMING
        now < arrival -> JourneyPhase.ONGOING
        else -> JourneyPhase.PAST
    }

    val confirmed get() = revision > 0
    val pnrLabel get() = "PNR $pnr"
    val updatedLabel get() = when (revision) {
        0 -> "Initial check"
        1 -> "Refreshed once"
        else -> "Refreshed $revision times"
    }
}

internal val railwayZone: ZoneId = ZoneId.of("Asia/Kolkata")
private val journeyDateFormat = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH)
private val checkedDateFormat = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)

@Composable
internal fun journeyTimeLabel(time: ZonedDateTime): String =
    "${journeyDateFormat.format(time)} · ${railwayTime(time)}"

@Composable
internal fun timeLabel(epochMillis: Long): String {
    val time = Instant.ofEpochMilli(epochMillis).atZone(railwayZone)
    return "${checkedDateFormat.format(time)}, ${railwayTime(time, withSeconds = true)} IST"
}

/** Two-field records from the prior prototype are read as active journeys. */
internal class MockPnrStore(context: Context, private val now: () -> Long = System::currentTimeMillis) {
    private val preferences = context.getSharedPreferences("mock_pnr", Context.MODE_PRIVATE)

    fun all(): List<MockReservation> = preferences.all.keys.mapNotNull(::find)
        .sortedWith(compareByDescending<MockReservation> { it.checkedAt }.thenBy { it.pnr })

    private fun find(pnr: String): MockReservation? {
        val parts = preferences.getString(pnr, null)?.split('/') ?: return null
        val checkedAt = parts.getOrNull(0)?.toLongOrNull() ?: return null
        val revision = parts.getOrNull(1)?.toIntOrNull() ?: return null
        return if (parts.size == 2) {
            MockReservation(pnr, checkedAt, revision)
        } else {
            val location = when (parts.getOrNull(2)) {
                "ACTIVE", "ARCHIVE" -> PnrLocation.ACTIVE
                "BIN" -> PnrLocation.BIN
                else -> return null
            }
            val binnedAt = parts.getOrNull(3)?.toLongOrNull() ?: return null
            val firstCheckedAt = parts.getOrNull(4)?.toLongOrNull() ?: checkedAt
            MockReservation(pnr, checkedAt, revision, location, binnedAt, firstCheckedAt)
        }
    }

    fun check(pnr: String): MockReservation = find(pnr) ?: save(MockReservation(pnr, now(), 0))

    fun refresh(pnr: String) {
        val saved = find(pnr) ?: return
        if (saved.location == PnrLocation.ACTIVE) {
            save(saved.copy(checkedAt = now(), revision = saved.revision + 1))
        }
    }

    fun moveToBin(pnr: String) {
        val saved = find(pnr) ?: return
        if (saved.location != PnrLocation.BIN) save(saved.copy(location = PnrLocation.BIN, binnedAt = now()))
    }

    fun recover(pnr: String) {
        val saved = find(pnr) ?: return
        if (saved.location != PnrLocation.ACTIVE) save(saved.copy(location = PnrLocation.ACTIVE, binnedAt = 0))
    }

    fun purge(pnr: String? = null) {
        val edit = preferences.edit()
        all().filter { it.location == PnrLocation.BIN && (pnr == null || pnr == it.pnr) }
            .forEach { edit.remove(it.pnr) }
        edit.apply()
    }

    fun nextBinCheck(retention: BinRetention): Long {
        val duration = retention.durationMillis ?: return 60_000L
        val oldest = all().filter { it.location == PnrLocation.BIN }.minOfOrNull { it.binnedAt }
            ?: return 60_000L
        return (oldest + duration - now()).coerceIn(1L, 60_000L)
    }

    fun expireBin(retention: BinRetention): Boolean {
        val duration = retention.durationMillis ?: return false
        val cutoff = now() - duration
        val expired = all().filter { it.location == PnrLocation.BIN && it.binnedAt <= cutoff }
        if (expired.isEmpty()) return false
        val edit = preferences.edit()
        expired.forEach { edit.remove(it.pnr) }
        edit.apply()
        return true
    }

    private fun save(reservation: MockReservation): MockReservation {
        val value = "${reservation.checkedAt}/${reservation.revision}/${reservation.location.name}/${reservation.binnedAt}/${reservation.firstCheckedAt}"
        preferences.edit().putString(reservation.pnr, value).apply()
        return reservation
    }
}
