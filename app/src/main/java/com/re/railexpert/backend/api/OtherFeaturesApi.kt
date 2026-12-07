package com.re.railexpert.backend.api

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.io.IOException
import java.time.Instant
import java.time.ZoneId

internal data class RailwayReport(val data: JSONObject, val checkedAt: Long)

internal class OtherFeaturesApi(private val railway: TrackApi) {
    private val amenitiesLock = Mutex()
    private val disruptionsLock = Mutex()
    private var disruptions: RailwayReport? = null
    private var lastDisruptionFailure: Pair<Long, Exception>? = null

    suspend fun trainDelays(number: String): JSONObject {
        require(number.matches(Regex("[0-9]{5}")))
        return railway.get("/trains/$number/delays") as? JSONObject
            ?: throw IOException("No delay history was reported for train $number.")
    }

    suspend fun amenities(context: Context, station: String, refresh: Boolean): RailwayReport = amenitiesLock.withLock {
        require(station.matches(Regex("[A-Z0-9]+")))
        val preferences = context.getSharedPreferences("station_amenities", Context.MODE_PRIVATE)
        readAmenities(preferences, station)?.let { cached ->
            val age = System.currentTimeMillis() - cached.checkedAt
            if (!refresh && age in 0 until 7 * 24 * 60 * 60_000L) return@withLock cached
        }
        val report = fetch("/stations/$station/amenities")
        preferences.edit().putString(station, JSONObject().put("data", report.data)
            .put("checkedAt", report.checkedAt).toString()).apply()
        report
    }

    suspend fun cancellations(refresh: Boolean): RailwayReport = disruptionsLock.withLock {
        val now = System.currentTimeMillis()
        disruptions?.let { cached ->
            val age = now - cached.checkedAt
            val maxAge = if (refresh) 2 * 60_000L else 10 * 60_000L
            if (age in 0 until maxAge && sameRailwayDay(now, cached.checkedAt)) return@withLock cached
        }
        lastDisruptionFailure?.let { (failedAt, failure) ->
            if (now - failedAt in 0 until 60_000L) throw failure
        }
        try {
            val report = fetch("/trains/cancelled")
            if (listOf("fullyCancelledTrains", "partiallyCancelledTrains", "divertedTrains", "rescheduledTrains")
                    .none { report.data.optJSONArray(it) != null }) {
                throw IOException("The cancelled train list could not be read.")
            }
            disruptions = report
            lastDisruptionFailure = null
            report
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            lastDisruptionFailure = System.currentTimeMillis() to failure
            throw failure
        }
    }

    private suspend fun fetch(path: String): RailwayReport {
        val payload = railway.get(path) as? JSONObject ?: throw IOException("RailKit has no report for this enquiry.")
        return RailwayReport(payload, System.currentTimeMillis())
    }

    private fun readAmenities(preferences: SharedPreferences, station: String): RailwayReport? =
        preferences.getString(station, null)?.let { stored ->
            runCatching {
                val json = JSONObject(stored)
                RailwayReport(json.getJSONObject("data"), json.getLong("checkedAt"))
            }.getOrNull()
        }
}

internal fun sameRailwayDay(first: Long, second: Long): Boolean {
    val ist = ZoneId.of("Asia/Kolkata")
    return Instant.ofEpochMilli(first).atZone(ist).toLocalDate() ==
        Instant.ofEpochMilli(second).atZone(ist).toLocalDate()
}
