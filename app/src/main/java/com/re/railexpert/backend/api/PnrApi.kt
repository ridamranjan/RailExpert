package com.re.railexpert.backend.api

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

internal class PnrApi(private val endpoint: URL, private val token: String? = null) {
    suspend fun check(pnr: String): PnrSnapshot = withContext(Dispatchers.IO) {
        require(pnr.matches(Regex("[0-9]{10}")))
        val url = if (token == null) endpoint else URL(endpoint, pnr)
        val connection = url.openConnection() as HttpURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 5_000
            connection.readTimeout = 20_000
            if (token == null) {
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "text/plain")
                connection.outputStream.use { it.write(pnr.toByteArray(Charsets.US_ASCII)) }
            } else {
                connection.setRequestProperty("Authorization", "Bearer $token")
            }
            when (connection.responseCode) {
                200 -> Unit
                400, 404 -> throw PnrCheckFailure("No reservation found for this PNR.")
                429 -> throw PnrCheckFailure("The PNR service has reached its quota. Try again later.")
                else -> throw PnrCheckFailure("The PNR service is unavailable. Try again later.")
            }
            val envelope = connection.inputStream.bufferedReader().use { JSONObject(it.readText()) }
            val snapshot = envelope.optJSONObject("data")?.let(::PnrSnapshot)
            if (!envelope.optBoolean("success") || snapshot?.isValidFor(pnr) != true) {
                throw PnrCheckFailure("The PNR service returned incomplete reservation details.")
            }
            snapshot
        } finally {
            connection.disconnect()
        }
    }
}

internal class PnrCheckFailure(message: String) : IOException(message)

internal class PnrSnapshot(private val data: JSONObject) {
    fun encode(): String = data.toString()

    fun isValidFor(pnr: String): Boolean =
        field("pnr") == pnr && trainNumber.matches(Regex("[0-9]{5}")) &&
            trainName.isNotBlank() && passengers.isNotEmpty() &&
            passengers.all { it.current.isNotBlank() }

    fun field(name: String): String {
        val journey = data.optJSONObject("journey")
        val booking = data.optJSONObject("booking")
        val value = when (name) {
            "dateOfJourney", "arrivalDate", "departureTime", "arrivalTime", "duration", "quota" ->
                journey.text(name)
            "journeyClass" -> journey.text("class")
            "boardingPoint" -> journey?.optJSONObject("boardingPoint").stationName()
            "reservationUpto" -> journey?.optJSONObject("reservationUpto").stationName()
            "chartStatus" -> data.optJSONObject("chart").text("status")
            "bookingFare" -> booking.text("fare")
            "bookingDate", "ticketFare", "ticketType" -> booking.text(name)
            else -> ""
        }
        return value.ifBlank { data.text(name) }
    }

    val trainNumber get() = data.optJSONObject("train").text("number").ifBlank { field("trainNumber") }
    val trainName get() = data.optJSONObject("train").text("name").ifBlank { field("trainName") }
    val source get() = station("source")
    val destination get() = station("destination")

    val sourceCode get() = stationCode("source")
    val destinationCode get() = stationCode("destination")

    private fun stationCode(key: String): String {
        val station = data.optJSONObject("journey")?.optJSONObject(key)
        return station.text("code").ifBlank { station.text("stationCode") }
            .ifBlank { field("${key}StationCode") }
            .ifBlank { field("${key}Code") }
            .ifBlank {
                Regex("""\(([A-Z][A-Z0-9]{1,5})\)\s*$""").find(station(key))?.groupValues?.get(1).orEmpty()
            }
    }

    private fun station(key: String): String =
        data.optJSONObject("journey")?.optJSONObject(key).stationName()
            .ifBlank { field("${key}StationName").ifBlank { field("${key}Station") } }
    val passengers: List<PnrPassenger>
        get() {
            val rows = data.optJSONArray("passengers") ?: return emptyList()
            return (0 until rows.length()).mapNotNull { index ->
                val row = rows.optJSONObject(index) ?: return@mapNotNull null
                PnrPassenger(
                    row.optInt("serialNumber", index + 1),
                    row.optJSONObject("booking").passengerStatus().ifBlank { row.text("bookingStatus") },
                    row.optJSONObject("current").passengerStatus().ifBlank { row.text("currentStatus") }
                )
            }
        }
}

private fun JSONObject?.text(key: String): String =
    if (this == null || isNull(key)) "" else optString(key)

private fun JSONObject?.stationName(): String = text("name").ifBlank { text("code") }

private fun JSONObject?.passengerStatus(): String =
    text("details").ifBlank {
        listOf(text("status"), text("coach"), text("berthNo").takeUnless { it == "0" }.orEmpty(), text("berthCode"))
            .filter { it.isNotBlank() }.joinToString(" · ")
    }

internal data class PnrPassenger(val number: Int, val booking: String, val current: String)
