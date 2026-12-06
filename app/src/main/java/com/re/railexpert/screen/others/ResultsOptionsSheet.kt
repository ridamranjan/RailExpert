package com.re.railexpert.screen.others

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.re.railexpert.screen.common.SearchGlyph
import com.re.railexpert.screen.common.SearchIcon

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ResultsOptionsSheet(
    title: String,
    description: String,
    glyph: SearchGlyph,
    close: () -> Unit,
    clearLabel: String = "Reset",
    clear: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = close,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        containerColor = colors.surface,
        contentColor = colors.onSurface
    ) {
        Column(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(shape = RoundedCornerShape(15.dp), color = colors.primaryContainer,
                    contentColor = colors.onPrimaryContainer) {
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { SearchIcon(glyph) }
                }
                Column(Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text(description, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = content
            )
            if (clear != null) {
                HorizontalDivider()
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(clear, Modifier.weight(1f)) { Text(clearLabel) }
                    Button(close, Modifier.weight(1f)) { Text("Done") }
                }
            }
        }
    }
}

@Composable
internal fun <T> ResultsSortSheet(
    options: List<T>,
    current: T,
    titleFor: (T) -> String,
    detailFor: (T) -> String,
    close: () -> Unit,
    select: (T) -> Unit
) {
    ResultsOptionsSheet("Sort results", "Choose which trains appear first.", SearchGlyph.SORT, close) {
        Column(Modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEach { option ->
                ResultsOption(titleFor(option), current == option, detail = detailFor(option), single = true) {
                    select(option)
                    close()
                }
            }
        }
    }
}

@Composable
internal fun ResultsOption(
    label: String,
    selected: Boolean,
    detail: String? = null,
    accent: Color? = null,
    single: Boolean = false,
    toggle: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    Surface(
        modifier = Modifier.fillMaxWidth().clip(shape)
            .selectable(selected, role = if (single) Role.RadioButton else Role.Checkbox, onClick = toggle),
        shape = shape,
        color = if (selected) colors.primaryContainer else colors.surfaceContainerLow,
        contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
        border = BorderStroke(1.dp, if (selected) colors.primary else colors.outlineVariant)
    ) {
        Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (accent != null) Box(Modifier.size(10.dp).background(accent, CircleShape))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(label, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall)
            }
            if (single) RadioButton(selected, onClick = null)
            else Checkbox(selected, onCheckedChange = null)
        }
    }
}
