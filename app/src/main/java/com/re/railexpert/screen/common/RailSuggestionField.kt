package com.re.railexpert.screen.common

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.re.railexpert.data.station.StationCatalog

internal data class RailSuggestion(val code: String, val name: String, val value: String)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RailSuggestionField(
    label: String,
    value: String,
    edit: (String) -> Unit,
    category: String,
    suggestions: (String) -> List<RailSuggestion>,
    modifier: Modifier = Modifier,
    hint: String? = null,
    submit: (() -> Unit)? = null,
    onSelect: ((RailSuggestion) -> Unit)? = null
) {
    val focus = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    val matches = remember(value, focused, expanded) {
        if (focused && expanded && value.isNotBlank()) suggestions(value).take(6) else emptyList()
    }
    val visible = focused && expanded && matches.isNotEmpty()
    val colors = MaterialTheme.colorScheme
    ExposedDropdownMenuBox(expanded = visible, onExpandedChange = { expanded = it }, modifier = modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = { text -> edit(text); expanded = text.isNotBlank() },
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryEditable)
                .onFocusChanged {
                    if (focused != it.isFocused) {
                        focused = it.isFocused
                        expanded = it.isFocused
                    }
                },
            label = { Text(label) },
            placeholder = hint?.let { { Text(it) } },
            singleLine = true,
            shape = RoundedCornerShape(20.dp),
            leadingIcon = { SearchIcon(SearchGlyph.SEARCH) },
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.surfaceContainerLow,
                unfocusedContainerColor = colors.surfaceContainerLow,
                unfocusedBorderColor = colors.outlineVariant
            ),
            trailingIcon = if (value.isEmpty()) null else {
                {
                    IconButton({ edit(""); expanded = false }, Modifier.semantics { contentDescription = "Clear $label" }) {
                        SearchIcon(SearchGlyph.CLOSE)
                    }
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = if (submit == null) ImeAction.Default else ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { expanded = false; submit?.invoke() })
        )
        ExposedDropdownMenu(
            expanded = visible,
            onDismissRequest = { expanded = false },
            shape = RoundedCornerShape(18.dp),
            containerColor = colors.surfaceContainerHigh,
            border = BorderStroke(1.dp, colors.outlineVariant)
        ) {
            Text(category, Modifier.padding(start = 14.dp, end = 12.dp, top = 2.dp, bottom = 5.dp),
                style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            matches.forEachIndexed { index, match ->
                if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 12.dp), color = colors.outlineVariant.copy(alpha = .7f))
                DropdownMenuItem(
                    text = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            Surface(shape = RoundedCornerShape(8.dp), color = colors.primaryContainer,
                                contentColor = colors.onPrimaryContainer) {
                                Text(match.code, Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            Text(match.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text("↖", color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelLarge)
                        }
                    },
                    onClick = {
                        if (onSelect == null) edit(match.value) else onSelect(match)
                        expanded = false
                        focus.clearFocus()
                    },
                    modifier = Modifier.semantics { contentDescription = match.value },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@Composable
internal fun StationSearchFields(
    catalog: StationCatalog,
    from: String,
    to: String,
    onFromChange: (String) -> Unit,
    onToChange: (String) -> Unit,
    swap: () -> Unit,
    search: () -> Unit
) {
    val focus = LocalFocusManager.current
    var turns by remember { mutableFloatStateOf(0f) }
    val angle by animateFloatAsState(turns, label = "Swap stations")
    val stationSuggestions: (String) -> List<RailSuggestion> = { query ->
        catalog.suggest(query).map { RailSuggestion(it.code, it.name, it.label) }
    }
    Box(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(end = 50.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            RailSuggestionField("From station", from, onFromChange, "Stations", stationSuggestions,
                hint = "Station name or code")
            RailSuggestionField("To station", to, onToChange, "Stations", stationSuggestions,
                hint = "Station name or code", submit = search)
        }
        OutlinedIconButton(
            onClick = { focus.clearFocus(); swap(); turns += 180f },
            modifier = Modifier.align(Alignment.CenterEnd).semantics { contentDescription = "Swap stations" },
            shape = RoundedCornerShape(14.dp),
            colors = IconButtonDefaults.outlinedIconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Text("⇅", Modifier.rotate(angle), style = MaterialTheme.typography.titleLarge)
        }
    }
}
