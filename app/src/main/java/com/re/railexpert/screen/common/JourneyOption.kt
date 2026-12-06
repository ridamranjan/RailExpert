package com.re.railexpert.screen.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
internal fun JourneyOption(
    label: String,
    value: String,
    glyph: SearchGlyph,
    modifier: Modifier,
    expanded: Boolean = false,
    open: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = open, modifier = modifier, shape = RoundedCornerShape(18.dp),
        color = colors.surfaceContainerLow, contentColor = colors.onSurface,
        border = BorderStroke(1.dp, if (expanded) colors.primary else colors.outlineVariant)
    ) {
        Column(
            Modifier.heightIn(min = 110.dp).padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Surface(Modifier.size(32.dp), shape = RoundedCornerShape(10.dp),
                    color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
                    Box(contentAlignment = Alignment.Center) { SearchIcon(glyph) }
                }
                if (glyph == SearchGlyph.QUOTA) {
                    SearchIcon(SearchGlyph.NEXT, Modifier.rotate(if (expanded) -90f else 90f))
                } else {
                    SearchIcon(SearchGlyph.NEXT)
                }
            }
            Text(label, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}
