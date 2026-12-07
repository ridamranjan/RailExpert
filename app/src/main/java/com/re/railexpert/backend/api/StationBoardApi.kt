package com.re.railexpert.backend.api

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

internal const val StationBoardLifetime = 15 * 60_000L

internal data class StationBoardReport(val trains: JSONArray, val fetchedAt: Long)

internal class StationBoardApi(private val railway: TrackApi) {
    private val lock = Mutex()
    private val cache = linkedMapOf<String, StationBoardReport>()

    suspend fun board(code: String, refresh: Boolean = false): StationBoardReport = lock.withLock {
        require(code.matches(Regex("[A-Z0-9]+")))
        val now = System.currentTimeMillis()
        cache[code]?.takeIf { !refresh && now - it.fetchedAt in 0 until StationBoardLifetime }
            ?.let { return@withLock it }
        val result = railway.get("/stations/$code/live?hrs=8")
            ?: throw IOException("The station board is unavailable for $code.")
        val trains = (result as? JSONObject)?.optJSONArray("trains")
            ?: throw IOException("The station board response could not be read.")
        val report = StationBoardReport(trains, System.currentTimeMillis())
        cache.remove(code)
        cache[code] = report
        if (cache.size > 32) cache.remove(cache.keys.first())
        report
    }
}
