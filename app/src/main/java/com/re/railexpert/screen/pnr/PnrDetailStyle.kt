package com.re.railexpert.screen.pnr

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

internal enum class DetailMark { CLOCK, SEAT, TRAIN, JOURNEY, TICKET, PASSENGERS }

@Composable
internal fun PnrAccentCard(
    base: Color,
    ink: Color,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    val light = base.luminance() > .4f
    val gradient = Brush.linearGradient(listOf(
        (if (light) Color.White else ink).copy(alpha = .10f).compositeOver(base),
        base,
        ink.copy(alpha = if (light) .10f else .08f).compositeOver(base)
    ))
    CompositionLocalProvider(LocalContentColor provides ink) {
        Column(
            Modifier.fillMaxWidth().clip(shape).background(gradient)
                .border(1.dp, ink.copy(alpha = .19f), shape).padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
    }
}

@Composable
internal fun PnrDetailCard(content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surfaceContainerLow),
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
internal fun DetailIcon(mark: DetailMark, container: Color, foreground: Color, compact: Boolean = false) {
    Surface(color = container, contentColor = foreground, shape = RoundedCornerShape(13.dp)) {
        Box(Modifier.size(if (compact) 30.dp else 48.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(if (compact) 17.dp else 25.dp)) {
                val u = size.width / 24
                val stroke = 1.8f * u
                fun point(x: Int, y: Int) = Offset(x * u, y * u)
                fun line(x: Int, y: Int, endX: Int, endY: Int) =
                    drawLine(foreground, point(x, y), point(endX, endY), stroke, StrokeCap.Round)
                when (mark) {
                    DetailMark.CLOCK -> {
                        drawCircle(foreground, 9 * u, center, style = Stroke(stroke))
                        line(12, 6, 12, 12)
                        line(12, 12, 16, 14)
                    }
                    DetailMark.SEAT -> {
                        line(7, 3, 9, 14)
                        line(9, 14, 19, 14)
                        line(10, 14, 10, 20)
                        line(18, 14, 18, 20)
                        line(7, 20, 20, 20)
                    }
                    DetailMark.JOURNEY -> {
                        drawCircle(foreground, 2.5f * u, point(5, 6), style = Stroke(stroke))
                        drawCircle(foreground, 2.5f * u, point(19, 18), style = Stroke(stroke))
                        line(8, 6, 15, 6)
                        line(15, 6, 15, 12)
                        line(15, 12, 8, 12)
                        line(8, 12, 8, 18)
                        line(8, 18, 16, 18)
                    }
                    DetailMark.TICKET -> {
                        drawRoundRect(foreground, point(3, 6), Size(18 * u, 12 * u),
                            androidx.compose.ui.geometry.CornerRadius(2 * u), style = Stroke(stroke))
                        line(14, 7, 14, 9)
                        line(14, 11, 14, 13)
                        line(14, 15, 14, 17)
                        line(6, 12, 10, 12)
                    }
                    DetailMark.PASSENGERS -> {
                        drawCircle(foreground, 3 * u, point(9, 7), style = Stroke(stroke))
                        drawArc(foreground, 180f, 180f, false, point(3, 12), Size(12 * u, 10 * u), style = Stroke(stroke))
                        drawArc(foreground, -90f, 180f, false, point(13, 4), Size(6 * u, 6 * u), style = Stroke(stroke))
                        drawArc(foreground, -90f, 90f, false, point(13, 12), Size(8 * u, 10 * u), style = Stroke(stroke))
                    }
                    DetailMark.TRAIN -> {
                        drawRoundRect(foreground, point(5, 3), Size(14 * u, 15 * u),
                            androidx.compose.ui.geometry.CornerRadius(3 * u), style = Stroke(stroke))
                        line(5, 10, 19, 10)
                        line(12, 4, 12, 10)
                        line(9, 18, 6, 22)
                        line(15, 18, 18, 22)
                        drawCircle(foreground, u, point(9, 14))
                        drawCircle(foreground, u, point(15, 14))
                    }
                }
            }
        }
    }
}

internal data class PnrBadgePalette(val base: Color, val ink: Color)

@Composable
internal fun passengerPalette(current: Boolean): PnrBadgePalette {
    val dark = MaterialTheme.colorScheme.surface.luminance() < .35f
    return when {
        current && dark -> PnrBadgePalette(Color(0xFF173D2B), Color(0xFFA8EDB9))
        current -> PnrBadgePalette(Color(0xFFDCF5E3), Color(0xFF185B32))
        dark -> PnrBadgePalette(Color(0xFF472627), Color(0xFFFFB8B9))
        else -> PnrBadgePalette(Color(0xFFFCE4E5), Color(0xFF8D252D))
    }
}
