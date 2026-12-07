package com.re.railexpert.backend.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URI
import java.time.LocalDate
import java.time.format.DateTimeFormatter

internal class TrackApi(private val origin: URI) {
    suspend fun between(from: String, to: String): JSONArray {
        require(from.matches(stationCode) && to.matches(stationCode))
        val result = get("/trains/between/$from/$to") ?: return JSONArray()
        return result as? JSONArray ?: throw IOException("The train list could not be read.")
    }

    suspend fun live(number: String, date: LocalDate, v2: Boolean = false): JSONObject? {
        require(number.matches(trainNumber))
        val prefix = if (v2) "/v2" else ""
        return get("$prefix/trains/$number/live/${date.format(originDate)}")?.let {
            it as? JSONObject ?: throw IOException("The NTES report could not be read.")
        }
    }

    suspend fun info(number: String): JSONObject {
        require(number.matches(trainNumber))
        return get("/trains/$number/info") as? JSONObject
            ?: throw IOException("No timetable found for this train.")
    }

    internal suspend fun get(path: String): Any? = withContext(Dispatchers.IO) {
        val connection = origin.resolve(path).toURL().openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 5_000
            connection.readTimeout = 20_000
            when (connection.responseCode) {
                200 -> Unit
                404 -> return@withContext null
                400 -> throw IOException("The railway service could not verify this request.")
                429 -> throw IOException("The railway service has reached its quota. Try again later.")
                else -> throw IOException("The railway service is unavailable. Try again later.")
            }
            val body = connection.inputStream.bufferedReader().use { JSONObject(it.readText()) }
            if (!body.optBoolean("success")) throw IOException("The railway response was incomplete.")
            body.get("data")
        } finally {
            connection.disconnect()
        }
    }

    private companion object {
        val stationCode = Regex("[A-Z0-9]+")
        val trainNumber = Regex("[0-9]{5}")
        val originDate = DateTimeFormatter.ofPattern("dd-MM-uuuu", java.util.Locale.ROOT)
    }
}
