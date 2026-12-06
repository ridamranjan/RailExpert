package com.re.railexpert.screen.pnr

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.compositeOver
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

import com.re.railexpert.BackBubble

@Composable
private fun PnrHeader(onAdd: () -> Unit, onBin: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(24.dp)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Row(
            Modifier.background(Brush.horizontalGradient(listOf(
                colors.primaryContainer.copy(alpha = .65f).compositeOver(colors.surface), colors.surface
            ))).padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text("PNR Check", Modifier.weight(1f).padding(start = 4.dp),
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            OutlinedIconButton(
                onClick = onBin,
                modifier = Modifier.size(48.dp).semantics { contentDescription = "Bin" },
                shape = CircleShape,
                colors = IconButtonDefaults.outlinedIconButtonColors(containerColor = colors.surface),
                border = BorderStroke(1.dp, colors.outlineVariant)
            ) { PnrActionGlyph(PnrAction.BIN, colors.error) }
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                Button(
                    onClick = onAdd,
                    modifier = Modifier.semantics { contentDescription = "Add PNR" },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 7.dp, vertical = 7.dp)
                ) {
                    PnrActionGlyph(PnrAction.ADD)
                    Text("Add PNR", style = MaterialTheme.typography.labelMedium)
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
    retention: BinRetention,
    openRetention: () -> Unit,
    onClearBin: () -> Unit
) {
    if (location == PnrLocation.BIN) {
        val colors = MaterialTheme.colorScheme
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BackBubble("Saved PNRs") { onNavigate(PnrLocation.ACTIVE) }
            Spacer(Modifier.weight(1f))
            Text("Bin", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 8.dp))
            if (saved.isNotEmpty()) {
                OutlinedIconButton(
                    onClick = onClearBin,
                    modifier = Modifier.semantics { contentDescription = "Delete all permanently" },
                    shape = RoundedCornerShape(14.dp),
                    colors = IconButtonDefaults.outlinedIconButtonColors(containerColor = colors.errorContainer),
                    border = BorderStroke(1.dp, colors.error)
                ) { PnrActionGlyph(PnrAction.DELETE, colors.onErrorContainer) }
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.outlineVariant)
        ) {
            Row(Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Bin retention", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                PnrPill(retention.shortLabel)
                FilledTonalIconButton(
                    onClick = openRetention,
                    modifier = Modifier.semantics { contentDescription = "Bin retention settings" },
                    shape = CircleShape
                ) { PnrActionGlyph(PnrAction.SETTINGS) }
            }
        }
        if (saved.isEmpty()) {
            Text("The Bin is empty.")
        } else {
            saved.forEach { reservation ->
                SavedJourneyCard(reservation, null) { onAction(it, reservation) }
            }
        }
        return
    }
    PnrHeader(onAdd, onBin = { onNavigate(PnrLocation.BIN) })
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
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("PNR", style = MaterialTheme.typography.labelMedium)
                        PnrPill(reservation.pnr)
                    }
                    Text("Checked ${timeLabel(reservation.checkedAt)}",
                        style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                }
                PnrPill(if (reservation.confirmed) "CNF" else "Mixed")
            }
        }
    }
}
