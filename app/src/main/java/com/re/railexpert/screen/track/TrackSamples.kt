package com.re.railexpert.screen.track

internal data class TrackStation(val code: String, val name: String) {
    val label get() = "$name ($code)"
    fun matches(query: String): Boolean = name.contains(query, ignoreCase = true) || code.contains(query, ignoreCase = true)
}

internal data class TrackStop(
    val station: TrackStation,
    val arrival: String?,
    val departure: String?,
    val day: Int = 1,
    val platform: String? = null,
    val intermediate: Boolean = false,
    val distance: Int = 0
)

internal data class SampleTrain(val number: String, val name: String, val route: List<TrackStop>) {
    val label get() = "$number · $name"
    fun matches(query: String): Boolean = number.contains(query) || name.contains(query, ignoreCase = true)

    fun serves(from: String, to: String): Boolean {
        val start = route.indexOfFirst { it.station.code == from && !it.intermediate }
        val end = route.indexOfFirst { it.station.code == to && !it.intermediate }
        return start >= 0 && end > start
    }
}

private val bhubaneswar = TrackStation("BBS", "Bhubaneswar")
private val khurdaRoad = TrackStation("KUR", "Khurda Road")
private val balugaon = TrackStation("BALU", "Balugaon")
private val brahmapur = TrackStation("BAM", "Brahmapur")
private val palasa = TrackStation("PSA", "Palasa")
private val visakhapatnam = TrackStation("VSKP", "Visakhapatnam")
private val vijayawada = TrackStation("BZA", "Vijayawada")
private val cuttack = TrackStation("CTC", "Cuttack")
private val kharagpur = TrackStation("KGP", "Kharagpur")
private val shalimar = TrackStation("SHM", "Shalimar")
private val mumbai = TrackStation("CSMT", "Mumbai CSMT")
private val newDelhi = TrackStation("NDLS", "New Delhi")
private val agra = TrackStation("AGC", "Agra Cantt")
private val gwalior = TrackStation("GWL", "Gwalior")

internal val trackTrains = listOf(
    SampleTrain("11020", "Konark Express", listOf(
        TrackStop(bhubaneswar, null, "15:20", platform = "1"),
        TrackStop(TrackStation("LGTR", "Lingaraj Temple Road"), "15:27", "15:27", intermediate = true, distance = 5),
        TrackStop(TrackStation("RTN", "Retang"), "15:34", "15:34", intermediate = true, distance = 12),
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
        TrackStop(TrackStation("SRC", "Santragachi"), "15:24", "15:24", intermediate = true, distance = 5),
        TrackStop(kharagpur, "16:39", "16:44", platform = "3", distance = 113),
        TrackStop(cuttack, "20:28", "20:33", distance = 417),
        TrackStop(bhubaneswar, "21:05", "21:10", distance = 444),
        TrackStop(khurdaRoad, "21:33", "21:38", distance = 463),
        TrackStop(brahmapur, "23:20", "23:25", distance = 610),
        TrackStop(visakhapatnam, "03:15", "03:35", day = 2, distance = 882),
        TrackStop(vijayawada, "08:55", null, day = 2, distance = 1231)
    )),
    SampleTrain("12002", "Shatabdi Express", listOf(
        TrackStop(newDelhi, null, "06:00", platform = "1"),
        TrackStop(TrackStation("TKJ", "Tilak Bridge"), "06:07", "06:07", intermediate = true, distance = 4),
        TrackStop(agra, "07:50", "07:55", platform = "2", distance = 195),
        TrackStop(gwalior, "09:13", null, platform = "1", distance = 313)
    )),
    SampleTrain("11019", "Konark Express", listOf(
        TrackStop(mumbai, null, "14:00", platform = "10"),
        TrackStop(vijayawada, "11:40", "11:55", day = 2, distance = 1146),
        TrackStop(visakhapatnam, "17:35", "17:55", day = 2, distance = 1495),
        TrackStop(brahmapur, "21:43", "21:48", day = 2, distance = 1767),
        TrackStop(khurdaRoad, "23:40", "23:45", day = 2, distance = 1914),
        TrackStop(bhubaneswar, "00:05", null, day = 3, distance = 1933)
    ))
)

internal val trackStations = trackTrains.flatMap { train -> train.route.map(TrackStop::station) }
    .distinctBy(TrackStation::code).sortedBy(TrackStation::name)

internal fun resolveTrackStation(input: String): TrackStation? = trackStations.firstOrNull {
    it.code.equals(input.trim(), true) || it.name.equals(input.trim(), true) || it.label.equals(input.trim(), true)
}

internal fun resolveSampleTrain(input: String): SampleTrain? =
    trackTrains.firstOrNull { it.number == input.trim() || it.label.equals(input.trim(), true) }
        ?: trackTrains.filter { it.matches(input.trim()) }.singleOrNull()
