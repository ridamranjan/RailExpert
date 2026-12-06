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
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.re.railexpert.InfoRow


internal enum class BinRetention(val days: Int?, val label: String) {
    DAYS_7(7, "7 days"),
    DAYS_15(15, "15 days"),
    DAYS_30(30, "30 days (Default)"),
    DAYS_60(60, "60 days"),
    DAYS_90(90, "90 days"),
    NEVER(null, "Never automatically delete");

    fun isShorterThan(current: BinRetention): Boolean =
        (days ?: Int.MAX_VALUE) < (current.days ?: Int.MAX_VALUE)
}

@Composable
internal fun BinRetentionCard(current: BinRetention, highlighted: Boolean, open: () -> Unit) {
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
        border = if (highlighted) BorderStroke(2.dp, colors.primary) else null
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            InfoRow("Bin retention", current.label)
            Text("Retention starts when a PNR is moved to the Bin.", style = MaterialTheme.typography.bodySmall)
            OutlinedButton(open) { Text("Change retention") }
        }
    }
}

@Composable
internal fun BinRetentionDialog(current: BinRetention, close: () -> Unit, apply: (BinRetention) -> Unit) {
    var selected by rememberSaveable(current) { mutableStateOf(current) }
    var confirming by rememberSaveable(current) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = close,
        title = { Text(if (confirming) "Shorten Bin retention?" else "Bin retention") },
        text = {
            if (confirming) {
                Text("Changing retention to ${selected.label.lowercase()} can permanently delete journeys already in the Bin.")
            } else {
                Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup()) {
                    BinRetention.entries.forEach { item ->
                        Row(
                            Modifier.fillMaxWidth().selectable(
                                selected = selected == item, role = Role.RadioButton, onClick = { selected = item }
                            ).heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            RadioButton(selected = selected == item, onClick = null)
                            Text(item.label)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = selected != current, onClick = {
                if (!confirming && selected.isShorterThan(current)) confirming = true else apply(selected)
            }) { Text(if (confirming) "Confirm change" else "Save") }
        },
        dismissButton = {
            TextButton({ if (confirming) confirming = false else close() }) { Text("Cancel") }
        }
    )
}
