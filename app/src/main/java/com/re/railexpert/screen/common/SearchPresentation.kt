package com.re.railexpert.screen.common

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

internal enum class SearchGlyph {
    SEARCH, FILTER, SORT, HISTORY, CLOSE, NEXT, CALENDAR, QUOTA, SEAT, TRAIN, APPEARANCE, SETTINGS, IMPORT, RESET, WARNING
}

@Composable
internal fun SearchIcon(glyph: SearchGlyph, modifier: Modifier = Modifier) {
    val ink = LocalContentColor.current
    Canvas(modifier.size(21.dp)) {
        val scale = size.width / 24f
        val stroke = 1.8f * scale
        fun point(x: Int, y: Int) = Offset(x * scale, y * scale)
        fun line(x: Int, y: Int, toX: Int, toY: Int) =
            drawLine(ink, point(x, y), point(toX, toY), stroke, StrokeCap.Round)
        fun ring(x: Int, y: Int, radius: Int) =
            drawCircle(ink, radius * scale, point(x, y), style = Stroke(stroke))
        when (glyph) {
            SearchGlyph.SEARCH -> { ring(10, 10, 6); line(15, 15, 21, 21) }
            SearchGlyph.FILTER -> {
                line(3, 6, 10, 6); ring(12, 6, 2); line(14, 6, 21, 6)
                line(3, 12, 6, 12); ring(8, 12, 2); line(10, 12, 21, 12)
                line(3, 18, 14, 18); ring(16, 18, 2); line(18, 18, 21, 18)
            }
            SearchGlyph.SORT -> { line(4, 6, 14, 6); line(4, 12, 11, 12); line(4, 18, 8, 18)
                line(18, 5, 18, 19); line(15, 16, 18, 19); line(18, 19, 21, 16) }
            SearchGlyph.HISTORY -> { ring(12, 12, 8); line(12, 7, 12, 12); line(12, 12, 16, 14) }
            SearchGlyph.CLOSE -> { line(7, 7, 17, 17); line(7, 17, 17, 7) }
            SearchGlyph.NEXT -> { line(10, 6, 16, 12); line(16, 12, 10, 18) }
            SearchGlyph.SEAT -> {
                line(6, 4, 8, 15); line(8, 15, 19, 15); line(19, 15, 19, 20)
                line(9, 15, 8, 20); line(12, 12, 19, 12)
            }
            SearchGlyph.TRAIN -> {
                line(5, 5, 19, 5); line(5, 5, 5, 17); line(19, 5, 19, 17); line(5, 17, 19, 17)
                line(5, 10, 19, 10); line(12, 5, 12, 10); line(8, 17, 6, 21); line(16, 17, 18, 21)
                drawCircle(ink, scale, point(8, 14)); drawCircle(ink, scale, point(16, 14))
            }
            SearchGlyph.APPEARANCE -> {
                ring(12, 12, 8)
                drawArc(ink, -90f, 180f, true, point(4, 4), androidx.compose.ui.geometry.Size(16 * scale, 16 * scale))
            }
            SearchGlyph.SETTINGS -> {
                ring(12, 12, 7)
                ring(12, 12, 3)
                line(12, 2, 12, 5); line(12, 19, 12, 22)
                line(2, 12, 5, 12); line(19, 12, 22, 12)
                line(5, 5, 7, 7); line(17, 17, 19, 19)
                line(19, 5, 17, 7); line(5, 19, 7, 17)
            }
            SearchGlyph.WARNING -> {
                line(12, 3, 22, 20); line(22, 20, 2, 20); line(2, 20, 12, 3)
                line(12, 9, 12, 13); drawCircle(ink, scale, point(12, 16))
            }
            SearchGlyph.IMPORT -> {
                line(12, 3, 12, 14); line(8, 10, 12, 14); line(12, 14, 16, 10)
                line(4, 14, 4, 20); line(4, 20, 20, 20); line(20, 20, 20, 14)
            }
            SearchGlyph.RESET -> {
                drawArc(ink, -160f, 295f, false, point(4, 4), androidx.compose.ui.geometry.Size(16 * scale, 16 * scale),
                    style = Stroke(stroke, cap = StrokeCap.Round))
                line(4, 6, 4, 12); line(4, 12, 10, 12)
            }
            SearchGlyph.QUOTA -> {
                line(3, 6, 21, 6); line(3, 18, 21, 18)
                line(3, 6, 3, 10); line(3, 14, 3, 18)
                line(21, 6, 21, 10); line(21, 14, 21, 18)
                line(3, 10, 5, 11); line(5, 11, 5, 13); line(5, 13, 3, 14)
                line(21, 10, 19, 11); line(19, 11, 19, 13); line(19, 13, 21, 14)
                line(14, 8, 14, 10); line(14, 14, 14, 16)
            }
            SearchGlyph.CALENDAR -> {
                line(4, 6, 20, 6); line(20, 6, 20, 20); line(20, 20, 4, 20); line(4, 20, 4, 6)
                line(4, 10, 20, 10); line(8, 4, 8, 8); line(16, 4, 16, 8)
            }
        }
    }
}

@Composable
internal fun SearchToolbar(query: String, edit: (String) -> Unit, hint: String, tools: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            query, edit, Modifier.weight(1f).semantics { contentDescription = hint },
            placeholder = { Text(hint, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            leadingIcon = { SearchIcon(SearchGlyph.SEARCH) },
            trailingIcon = if (query.isNotEmpty()) {
                { IconButton({ edit("") }, Modifier.semantics { contentDescription = "Clear search" }) { SearchIcon(SearchGlyph.CLOSE) } }
            } else null,
            shape = RoundedCornerShape(20.dp), singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
            )
        )
        tools()
    }
}

@Composable
internal fun SearchTool(label: String, glyph: SearchGlyph, onClick: () -> Unit, count: Int = 0) {
    FilledTonalIconButton(onClick, Modifier.size(48.dp).semantics {
        contentDescription = if (count == 0) label else "$label ($count active)"
    }) {
        BadgedBox(badge = { if (count > 0) Badge { Text(count.toString()) } }) { SearchIcon(glyph) }
    }
}

@Composable
internal fun RecentSearchRow(title: String, caption: String, removeLabel: String, open: () -> Unit, remove: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Surface(onClick = open, modifier = Modifier.weight(1f), shape = RoundedCornerShape(16.dp), color = colors.surfaceContainerLow) {
            Row(Modifier.padding(horizontal = 10.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Surface(shape = RoundedCornerShape(11.dp), color = colors.secondaryContainer, contentColor = colors.onSecondaryContainer) {
                    Box(Modifier.size(33.dp), contentAlignment = Alignment.Center) { SearchIcon(SearchGlyph.HISTORY) }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall)
                    Text(caption, color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                }
                SearchIcon(SearchGlyph.NEXT)
            }
        }
        IconButton(remove, Modifier.size(48.dp).semantics { contentDescription = removeLabel }) { SearchIcon(SearchGlyph.CLOSE) }
    }
}
