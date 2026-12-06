package com.re.railexpert.screen.track

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

internal enum class TrackGlyph { BACK, WIFI, CELL, GPS, REFRESH }

@Composable
internal fun TrackIcon(glyph: TrackGlyph) {
    val color = LocalContentColor.current
    Canvas(Modifier.size(24.dp)) {
        val u = size.width / 24f
        fun at(x: Int, y: Int) = Offset(x * u, y * u)
        fun line(x: Int, y: Int, toX: Int, toY: Int) =
            drawLine(color, at(x, y), at(toX, toY), 1.8f * u, StrokeCap.Round)
        fun arc(x: Int, y: Int, diameter: Int, angle: Float, sweep: Float) =
            drawArc(color, angle, sweep, false, at(x, y), Size(diameter * u, diameter * u),
                style = Stroke(1.8f * u, cap = StrokeCap.Round))
        when (glyph) {
            TrackGlyph.BACK -> {
                line(20, 12, 4, 12)
                line(4, 12, 11, 5)
                line(4, 12, 11, 19)
            }
            TrackGlyph.WIFI -> {
                arc(1, 7, 22, 225f, 90f)
                arc(5, 11, 14, 225f, 90f)
                arc(9, 15, 6, 225f, 90f)
                drawCircle(color, 1.4f * u, at(12, 18))
            }
            TrackGlyph.CELL -> {
                line(12, 9, 7, 21)
                line(12, 9, 17, 21)
                line(9, 16, 15, 16)
                line(8, 20, 16, 20)
                drawCircle(color, 1.3f * u, at(12, 7))
                arc(6, 1, 12, 135f, 90f)
                arc(6, 1, 12, -45f, 90f)
            }
            TrackGlyph.GPS -> {
                drawCircle(color, 7f * u, center, style = Stroke(1.8f * u))
                drawCircle(color, 2.5f * u, center)
                line(12, 2, 12, 5)
                line(12, 19, 12, 22)
                line(2, 12, 5, 12)
                line(19, 12, 22, 12)
            }
            TrackGlyph.REFRESH -> {
                arc(4, 4, 16, 27f, 300f)
                line(20, 5, 20, 10)
                line(20, 10, 15, 10)
            }
        }
    }
}

internal enum class StopMarker { TRAIN, DIAMOND, CURRENT, CURRENT_PASS, FLAG }

internal fun DrawScope.drawStopMarker(center: Offset, ink: Color, background: Color, marker: StopMarker) {
    val u = 1.dp.toPx()
    fun at(x: Int, y: Int) = center + Offset(x * u, y * u)
    val detail = Stroke(1.55f * u, cap = StrokeCap.Round)
    drawCircle(background, 10 * u, center)
    when (marker) {
        StopMarker.CURRENT, StopMarker.CURRENT_PASS -> {
            drawCircle(ink, 8 * u, center, style = detail)
            if (marker == StopMarker.CURRENT) {
                drawCircle(ink, 3 * u, center)
                drawLine(ink, at(0, 6), at(0, 10), detail.width, StrokeCap.Round)
            } else {
                drawPath(diamondAt(center, 4 * u), ink, style = detail)
            }
        }
        StopMarker.DIAMOND -> drawPath(diamondAt(center, 5 * u), ink, style = detail)
        StopMarker.FLAG -> {
            drawLine(ink, at(-4, -8), at(-4, 8), detail.width, StrokeCap.Round)
            drawPath(Path().apply {
                moveTo(at(-4, -8).x, at(-4, -8).y)
                lineTo(at(7, -4).x, at(7, -4).y)
                lineTo(at(-4, 0).x, at(-4, 0).y)
                close()
            }, ink)
        }
        StopMarker.TRAIN -> {
            drawRoundRect(ink, at(-6, -7), Size(12 * u, 12 * u), CornerRadius(3 * u))
            drawRoundRect(background, at(-4, -4), Size(8 * u, 4 * u), CornerRadius(u))
            drawCircle(background, u, at(-3, 3))
            drawCircle(background, u, at(3, 3))
            drawLine(ink, at(-4, 5), at(-6, 8), detail.width)
            drawLine(ink, at(4, 5), at(6, 8), detail.width)
        }
    }
}

private fun diamondAt(center: Offset, half: Float) = Path().apply {
    moveTo(center.x, center.y - half)
    lineTo(center.x + half, center.y)
    lineTo(center.x, center.y + half)
    lineTo(center.x - half, center.y)
    close()
}
