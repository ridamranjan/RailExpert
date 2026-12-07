package com.re.railexpert.screen.track

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import android.os.SystemClock
import android.telephony.CellInfo
import android.telephony.CellInfoGsm
import android.telephony.CellInfoLte
import android.telephony.CellInfoNr
import android.telephony.CellInfoWcdma
import android.telephony.TelephonyManager
import android.telephony.CellIdentityNr
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.location.LocationListenerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.security.MessageDigest
import kotlin.coroutines.resume
import kotlin.math.roundToInt

internal enum class TrackingMode(val label: String, val glyph: TrackGlyph) {
    NTES("NTES", TrackGlyph.WIFI), CELL("Cell Tower", TrackGlyph.CELL), GPS("GPS", TrackGlyph.GPS);

    fun next(): TrackingMode = entries[(ordinal + 1) % entries.size]
}

internal data class DevicePosition(val latitude: Double, val longitude: Double)

internal data class DeviceReading(
    val status: String,
    val position: DevicePosition? = null,
    val stationCode: String? = null,
    val speedKmh: Int? = null,
    val canLearn: Boolean = false
)

internal fun Context.hasPreciseLocation(): Boolean =
    checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

@Composable
internal fun rememberDeviceReading(train: SampleTrain, mode: TrackingMode, learning: Boolean, refresh: Int): DeviceReading? {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentTrain by rememberUpdatedState(train)
    var reading by remember(train.number, mode) { mutableStateOf<DeviceReading?>(null) }
    LaunchedEffect(context, lifecycle, train.number, mode, learning, refresh) {
        if (mode == TrackingMode.NTES) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            if (!context.hasPreciseLocation()) {
                reading = DeviceReading("Allow precise location to use ${mode.label}.")
                return@repeatOnLifecycle
            }
            try {
                if (mode == TrackingMode.CELL) {
                    while (true) {
                        val cells = context.servingCells()
                        val station = withContext(Dispatchers.IO) { context.learnedStop(currentTrain, cells) }
                        reading = when {
                            station != null -> DeviceReading("Near ${station.station.name}", stationCode = station.station.code)
                            cells.isEmpty() -> DeviceReading("No serving cell available.")
                            else -> DeviceReading("Serving cell found. Learn this route with GPS to locate it.")
                        }
                        delay(15_000)
                    }
                } else {
                    val gps = launch {
                        context.observeDeviceLocation { fix ->
                            val station = fix.position?.takeIf { fix.canLearn }
                                ?.let { currentTrain.nearestScheduledStop(it, 250f) }
                            reading = if (station != null) fix.copy(
                                status = "${fix.status} near ${station.station.name}", stationCode = station.station.code
                            ) else fix
                        }
                    }
                    val learner = if (learning) launch {
                        while (true) {
                            val readingBeforeScan = reading
                            val station = readingBeforeScan?.stationCode
                            if (station != null) {
                                val cells = try {
                                    context.servingCells()
                                } catch (_: SecurityException) {
                                    emptyList()
                                } catch (_: UnsupportedOperationException) {
                                    emptyList()
                                }
                                if (reading?.stationCode == station) withContext(Dispatchers.IO) {
                                    context.learnCells(currentTrain.number, station, cells)
                                }
                            }
                            delay(15_000)
                        }
                    } else null
                    gps.join()
                    learner?.cancel()
                }
            } catch (_: SecurityException) {
                reading = DeviceReading("Precise location permission is required.")
            } catch (_: UnsupportedOperationException) {
                reading = DeviceReading("${mode.label} is unavailable on this device.")
            } finally {
                if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) reading = null
            }
        }
    }
    return reading
}

@SuppressLint("MissingPermission")
private suspend fun Context.observeDeviceLocation(publish: (DeviceReading) -> Unit) {
    val manager = getSystemService(LocationManager::class.java)
    val providers = listOf(LocationManager.GPS_PROVIDER, "fused", LocationManager.NETWORK_PROVIDER)
        .filter { manager != null && it in manager.allProviders }
    if (manager == null || providers.isEmpty()) {
        publish(DeviceReading("Device location is unavailable."))
        return
    }
    val fixes = mutableMapOf<String, Location>()
    val listeners = mutableListOf<LocationListenerCompat>()
    val started = SystemClock.elapsedRealtime()
    fun publishBest() {
        val best = selectDeviceFix(fixes.values, SystemClock.elapsedRealtimeNanos())
        val label = when {
            best == null && providers.none(manager::isProviderEnabled) -> "Turn on device location to use GPS."
            best == null && SystemClock.elapsedRealtime() - started >= 20_000 ->
                "No location fix yet. Try near a window or outdoors."
            best == null -> "Waiting for a location fix…"
            best.provider == LocationManager.GPS_PROVIDER && best.accuracy <= 100f -> "Device GPS"
            best.provider != LocationManager.NETWORK_PROVIDER && best.accuracy <= 100f -> "Device location"
            else -> "Approximate device location"
        }
        publish(if (best == null) DeviceReading(label) else DeviceReading(
            label,
            DevicePosition(best.latitude, best.longitude),
            speedKmh = best.speed.takeIf {
                best.provider != LocationManager.NETWORK_PROVIDER && best.accuracy <= 100f &&
                    best.hasSpeed() && it.isFinite() && it >= 0
            }?.let { (it * 3.6).roundToInt() },
            canLearn = best.provider != LocationManager.NETWORK_PROVIDER && best.accuracy <= 100f
        ))
    }

    try {
        for (provider in providers) {
            val listener = object : LocationListenerCompat {
                override fun onLocationChanged(location: Location) {
                    fixes[provider] = location
                    publishBest()
                }

                override fun onProviderEnabled(provider: String) = publishBest()
                override fun onProviderDisabled(provider: String) {
                    fixes.remove(provider)
                    publishBest()
                }
            }
            try {
                manager.requestLocationUpdates(provider, if (provider == LocationManager.GPS_PROVIDER) 1_000L else 5_000L,
                    0f, listener, Looper.getMainLooper())
                listeners += listener
                if (manager.isProviderEnabled(provider)) manager.getLastKnownLocation(provider)?.let { fixes[provider] = it }
            } catch (_: IllegalArgumentException) {
                // Continue with the other device location providers.
            }
        }
        while (true) {
            publishBest()
            delay(2_000)
        }
    } catch (_: SecurityException) {
        publish(DeviceReading("Precise location permission is required."))
    } finally {
        listeners.forEach(manager::removeUpdates)
    }
}

internal fun selectDeviceFix(fixes: Collection<Location>, nowNanos: Long): Location? {
    val fresh = fixes.filter {
        val age = (nowNanos - it.elapsedRealtimeNanos) / 1_000_000
        val maxAge = if (it.provider == LocationManager.GPS_PROVIDER) 15_000 else 60_000
        age in 0L..maxAge.toLong() && it.hasAccuracy() && it.accuracy in 0f..2_000f
    }
    return fresh.minWithOrNull(compareBy<Location>(
        {
            when {
                it.provider == LocationManager.GPS_PROVIDER && it.accuracy <= 100f -> 0
                it.provider != LocationManager.NETWORK_PROVIDER && it.accuracy <= 100f -> 1
                else -> 2
            }
        },
        { it.accuracy },
        { -it.elapsedRealtimeNanos }
    ))
}

internal fun SampleTrain.nearestScheduledStop(position: DevicePosition, maxMeters: Float): TrackStop? {
    var best: TrackStop? = null
    var distance = maxMeters
    val meters = FloatArray(1)
    for (stop in route) {
        if (stop.intermediate || stop.latitude == null || stop.longitude == null) continue
        Location.distanceBetween(position.latitude, position.longitude, stop.latitude, stop.longitude, meters)
        if (meters[0] < distance) {
            best = stop
            distance = meters[0]
        }
    }
    return best
}

@SuppressLint("MissingPermission")
private suspend fun Context.servingCells(): List<String> {
    val manager = getSystemService(TelephonyManager::class.java) ?: return emptyList()
    val cells = if (Build.VERSION.SDK_INT >= 29) {
        withTimeoutOrNull(5_000) {
            suspendCancellableCoroutine<List<CellInfo>> { continuation ->
                manager.requestCellInfoUpdate(mainExecutor, object : TelephonyManager.CellInfoCallback() {
                    override fun onCellInfo(cellInfo: MutableList<CellInfo>) {
                        if (continuation.isActive) continuation.resume(cellInfo)
                    }

                    override fun onError(errorCode: Int, detail: Throwable?) {
                        if (continuation.isActive) continuation.resume(emptyList())
                    }
                })
            }
        }
    } else null
    return (cells ?: withContext(Dispatchers.IO) { manager.allCellInfo.orEmpty() })
        .filter { it.isRegistered && (SystemClock.elapsedRealtimeNanos() - it.timeStamp) in 0L..60_000_000_000L }
        .mapNotNull(::cellFingerprint).distinct()
}

@Suppress("DEPRECATION")
private fun cellFingerprint(cell: CellInfo): String? {
    val fields = when {
        cell is CellInfoLte -> cell.cellIdentity.run { listOf("lte", mcc, mnc, tac, ci) }
        cell is CellInfoWcdma -> cell.cellIdentity.run { listOf("wcdma", mcc, mnc, lac, cid) }
        cell is CellInfoGsm -> cell.cellIdentity.run { listOf("gsm", mcc, mnc, lac, cid) }
        Build.VERSION.SDK_INT >= 29 && cell is CellInfoNr -> (cell.cellIdentity as CellIdentityNr).run {
            listOf("nr", mccString, mncString, tac, nci)
        }
        else -> return null
    }
    if (fields.drop(1).any { it == null || it == Int.MAX_VALUE || it == Long.MAX_VALUE }) return null
    return MessageDigest.getInstance("SHA-256").digest(fields.joinToString("/").toByteArray())
        .joinToString("") { "%02x".format(it) }
}

private fun Context.routeCells(number: String) = File(noBackupFilesDir, "rail-cells-$number")

private fun File.readCells(): Map<String, String> = if (exists()) runCatching {
    readLines().mapNotNull { row ->
        val fields = row.split(' ', limit = 2)
        if (fields.size == 2) fields[0] to fields[1] else null
    }.toMap()
}.getOrDefault(emptyMap()) else emptyMap()

private fun Context.learnedStop(train: SampleTrain, cells: List<String>): TrackStop? {
    val learned = routeCells(train.number).readCells()
    val station = cells.mapNotNull { learned[it]?.takeUnless { code -> code == "-" } }
        .distinct().singleOrNull() ?: return null
    return train.route.firstOrNull { !it.intermediate && it.station.code == station }
}

private fun Context.learnCells(number: String, station: String, cells: List<String>) {
    if (cells.isEmpty()) return
    val file = routeCells(number)
    val learned = file.readCells().toMutableMap()
    cells.forEach { cell ->
        val previous = learned[cell]
        learned[cell] = if (previous == null || previous == station) station else "-"
    }
    runCatching {
        val atomic = android.util.AtomicFile(file)
        val output = atomic.startWrite()
        try {
            val rows = learned.entries.toList().takeLast(1_000)
            output.write(rows.joinToString("\n") { "${it.key} ${it.value}" }.toByteArray())
            atomic.finishWrite(output)
        } catch (failure: java.io.IOException) {
            atomic.failWrite(output)
            throw failure
        }
    }
}
