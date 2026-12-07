package com.re.railexpert.screen.searchtrain

import com.re.railexpert.data.station.StationEntry
import com.re.railexpert.screen.track.SampleTrain
import com.re.railexpert.screen.track.TrackStop
import com.re.railexpert.screen.track.trackTrains
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

internal val searchRailZone: ZoneId = ZoneId.of("Asia/Kolkata")

internal enum class SeatQuota(val label: String) {
    GN("General"), TQ("Tatkal"), LD("Ladies"), SS("Senior Citizen")
}

internal data class SeatSearch(
    val from: String,
    val to: String,
    val day: LocalDate,
    val quota: SeatQuota
) {
    fun save(): String = listOf(from, to, day.toEpochDay(), quota.name).joinToString("|")

    companion object {
        fun restore(value: String): SeatSearch {
            val (from, to, day, quota) = value.split('|')
            return SeatSearch(from, to, LocalDate.ofEpochDay(day.toLong()), SeatQuota.valueOf(quota))
        }
    }
}

internal data class SeatJourney(
    val train: SampleTrain, val departure: TrackStop, val arrival: TrackStop,
    val classes: List<String> = if (train.number == "12002") listOf("CC", "EC") else listOf("SL", "3A", "2A", "1A"),
    val travelTime: String? = null,
    val segmentClassesKnown: Boolean = false
) {

    val duration: String get() {
        travelTime?.let { return it }
        val start = departure.departure?.let(LocalTime::parse) ?: return "—"
        val end = arrival.arrival?.let(LocalTime::parse) ?: return "—"
        val minutes = (arrival.day - departure.day) * 1_440 + (end.toSecondOfDay() - start.toSecondOfDay()) / 60
        return if (minutes < 0) "—" else if (minutes < 60) "${minutes}m" else "${minutes / 60}h ${minutes % 60}m"
    }
}

internal fun findSeatJourneys(from: StationEntry, to: StationEntry): List<SeatJourney> =
    trackTrains.mapNotNull { train ->
        train.segment(from, to)?.let { (departure, arrival) -> SeatJourney(train, departure, arrival) }
    }

internal enum class MockSeatStatus(val dateLabel: String) {
    AVAILABLE("Available"),
    FEW("Few seats"),
    RAC("RAC"),
    WAITLIST("Waitlist"),
    UNAVAILABLE("Unavailable"),
    UNKNOWN("No data")
}

internal data class MockSeat(val status: MockSeatStatus, val label: String, val fare: String?, val chance: Int?)

internal fun seatPreview(
    journey: SeatJourney, cabin: String, quota: SeatQuota, date: LocalDate, revision: Int
): MockSeat {
    val seed = date.toEpochDay() + journey.train.number.toInt() + journey.classes.indexOf(cabin) * 3 +
        quota.ordinal * 5L + revision
    val type = MockSeatStatus.entries[Math.floorMod(seed, 4L).toInt()]
    val seats = Math.floorMod(seed, 6L).toInt()
    val label = when (type) {
        MockSeatStatus.AVAILABLE -> "Available ${16 + seats}"
        MockSeatStatus.FEW -> "Available ${2 + seats / 2}"
        MockSeatStatus.RAC -> "RAC ${3 + seats}"
        MockSeatStatus.WAITLIST -> "Waitlist ${8 + seats}"
        else -> type.dateLabel
    }
    val baseFare = when (cabin) {
        "SL" -> 615
        "3A" -> 1580
        "2A" -> 2290
        "1A" -> 3630
        "CC" -> 810
        else -> 1475
    }
    return MockSeat(type, label, (baseFare + if (quota == SeatQuota.TQ) 220 else 0).toString(),
        if (type == MockSeatStatus.WAITLIST) 48 + seats * 5 else null)
}
