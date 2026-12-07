package com.re.railexpert.screen.track

import com.re.railexpert.data.station.StationEntry

internal data class TrackStop(
    val station: StationEntry,
    val arrival: String?,
    val departure: String?,
    val day: Int = 1,
    val platform: String? = null,
    val intermediate: Boolean = false,
    val distance: Int = 0,
    val observedArrival: String? = null,
    val observedDeparture: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null
)

internal data class SampleTrain(
    val number: String,
    val name: String,
    val route: List<TrackStop>,
    val serviceType: String = "Express",
    val live: LiveTrackReport? = null,
    val timetable: TrackTimetable? = null
) {
    val label get() = "$number · $name"

    fun segment(from: StationEntry, to: StationEntry): Pair<TrackStop, TrackStop>? {
        val start = route.indexOfFirst { it.station.canonicalCode == from.canonicalCode && !it.intermediate }
        val end = route.indexOfFirst { it.station.canonicalCode == to.canonicalCode && !it.intermediate }
        return if (start >= 0 && end > start) route[start] to route[end] else null
    }
}

internal data class TrackTimetable(val originDate: java.time.LocalDate?, val note: String)

internal data class LiveTrackReport(
    val originDate: java.time.LocalDate,
    val currentIndex: Int,
    val status: String,
    val updated: String,
    val delay: String,
    val journeyStatus: String,
    val source: String = "NTES"
)

private val bhubaneswar = StationEntry("BBS", "Bhubaneswar")
private val khurdaRoad = StationEntry("KUR", "Khurda Road")
private val balugaon = StationEntry("BALU", "Balugaon")
private val brahmapur = StationEntry("BAM", "Brahmapur")
private val palasa = StationEntry("PSA", "Palasa")
private val visakhapatnam = StationEntry("VSKP", "Visakhapatnam")
private val vijayawada = StationEntry("BZA", "Vijayawada")
private val cuttack = StationEntry("CTC", "Cuttack")
private val kharagpur = StationEntry("KGP", "Kharagpur")
private val shalimar = StationEntry("SHM", "Shalimar")
private val mumbai = StationEntry("CSMT", "Mumbai CSMT")
private val newDelhi = StationEntry("NDLS", "New Delhi")
private val agra = StationEntry("AGC", "Agra Cantt")
private val gwalior = StationEntry("GWL", "Gwalior")

internal val trackTrains = listOf(
    SampleTrain("11020", "Konark Express", listOf(
        TrackStop(bhubaneswar, null, "15:20", platform = "1"),
        TrackStop(StationEntry("LGTR", "Lingaraj Temple Road"), "15:27", "15:27", intermediate = true, distance = 5),
        TrackStop(StationEntry("RTN", "Retang"), "15:34", "15:34", intermediate = true, distance = 12),
        TrackStop(khurdaRoad, "15:45", "15:50", platform = "3", distance = 19),
        TrackStop(balugaon, "16:32", "16:34", platform = "2", distance = 90),
        TrackStop(brahmapur, "17:08", "17:13", platform = "2", distance = 166),
        TrackStop(palasa, "18:09", "18:11", distance = 240),
        TrackStop(visakhapatnam, "21:35", "21:55", platform = "4", distance = 438),
        TrackStop(vijayawada, "03:30", "03:40", day = 2, distance = 787),
        TrackStop(mumbai, "04:00", null, day = 3, distance = 1933)
    )),
    SampleTrain("12841", "Coromandel Express", listOf(
        TrackStop(shalimar, null, "15:15", platform = "2"),
        TrackStop(StationEntry("SRC", "Santragachi"), "15:24", "15:24", intermediate = true, distance = 5),
        TrackStop(kharagpur, "16:39", "16:44", platform = "3", distance = 113),
        TrackStop(cuttack, "20:28", "20:33", distance = 417),
        TrackStop(bhubaneswar, "21:05", "21:10", distance = 444),
        TrackStop(khurdaRoad, "21:33", "21:38", distance = 463),
        TrackStop(brahmapur, "23:20", "23:25", distance = 610),
        TrackStop(visakhapatnam, "03:15", "03:35", day = 2, distance = 882),
        TrackStop(vijayawada, "08:55", null, day = 2, distance = 1231)
    ), serviceType = "Superfast"),
    SampleTrain("12002", "Shatabdi Express", listOf(
        TrackStop(newDelhi, null, "06:00", platform = "1"),
        TrackStop(StationEntry("TKJ", "Tilak Bridge"), "06:07", "06:07", intermediate = true, distance = 4),
        TrackStop(agra, "07:50", "07:55", platform = "2", distance = 195),
        TrackStop(gwalior, "09:13", null, platform = "1", distance = 313)
    ), serviceType = "Shatabdi"),
    SampleTrain("11019", "Konark Express", listOf(
        TrackStop(mumbai, null, "14:00", platform = "10"),
        TrackStop(vijayawada, "11:40", "11:55", day = 2, distance = 1146),
        TrackStop(visakhapatnam, "17:35", "17:55", day = 2, distance = 1495),
        TrackStop(brahmapur, "21:43", "21:48", day = 2, distance = 1767),
        TrackStop(khurdaRoad, "23:40", "23:45", day = 2, distance = 1914),
        TrackStop(bhubaneswar, "00:05", null, day = 3, distance = 1933)
    ))
)
