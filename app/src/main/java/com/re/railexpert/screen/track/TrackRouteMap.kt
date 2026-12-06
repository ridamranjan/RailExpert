package com.re.railexpert.screen.track

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp

@Composable
internal fun TrackRouteMap(train: SampleTrain, currentIndex: Int, modifier: Modifier = Modifier) {
    var zoom by rememberSaveable { mutableFloatStateOf(1f) }
    var panX by rememberSaveable { mutableFloatStateOf(0f) }
    var panY by rememberSaveable { mutableFloatStateOf(0f) }
    val transform = rememberTransformableState { zoomChange, panChange, _ ->
        zoom = (zoom * zoomChange).coerceIn(1f, 5f)
        if (zoom > 1f) {
            panX = (panX + panChange.x).coerceIn(-900f, 900f)
            panY = (panY + panChange.y).coerceIn(-900f, 900f)
        } else {
            panX = 0f
            panY = 0f
        }
    }
    val colors = MaterialTheme.colorScheme
    val surface = colors.surface
    val grid = colors.outlineVariant.copy(alpha = .45f)
    val active = colors.primary
    val future = colors.outline
    val current = train.route[currentIndex]
    val labelColor = colors.onSurface
    val measurer = rememberTextMeasurer()

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Route map", style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold, color = colors.onBackground)
            Text("Schematic", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
        }
        Text("● Scheduled stop   · Intermediate station", color = colors.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall)
        Box(
            Modifier.weight(1f).fillMaxWidth().clip(RoundedCornerShape(17.dp)).background(surface)
                .transformable(transform).semantics {
                    contentDescription = "Sample route map from ${train.route.first().station.name} to " +
                        "${train.route.last().station.name}. Current location ${current.station.name}."
                }
        ) {
            Canvas(Modifier.fillMaxSize().graphicsLayer {
                scaleX = zoom
                scaleY = zoom
                translationX = panX
                translationY = panY
            }) {
                for (line in 1..7) {
                    val x = size.width * line / 8
                    val y = size.height * line / 8
                    drawLine(grid, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                    drawLine(grid, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                }
                val points = train.route.mapIndexed { index, _ ->
                    val fraction = index.toFloat() / train.route.lastIndex
                    val wave = floatArrayOf(.22f, .36f, .32f, .55f, .64f, .49f, .62f, .70f)
                    Offset(size.width * (.12f + .76f * fraction), size.height * wave[index % wave.size])
                }
                val path = Path().apply {
                    moveTo(points.first().x, points.first().y)
                    points.drop(1).forEach { lineTo(it.x, it.y) }
                }
                drawPath(path, future, style = Stroke(3.dp.toPx()))
                points.take(currentIndex + 1).zipWithNext { start, end ->
                    drawLine(active, start, end, 3.dp.toPx())
                }
                points.forEachIndexed { index, point ->
                    val radius = if (train.route[index].intermediate) 3.dp else 5.dp
                    drawCircle(if (index <= currentIndex) active else future, radius.toPx(), point)
                    if (index == 0 || index == train.route.lastIndex || index == currentIndex || zoom >= 2f) {
                        val label = measurer.measure(train.route[index].station.code, TextStyle(color = labelColor, fontSize = 10.sp))
                        val left = (point.x - label.size.width / 2f).coerceIn(0f, (size.width - label.size.width).coerceAtLeast(0f))
                        drawText(label, topLeft = Offset(left, (point.y - label.size.height - 8.dp.toPx()).coerceAtLeast(0f)))
                    }
                    if (index == currentIndex) {
                        drawCircle(active.copy(alpha = .32f), 13.dp.toPx(), point)
                        drawCircle(active, 7.dp.toPx(), point, style = Stroke(2.dp.toPx()))
                    }
                }
            }
        }
        Text("${train.route.first().station.code} → ${train.route.last().station.code} · Near ${current.station.name}",
            color = colors.onBackground, style = MaterialTheme.typography.bodySmall)
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            OutlinedButton(
                { zoom = (zoom / 1.5f).coerceAtLeast(1f); if (zoom == 1f) { panX = 0f; panY = 0f } },
                enabled = zoom > 1f, modifier = Modifier.semantics { contentDescription = "Zoom out" }
            ) { Text("−") }
            OutlinedButton({ zoom = (zoom * 1.5f).coerceAtMost(5f) }, enabled = zoom < 5f,
                modifier = Modifier.semantics { contentDescription = "Zoom in" }) { Text("+") }
            OutlinedButton({ zoom = 1f; panX = 0f; panY = 0f }) { Text("Fit route") }
        }
    }
}
