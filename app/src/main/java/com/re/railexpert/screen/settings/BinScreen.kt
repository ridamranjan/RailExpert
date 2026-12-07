package com.re.railexpert.screen.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.re.railexpert.BackBubble
import com.re.railexpert.screen.pnr.*

@Composable
internal fun BinScreen(store: MockPnrStore, revision: Int, binChanged: () -> Unit, onBack: () -> Unit) {
    val saved = remember(store, revision) { store.all().filter { it.location == PnrLocation.BIN } }
    var pendingDelete by rememberSaveable { mutableStateOf<String?>(null) }
    var clearing by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        BackBubble("Back", onBack)
        Spacer(Modifier.weight(1f))
        Text("Bin", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp))
        if (saved.isNotEmpty()) {
            OutlinedIconButton(
                onClick = { clearing = true },
                modifier = Modifier.semantics { contentDescription = "Delete all permanently" },
                shape = RoundedCornerShape(14.dp),
                colors = IconButtonDefaults.outlinedIconButtonColors(containerColor = colors.errorContainer),
                border = BorderStroke(1.dp, colors.error)
            ) { PnrActionGlyph(PnrAction.DELETE, colors.onErrorContainer) }
        }
    }
    if (saved.isEmpty()) {
        Text("The Bin is empty.")
    } else {
        saved.forEach { reservation ->
            SavedJourneyCard(reservation, null) { action ->
                when (action) {
                    PnrAction.RECOVER -> {
                        store.recover(reservation.pnr)
                        binChanged()
                    }
                    PnrAction.DELETE -> pendingDelete = reservation.pnr
                    else -> Unit
                }
            }
        }
    }

    val target = saved.firstOrNull { it.pnr == pendingDelete }
    if (clearing || target != null) {
        fun dismiss() {
            pendingDelete = null
            clearing = false
        }
        AlertDialog(
            onDismissRequest = ::dismiss,
            title = { Text("Delete permanently?") },
            text = { Text(if (clearing) "This removes every PNR in the Bin." else "This removes the saved journey permanently.") },
            confirmButton = {
                TextButton({
                    store.purge(if (clearing) null else requireNotNull(target).pnr)
                    binChanged()
                    dismiss()
                }) { Text("Delete permanently") }
            },
            dismissButton = { TextButton(::dismiss) { Text("Cancel") } }
        )
    }
}
