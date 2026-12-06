package com.re.railexpert.screen.pnr

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

internal enum class PnrAction(val label: String) {
    ADD("Add PNR"), COPY("Copy PNR"), BIN("Bin"), DELETE("Delete PNR"),
    REFRESH("Refresh status"), RECOVER("Recover PNR"), SETTINGS("Bin retention settings")
}

@Composable
internal fun PnrActionButton(action: PnrAction, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.semantics { contentDescription = action.label }) {
        PnrActionGlyph(action)
    }
}

@Composable
internal fun PnrActionGlyph(action: PnrAction, tintOverride: Color? = null) {
    val tint = tintOverride ?: if (action == PnrAction.DELETE || action == PnrAction.BIN) {
        MaterialTheme.colorScheme.error
    } else LocalContentColor.current
    Canvas(Modifier.size(22.dp)) {
        val unit = size.width / 24
        val stroke = 1.8f * unit
        fun point(x: Int, y: Int) = Offset(x * unit, y * unit)
        fun line(x1: Int, y1: Int, x2: Int, y2: Int) =
            drawLine(tint, point(x1, y1), point(x2, y2), stroke, StrokeCap.Round)
        fun box(x: Int, y: Int, width: Int, height: Int) =
            drawRect(tint, point(x, y), Size(width * unit, height * unit), style = Stroke(stroke))
        when (action) {
            PnrAction.ADD -> {
                line(5, 12, 19, 12)
                line(12, 5, 12, 19)
            }
            PnrAction.COPY -> {
                box(8, 8, 12, 12)
                line(4, 16, 4, 4)
                line(4, 4, 16, 4)
            }
            PnrAction.BIN -> {
                box(5, 8, 14, 12)
                line(3, 8, 21, 8)
                line(9, 5, 15, 5)
                line(10, 11, 10, 17)
                line(14, 11, 14, 17)
            }
            PnrAction.DELETE -> {
                line(4, 7, 20, 7)
                line(9, 4, 15, 4)
                line(9, 4, 9, 7)
                line(15, 4, 15, 7)
                line(6, 7, 8, 21)
                line(18, 7, 16, 21)
                line(8, 21, 16, 21)
                line(12, 11, 12, 17)
            }
            PnrAction.REFRESH -> {
                drawArc(tint, 35f, 300f, false, point(4, 4), Size(16 * unit, 16 * unit),
                    style = Stroke(stroke, cap = StrokeCap.Round))
                line(20, 5, 20, 10)
                line(20, 10, 15, 10)
            }
            PnrAction.SETTINGS -> {
                drawCircle(tint, 6.5f * unit, center, style = Stroke(stroke))
                drawCircle(tint, 2.2f * unit, center, style = Stroke(stroke))
                for (index in 0 until 8) {
                    val angle = index * Math.PI / 4
                    val direction = Offset(kotlin.math.cos(angle).toFloat(), kotlin.math.sin(angle).toFloat())
                    drawLine(tint, center + direction * (7 * unit), center + direction * (9.5f * unit),
                        stroke, StrokeCap.Round)
                }
            }
            PnrAction.RECOVER -> {
                line(16, 6, 8, 6)
                line(8, 6, 12, 2)
                line(8, 6, 12, 10)
                drawArc(tint, -90f, 180f, false, point(9, 6), Size(14 * unit, 14 * unit),
                    style = Stroke(stroke, cap = StrokeCap.Round))
                line(16, 20, 4, 20)
            }
        }
    }
}

@Composable
internal fun PnrPill(label: String) {
    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = CircleShape) {
        Text(label, Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

internal fun copyPnr(context: Context, pnr: String) {
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("PNR", pnr))
}
