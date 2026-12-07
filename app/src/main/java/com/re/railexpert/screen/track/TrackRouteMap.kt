package com.re.railexpert.screen.track

import android.content.res.AssetManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import kotlin.math.cos
import kotlin.math.hypot

internal data class MapPoint(val lon: Double, val lat: Double)
private data class StateOutline(val name: String, val rings: List<List<MapPoint>>, val label: MapPoint)

internal fun TrackStop.mapPoint(): MapPoint? {
    val lon = longitude?.takeIf { it in 67.0..98.0 } ?: return null
    val lat = latitude?.takeIf { it in 6.0..38.0 } ?: return null
    return MapPoint(lon, lat)
}

internal fun routeMapConnections(stops: List<TrackStop>, points: List<MapPoint?>): List<Boolean> =
    points.zipWithNext().mapIndexed { index, (from, to) ->
        if (from == null || to == null) return@mapIndexed false
        val railKm = stops[index + 1].distance - stops[index].distance
        // Rail distance is rounded and some feeds omit it. Allow for both endpoint precision and rounding.
        val eastWest = (to.lon - from.lon) * cos(Math.toRadians((from.lat + to.lat) / 2))
        val directKm = 111.2 * hypot(eastWest, to.lat - from.lat)
        railKm <= 0 || directKm <= railKm * 1.25 + 12
    }

// Approximate coordinates for the UI fixtures. The marker is a sample station, never a live fix.
private val samplePoints = mapOf(
    "BBS" to MapPoint(85.84, 20.27), "LGTR" to MapPoint(85.81, 20.24),
    "RTN" to MapPoint(85.76, 20.19), "KUR" to MapPoint(85.71, 20.15),
    "BALU" to MapPoint(85.20, 19.73), "BAM" to MapPoint(84.79, 19.31),
    "PSA" to MapPoint(84.42, 18.77), "VSKP" to MapPoint(83.29, 17.72),
    "BZA" to MapPoint(80.62, 16.52), "CSMT" to MapPoint(72.84, 18.94),
    "SHM" to MapPoint(88.31, 22.56), "SRC" to MapPoint(88.29, 22.58),
    "KGP" to MapPoint(87.32, 22.34), "CTC" to MapPoint(85.91, 20.47),
    "NDLS" to MapPoint(77.22, 28.64), "TKJ" to MapPoint(77.24, 28.62),
    "AGC" to MapPoint(77.99, 27.16), "GWL" to MapPoint(78.19, 26.22)
)

private fun loadOutlines(assets: AssetManager): List<StateOutline> {
    val json = JSONArray(assets.open("railway/india-states.json").bufferedReader().use { it.readText() })
    return List(json.length()) { index ->
        val state = json.getJSONArray(index)
        val polygons = state.getJSONArray(1)
        val rings = List(polygons.length()) { polygon ->
            val ring = polygons.getJSONArray(polygon)
            List(ring.length()) { vertex ->
                val point = ring.getJSONArray(vertex)
                MapPoint(point.getDouble(0), point.getDouble(1))
            }
        }.filter { it.size >= 3 }
        val main = rings.maxBy { it.size }
        StateOutline(state.getString(0), rings,
            MapPoint(main.map(MapPoint::lon).average(), main.map(MapPoint::lat).average()))
    }
}

@Composable
internal fun TrackRouteMap(train: SampleTrain, currentIndex: Int, modifier: Modifier = Modifier,
                           devicePosition: DevicePosition? = null, cellPosition: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val positions = remember(train) {
        train.route.map { stop ->
            if (train.live == null && train.timetable == null) samplePoints[stop.station.canonicalCode]
            else stop.mapPoint()
        }
    }
    val connections = remember(train.route, positions) { routeMapConnections(train.route, positions) }
    val geographic = positions.filterNotNull().distinct().size >= 2
    OutlinedCard(modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Route map", style = MaterialTheme.typography.titleMedium)
                if (!geographic) Text("Route coordinates unavailable", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            }
            TrackMapPlot(train, currentIndex, positions, connections, geographic, devicePosition, Modifier.weight(1f))
            if (geographic && connections.any { !it }) {
                Text("Some sections have no reliable route coordinates.", style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant)
            }
            Text("State boundaries · geoBoundaries / DataMeet (CC BY 2.5 IN)",
                style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MapEndpoint("Start", train.route.first().station.label, Modifier.weight(1f))
                MapEndpoint("End", train.route.last().station.label, Modifier.weight(1f), end = true)
            }
            val current = train.route.getOrNull(currentIndex)
            if (current != null) {
                val label = when {
                    cellPosition -> "Learned cell location"
                    train.live != null -> "Reported position"
                    else -> "Sample reported position"
                }
                Text("$label · ${current.station.name}", style = MaterialTheme.typography.bodySmall, color = colors.primary)
            }
        }
    }
}

@Composable
private fun MapEndpoint(title: String, station: String, modifier: Modifier, end: Boolean = false) {
    Column(modifier, horizontalAlignment = if (end) Alignment.End else Alignment.Start) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(station, textAlign = if (end) TextAlign.End else TextAlign.Start, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun TrackMapPlot(
    train: SampleTrain, currentIndex: Int, positions: List<MapPoint?>, connections: List<Boolean>, geographic: Boolean,
    devicePosition: DevicePosition?, modifier: Modifier
) {
    val colors = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val assets = LocalContext.current.assets
    val outlines by produceState(emptyList<StateOutline>(), assets) {
        value = withContext(Dispatchers.IO) { runCatching { loadOutlines(assets) }.getOrDefault(emptyList()) }
    }
    var zoom by rememberSaveable { mutableFloatStateOf(1f) }
    var panX by rememberSaveable { mutableFloatStateOf(0f) }
    var panY by rememberSaveable { mutableFloatStateOf(0f) }

    var viewport by remember { mutableStateOf(IntSize.Zero) }
    val indiaBounds = remember(outlines) {
        outlines.flatMap { it.rings }.flatten().ifEmpty {
            listOf(MapPoint(68.0, 6.5), MapPoint(98.0, 37.0))
        }
    }
    val density = androidx.compose.ui.platform.LocalDensity.current
    val mapSize = Size(viewport.width.toFloat(), viewport.height.toFloat())
    val margin = with(density) { 22.dp.toPx() }.coerceAtMost(minOf(mapSize.width, mapSize.height) / 4)
    val projection = remember(indiaBounds, mapSize, margin) { projectRoute(indiaBounds, mapSize, margin) }
    val statePaths = remember(outlines, projection) {
        outlines.map { state ->
            Path().apply {
                state.rings.forEach { ring ->
                    val first = projection(ring.first())
                    moveTo(first.x, first.y)
                    for (point in ring.drop(1)) {
                        val pixel = projection(point)
                        lineTo(pixel.x, pixel.y)
                    }
                    close()
                }
            }
        }
    }

    fun applyTransform(target: Float, offset: Offset, width: Float, height: Float) {
        zoom = target
        panX = offset.x.coerceIn(-width * (target - 1f) / 2, width * (target - 1f) / 2)
        panY = offset.y.coerceIn(-height * (target - 1f) / 2, height * (target - 1f) / 2)
    }

    fun fit() {
        val points = positions.filterNotNull().map(projection)
        if (!geographic || viewport == IntSize.Zero) {
            applyTransform(1f, Offset.Zero, mapSize.width, mapSize.height)
            return
        }
        val left = points.minOf { it.x }
        val right = points.maxOf { it.x }
        val top = points.minOf { it.y }
        val bottom = points.maxOf { it.y }
        val target = minOf(
            (mapSize.width - 2 * margin) / (right - left).coerceAtLeast(1f),
            (mapSize.height - 2 * margin) / (bottom - top).coerceAtLeast(1f)
        ).coerceIn(1f, 32f)
        val midpoint = Offset((left + right) / 2, (top + bottom) / 2)
        val center = Offset(mapSize.width / 2, mapSize.height / 2)
        applyTransform(target, (center - midpoint) * target, mapSize.width, mapSize.height)
    }

    fun zoomButton(multiplier: Float) {
        val target = (zoom * multiplier).coerceIn(1f, 32f)
        applyTransform(target, Offset(panX, panY) * (target / zoom), mapSize.width, mapSize.height)
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(14.dp)).background(colors.surfaceContainerHigh).onSizeChanged { viewport = it }
                .semantics { contentDescription = "Train route map. Drag to pan and pinch to zoom." }
                .pointerInput(Unit) {
                    detectTransformGestures { origin, drag, factor, _ ->
                        val updated = (zoom * factor).coerceIn(1f, 32f)
                        val pivot = origin - Offset(size.width / 2f, size.height / 2f)
                        val ratio = updated / zoom
                        val offset = pivot + (Offset(panX, panY) - pivot) * ratio + drag
                        applyTransform(updated, offset, size.width.toFloat(), size.height.toFloat())
                    }
                }
        ) {
            fun transform(point: MapPoint) = center + (projection(point) - center) * zoom + Offset(panX, panY)
            withTransform({
                translate(panX, panY)
                scale(zoom, zoom, pivot = center)
            }) {
                statePaths.forEach { path ->
                    drawPath(path, colors.surfaceVariant)
                    drawPath(path, colors.outline, style = Stroke(.65.dp.toPx() / zoom))
                }
            }
            val stations = positions.map { it?.let(::transform) }
            if (geographic) {
                val route = Path().apply {
                    stations.forEachIndexed { index, point ->
                        if (point != null) {
                            if (connections.getOrNull(index - 1) == true) lineTo(point.x, point.y)
                            else moveTo(point.x, point.y)
                        }
                    }
                }
                drawPath(route, colors.surface, style = Stroke(7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(route, colors.primary, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            stations.forEachIndexed { index, point ->
                val station = train.route[index]
                if (point != null && !station.intermediate && point.x in 0f..size.width && point.y in 0f..size.height) {
                    drawCircle(colors.surface, 5.dp.toPx(), point)
                    drawCircle(colors.primary, 3.5.dp.toPx(), point)
                }
            }
            val half = 4.5.dp.toPx()
            stations.lastOrNull()?.takeUnless { train.route.last().intermediate }?.let { end ->
                drawRoundRect(colors.primary, end - Offset(half, half), Size(half * 2, half * 2), CornerRadius(2.dp.toPx()))
            }
            val drawnLabels = mutableListOf<Rect>()
            val labelStyle = TextStyle(color = colors.onSurfaceVariant, fontSize = 9.sp)
            outlines.forEach { state ->
                val measured = measurer.measure(state.name, labelStyle, maxLines = 1)
                val label = transform(state.label) - Offset(measured.size.width / 2f, measured.size.height / 2f)
                val bounds = Rect(label, Size(measured.size.width.toFloat(), measured.size.height.toFloat()))
                if (bounds.left >= 0 && bounds.top >= 0 && bounds.right <= size.width &&
                    bounds.bottom <= size.height && drawnLabels.none { it.overlaps(bounds) }) {
                    drawText(measured, topLeft = label)
                    drawnLabels.add(bounds)
                }
            }
            val devicePoint = devicePosition?.let { transform(MapPoint(it.longitude, it.latitude)) }
            val position = devicePoint ?: stations.getOrNull(currentIndex)
                ?.takeUnless { train.route[currentIndex].intermediate }
            position?.let {
                val pin = position - Offset(0f, 13.dp.toPx())
                drawLine(trackingLate, position, pin, 3.dp.toPx(), StrokeCap.Round)
                drawCircle(colors.surface, 9.dp.toPx(), pin)
                drawCircle(trackingLate, 7.dp.toPx(), pin)
                drawCircle(Color.Black, 2.5.dp.toPx(), pin)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ zoomButton(.5f) }, enabled = zoom > 1f,
                modifier = Modifier.semantics { contentDescription = "Zoom out" }) { Text("−") }
            OutlinedButton({ zoomButton(2f) }, enabled = zoom < 32f,
                modifier = Modifier.semantics { contentDescription = "Zoom in" }) { Text("+") }
            OutlinedButton(::fit) { Text(if (geographic) "Fit route" else "Reset map") }
        }
    }
}

private fun projectRoute(route: List<MapPoint>, viewport: Size, margin: Float): (MapPoint) -> Offset {
    val west = route.minOf(MapPoint::lon)
    val east = route.maxOf(MapPoint::lon)
    val south = route.minOf(MapPoint::lat)
    val north = route.maxOf(MapPoint::lat)
    val longitudeRatio = cos(Math.toRadians((north + south) * .5))
    val width = ((east - west) * longitudeRatio).coerceAtLeast(.05)
    val height = (north - south).coerceAtLeast(.05)
    val scale = minOf((viewport.width - margin * 2).coerceAtLeast(1f) / width,
        (viewport.height - margin * 2).coerceAtLeast(1f) / height)
    return { point ->
        Offset(
            viewport.width * .5f + ((point.lon - (east + west) * .5) * longitudeRatio * scale).toFloat(),
            viewport.height * .5f - ((point.lat - (north + south) * .5) * scale).toFloat()
        )
    }
}
