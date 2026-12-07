package com.re.railexpert.screen.others

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.re.railexpert.screen.common.SearchGlyph
import com.re.railexpert.screen.common.SearchIcon

internal enum class OtherFeatureIcon(val darkInk: Long, val lightInk: Long) {
    UPCOMING(0xFF9CE6BE, 0xFF195A40),
    AMENITIES(0xFFA8DDFC, 0xFF1F536C),
    CANCELLATIONS(0xFFFFB9B4, 0xFF893732),
    FARE(0xFFFFD291, 0xFF754812),
    DELAYS(0xFFD5C5FF, 0xFF594482)
}

@Composable
internal fun OtherFeatureCard(title: String, icon: OtherFeatureIcon, open: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val isDark = colors.surface.luminance() < .4f
    val accent = Color(if (isDark) icon.darkInk else icon.lightInk)
    val tintedSurface = accent.copy(alpha = if (isDark) .13f else .08f).compositeOver(colors.surface)
    Surface(
        onClick = open,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = if (isDark) .28f else .20f))
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().heightIn(min = 164.dp)
                .background(Brush.verticalGradient(listOf(tintedSurface, colors.surface)))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(54.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = accent.copy(alpha = .15f).compositeOver(tintedSurface)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        FeatureGlyph(icon, accent, Modifier.size(30.dp))
                    }
                }
                SearchIcon(SearchGlyph.NEXT)
            }
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurface,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
internal fun FeatureGlyph(icon: OtherFeatureIcon, ink: Color, modifier: Modifier = Modifier.size(38.dp)) {
    Canvas(modifier) {
        val u = size.width / 24f
        val stroke = 1.65f * u
        fun at(x: Float, y: Float) = Offset(x * u, y * u)
        fun line(x1: Float, y1: Float, x2: Float, y2: Float) =
            drawLine(ink, at(x1, y1), at(x2, y2), stroke, StrokeCap.Round)
        fun outline(x: Float, y: Float, w: Float, h: Float, radius: Float) =
            drawRoundRect(ink, at(x, y), Size(w * u, h * u), CornerRadius(radius * u), style = Stroke(stroke))
        when (icon) {
            OtherFeatureIcon.UPCOMING -> {
                outline(4f, 3f, 16f, 15f, 4f)
                line(4f, 10f, 20f, 10f)
                line(12f, 4f, 12f, 10f)
                drawCircle(ink, 1.1f * u, at(8f, 14f))
                drawCircle(ink, 1.1f * u, at(16f, 14f))
                line(8f, 18f, 5f, 22f)
                line(16f, 18f, 19f, 22f)
            }
            OtherFeatureIcon.AMENITIES -> {
                line(3f, 9f, 12f, 3f)
                line(12f, 3f, 21f, 9f)
                outline(5f, 9f, 14f, 12f, 1.5f)
                line(3f, 21f, 21f, 21f)
                line(10f, 21f, 10f, 16f)
                line(14f, 21f, 14f, 16f)
                line(10f, 16f, 14f, 16f)
                line(10f, 12f, 14f, 12f)
            }
            OtherFeatureIcon.CANCELLATIONS -> {
                outline(3f, 6f, 18f, 12f, 2f)
                line(6f, 10f, 10f, 10f)
                line(6f, 14f, 9f, 14f)
                line(13f, 10f, 17f, 14f)
                line(17f, 10f, 13f, 14f)
            }
            OtherFeatureIcon.FARE -> {
                outline(5f, 2f, 14f, 20f, 3f)
                outline(8f, 5f, 8f, 4f, .7f)
                for (x in listOf(9f, 15f)) {
                    for (y in listOf(13f, 17f)) drawCircle(ink, .95f * u, at(x, y))
                }
            }
            OtherFeatureIcon.DELAYS -> {
                drawCircle(ink, 8.5f * u, at(12f, 13f), style = Stroke(stroke))
                line(9f, 2f, 15f, 2f)
                line(12f, 2f, 12f, 4.5f)
                line(18.5f, 6.5f, 20.5f, 4.5f)
                line(12f, 8.5f, 12f, 13f)
                line(12f, 13f, 15.5f, 15.5f)
            }
        }
    }
}
