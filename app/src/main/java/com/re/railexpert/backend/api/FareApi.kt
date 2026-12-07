package com.re.railexpert.backend.api

import org.json.JSONObject
import java.io.IOException
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

internal class FareApi(private val railway: TrackApi) {
    suspend fun quote(number: String, from: String, to: String, date: LocalDate, cabin: String, quota: String): JSONObject {
        require(number.matches(Regex("[0-9]{5}")) && from.matches(stationCode) && to.matches(stationCode))
        require(cabin in seatClasses && quota in setOf("GN", "TQ", "LD", "SS"))
        val day = date.format(requestDate)
        val result = railway.get("/fare/$number/$day/$from/$to/$cabin/$quota") as? JSONObject
            ?: throw IOException("No fare was reported for this selection.")
        if (result.optString("trainNo") != number || result.optString("from") != from ||
            result.optString("to") != to || result.optString("class") != cabin) {
            throw IOException("RailKit returned a fare for a different journey.")
        }
        return result
    }

    private companion object {
        val stationCode = Regex("[A-Z0-9]+")
        val requestDate = DateTimeFormatter.ofPattern("dd-MM-uuuu", Locale.ROOT)
    }
}
