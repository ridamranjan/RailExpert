package com.re.railexpert.screen.pnr

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
private fun PnrHeader(title: String, subtitle: String, onAdd: (() -> Unit)? = null) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall)
            }
            if (onAdd != null) {
                FilledIconButton(
                    onClick = onAdd,
                    modifier = Modifier.semantics { contentDescription = "Add PNR" }
                ) {
                    PnrActionGlyph(PnrAction.ADD)
                }
            }
        }
    }
}

@Composable
internal fun SavedPnrScreen(
    saved: List<MockReservation>,
    location: PnrLocation,
    onAdd: () -> Unit,
    onOpen: (String) -> Unit,
    onNavigate: (PnrLocation) -> Unit,
    onAction: (PnrAction, MockReservation) -> Unit,
    onClearBin: () -> Unit
) {
    if (location != PnrLocation.ACTIVE) {
        TextButton({ onNavigate(PnrLocation.ACTIVE) }) { Text("←  Saved PNRs") }
        val inBin = location == PnrLocation.BIN
        PnrHeader(if (inBin) "Bin" else "Archive",
            if (inBin) "Deleted PNRs are kept for 30 days" else "Journeys hidden from your active list")
        if (saved.isEmpty()) {
            Text(if (inBin) "The Bin is empty." else "No archived journeys.")
        } else {
            if (inBin) OutlinedButton(onClearBin) { Text("Delete all permanently") }
            saved.forEach { reservation ->
                SavedJourneyCard(reservation, null) { onAction(it, reservation) }
            }
        }
        return
    }
    PnrHeader("PNR Expert", "Your journeys, saved", onAdd)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton({ onNavigate(PnrLocation.ARCHIVE) }) { Text("Archive") }
        OutlinedButton({ onNavigate(PnrLocation.BIN) }) { Text("Bin") }
    }
    if (saved.isEmpty()) {
        Spacer(Modifier.height(22.dp))
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Your journeys start here", style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
            Text("Add a PNR to save your journey and check its reservation status.", textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onAdd, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Add your first PNR") }
        }
        return
    }

    val now = java.time.ZonedDateTime.now(railwayZone)
    val grouped = saved.groupBy { it.phase(now) }
    JourneyPhase.entries.forEach { phase ->
        val journeys = grouped[phase].orEmpty()
        if (journeys.isNotEmpty()) {
            key(phase) {
                var expanded by rememberSaveable { mutableStateOf(true) }
                OutlinedButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(phase.title, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Text("${journeys.size}  ${if (expanded) "▴" else "▾"}")
                }
                if (expanded) journeys.forEach { reservation ->
                    key(reservation.pnr) {
                        SavedJourneyCard(reservation, { onOpen(reservation.pnr) }) { onAction(it, reservation) }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavedJourneyCard(reservation: MockReservation, onOpen: (() -> Unit)?, onAction: (PnrAction) -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val handleClick = if (onOpen == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onOpen)
    Card(
        modifier = Modifier.fillMaxWidth().then(handleClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("11020 · Konark Express", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold)
                if (reservation.location == PnrLocation.ACTIVE) {
                    PnrActionButton(PnrAction.COPY) { copyPnr(context, reservation.pnr) }
                    if (java.time.ZonedDateTime.now(railwayZone) < reservation.arrival) {
                        PnrActionButton(PnrAction.ARCHIVE) { onAction(PnrAction.ARCHIVE) }
                    }
                } else {
                    PnrActionButton(PnrAction.RECOVER) { onAction(PnrAction.RECOVER) }
                }
                PnrActionButton(PnrAction.DELETE) { onAction(PnrAction.DELETE) }
            }
            Text("Bhubaneswar → Mumbai CSMT", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(reservation.departure.format(journeyTimeFormat), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                Text(reservation.arrival.format(journeyTimeFormat), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.End)
            }
            HorizontalDivider()
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PnrPill(reservation.pnrLabel)
                    Text("Checked ${timeLabel(reservation.checkedAt)}",
                        style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                }
                PnrPill(if (reservation.confirmed) "CNF" else "Mixed")
            }
        }
    }
}
