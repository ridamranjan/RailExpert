package com.re.railexpert.backend.api

import org.json.JSONObject
import java.io.IOException
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

internal class SeatApi(private val railway: TrackApi) {
    suspend fun availability(number: String, from: String, to: String, date: LocalDate, cabin: String, quota: String): JSONObject? {
        require(number.matches(Regex("[0-9]{5}")))
        require(from.matches(stationCode) && to.matches(stationCode))
        require(cabin in seatClasses && quota in setOf("GN", "TQ", "LD", "SS"))
        val day = date.format(requestDate)
        val data = railway.get("/seats/$number/$from/$to/$day/$cabin/$quota") ?: return null
        return data as? JSONObject ?: throw IOException("The seat availability response could not be read.")
    }

    private companion object {
        val stationCode = Regex("[A-Z0-9]+")
        val requestDate = DateTimeFormatter.ofPattern("dd-MM-uuuu", Locale.ROOT)
    }
}

internal val seatClasses = listOf("2S", "SL", "3A", "3E", "2A", "1A", "CC", "EC", "EA", "FC", "VS", "CH", "HS", "VC", "VA")
