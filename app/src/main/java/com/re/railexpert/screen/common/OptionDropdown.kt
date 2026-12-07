package com.re.railexpert.screen.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun <T> OptionDropdown(
    label: String,
    options: List<T>,
    current: T,
    labelFor: (T) -> String,
    select: (T) -> Unit,
    modifier: Modifier = Modifier,
    selectedLabel: String = labelFor(current),
    matchAnchorWidth: Boolean = true,
    leadingIcon: (@Composable (T) -> Unit)? = null,
    menuModifier: Modifier = Modifier,
    onOpen: () -> Unit = {}
) {
    var expanded by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(16.dp)
    ExposedDropdownMenuBox(expanded && options.isNotEmpty(),
        onExpandedChange = { open ->
            if (open && options.isNotEmpty()) onOpen()
            expanded = open && options.isNotEmpty()
        }, modifier = modifier) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            modifier = Modifier.fillMaxWidth().menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = options.isNotEmpty()),
            readOnly = true,
            singleLine = true,
            label = { Text(label) },
            leadingIcon = leadingIcon?.let { icon -> { icon(current) } },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            shape = shape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.surfaceContainerLow,
                unfocusedContainerColor = colors.surfaceContainerLow,
                unfocusedBorderColor = colors.outlineVariant
            )
        )
        ExposedDropdownMenu(
            expanded = expanded && options.isNotEmpty(),
            modifier = menuModifier,
            matchAnchorWidth = matchAnchorWidth,
            onDismissRequest = { expanded = false },
            shape = shape,
            containerColor = colors.surfaceContainerHigh,
            border = BorderStroke(1.dp, colors.outlineVariant)
        ) {
            options.forEach { option ->
                val selected = option == current
                val rowShape = RoundedCornerShape(11.dp)
                DropdownMenuItem(
                    text = { Text(labelFor(option), fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal) },
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        .clip(rowShape)
                        .then(if (selected) Modifier.background(colors.primaryContainer, rowShape) else Modifier)
                        .semantics { this.selected = selected },
                    colors = MenuDefaults.itemColors(
                        textColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
                        leadingIconColor = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant
                    ),
                    onClick = {
                        expanded = false
                        select(option)
                    },
                    leadingIcon = leadingIcon?.let { icon -> { icon(option) } },
                    trailingIcon = if (selected) { { Text("✓", color = colors.primary) } } else null
                )
            }
        }
    }
}
