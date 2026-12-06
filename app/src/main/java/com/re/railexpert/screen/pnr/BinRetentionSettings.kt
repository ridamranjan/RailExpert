package com.re.railexpert.screen.pnr

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.re.railexpert.screen.settings.SettingsGlyph
import com.re.railexpert.screen.settings.SettingsMark


@Composable
internal fun BinRetentionCard(current: BinRetention, highlighted: Boolean, open: () -> Unit, openBin: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(highlighted) {
        if (highlighted) {
            withFrameNanos { }
            requester.bringIntoView()
        }
    }
    Surface(
        modifier = Modifier.fillMaxWidth().bringIntoViewRequester(requester),
        shape = RoundedCornerShape(22.dp),
        color = if (highlighted) colors.primaryContainer else colors.surface,
        contentColor = if (highlighted) colors.onPrimaryContainer else colors.onSurface,
        border = if (highlighted) BorderStroke(2.dp, colors.primary) else BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingsMark(SettingsGlyph.BIN)
                Column(Modifier.weight(1f)) {
                    Text("Bin retention", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text(current.label, style = MaterialTheme.typography.bodyMedium)
                }
            }
            Text("Retention starts when a PNR is moved to the Bin.", style = MaterialTheme.typography.bodySmall)
            FlowRow(
                Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                OutlinedButton(openBin) {
                    PnrActionGlyph(PnrAction.BIN, LocalContentColor.current)
                    Spacer(Modifier.width(6.dp))
                    Text("Go to Bin")
                }
                FilledTonalButton(open) { Text("Change retention") }
            }
        }
    }
}

@Composable
internal fun BinRetentionDialog(current: BinRetention, close: () -> Unit, apply: (BinRetention) -> Unit) {
    var preset by rememberSaveable(current) { mutableStateOf(current.preset) }
    var fields by rememberSaveable(current) { mutableStateOf(ArrayList(current.parts.map(Int::toString))) }
    val values = fields.map { it.toIntOrNull() ?: 0 }
    val valid = preset != RetentionPreset.CUSTOM || (values.any { it > 0 } &&
        DurationUnit.entries.all { values[it.ordinal] in 0..it.max })
    val selected = BinRetention(preset, if (valid && preset == RetentionPreset.CUSTOM) values else current.parts)
    var confirming by remember(current) { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = close,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SettingsMark(SettingsGlyph.BIN)
                Text(if (confirming) "Shorten Bin retention?" else "Bin retention")
            }
        },
        text = {
            if (confirming) {
                Text("Changing retention to ${selected.label.lowercase()} can permanently delete journeys already in the Bin.")
            } else {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text("Choose how long to keep PNRs in the Bin.", style = MaterialTheme.typography.bodyMedium)
                    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        RetentionPreset.entries.forEach { item ->
                            val checked = preset == item
                            val shape = RoundedCornerShape(13.dp)
                            Surface(
                                modifier = Modifier.fillMaxWidth().clip(shape)
                                    .selectable(checked, role = Role.RadioButton) { preset = item },
                                shape = shape,
                                color = if (checked) colors.primaryContainer else colors.surface,
                                contentColor = if (checked) colors.onPrimaryContainer else colors.onSurface,
                                border = BorderStroke(1.dp, if (checked) colors.primary else colors.outlineVariant)
                            ) {
                                Row(
                                    Modifier.heightIn(min = 44.dp).padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                                ) {
                                    RadioButton(selected = checked, onClick = null)
                                    Text(item.label, style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal)
                                }
                            }
                        }
                    }
                    if (preset == RetentionPreset.CUSTOM) {
                        Text("Custom duration", style = MaterialTheme.typography.titleSmall)
                        DurationUnit.entries.chunked(2).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEach { unit ->
                                    OutlinedTextField(
                                        value = fields[unit.ordinal],
                                        onValueChange = { input ->
                                            val digits = input.filter { it in '0'..'9' }.take(2)
                                            fields = ArrayList(fields).apply { this[unit.ordinal] = digits }
                                        },
                                        label = { Text(unit.label) },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        isError = values[unit.ordinal] > unit.max,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                                    )
                                }
                            }
                        }
                        Text("Years count as 365 days and months as 30 days.", style = MaterialTheme.typography.bodySmall)
                        if (!valid) Text("Enter a positive duration within the field limits.",
                            color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = valid && selected != current,
                colors = if (confirming) ButtonDefaults.buttonColors(
                    containerColor = colors.error, contentColor = colors.onError
                ) else ButtonDefaults.buttonColors(),
                onClick = {
                    if (!confirming && selected.isShorterThan(current)) {
                        confirming = true
                    } else {
                        confirming = false
                        apply(selected)
                    }
                }
            ) { Text(if (confirming) "Confirm change" else "Save") }
        },
        dismissButton = {
            TextButton({ if (confirming) confirming = false else close() }) { Text("Cancel") }
        }
    )
}
