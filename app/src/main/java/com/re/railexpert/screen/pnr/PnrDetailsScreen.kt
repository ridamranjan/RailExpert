package com.re.railexpert.screen.pnr

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.re.railexpert.Panel
import com.re.railexpert.Section
import java.time.ZonedDateTime

@Composable
internal fun PnrDetailsScreen(
    reservation: MockReservation,
    onBack: () -> Unit,
    onAction: (PnrAction) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    TextButton(onBack) { Text("←  Saved PNRs") }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("TRAIN 11020", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold)
                PnrActionButton(PnrAction.REFRESH) { onAction(PnrAction.REFRESH) }
                if (ZonedDateTime.now(railwayZone) < reservation.arrival) {
                    PnrActionButton(PnrAction.ARCHIVE) { onAction(PnrAction.ARCHIVE) }
                }
                PnrActionButton(PnrAction.DELETE) { onAction(PnrAction.DELETE) }
            }
            Text("Konark Express", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(reservation.pnrLabel, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold)
                PnrActionButton(PnrAction.COPY) { copyPnr(context, reservation.pnr) }
            }
            HorizontalDivider(color = colors.onPrimaryContainer.copy(alpha = 0.22f))
            JourneyTimeline(reservation)
        }
    }

    Panel {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Passengers", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold)
            PnrPill("2 total")
        }
        Passenger("Passenger 1", "Booked: CNF · B2, berth 34", "CNF · B2, berth 34", confirmed = true)
        HorizontalDivider()
        Passenger(
            "Passenger 2",
            if (reservation.confirmed) "Booked: RAC 2 · Now B2, berth 35" else "Booked: RAC 2 · Now RAC 2",
            if (reservation.confirmed) "CNF · B2, berth 35" else "RAC 2",
            confirmed = reservation.confirmed
        )
    }
    DetailsCard("Journey information", "Travel and reservation details", listOf(
        "Travel class" to "3A",
        "Quota" to "General",
        "Boarding station" to "Bhubaneswar (BBS)",
        "Reservation up to" to "Mumbai CSMT",
        "Chart status" to if (reservation.confirmed) "Chart prepared" else "Chart not prepared"
    ))
    Panel {
        Section("Reservation information")
        Fact("CNF", "Confirmed seat or berth")
        if (!reservation.confirmed) Fact("RAC", "Reservation Against Cancellation")
    }
    Panel {
        Section("Ticket information", "Sample fare and booking details")
        Surface(shape = RoundedCornerShape(14.dp), color = colors.secondaryContainer,
            contentColor = colors.onSecondaryContainer, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Text("Booking fare", style = MaterialTheme.typography.labelLarge)
                Text("₹1,580", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
        }
        Fact("Booking date", timeLabel(reservation.firstCheckedAt).substringBefore(","))
        Fact("Ticket type", "E-ticket")
    }
    Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(21.dp),
        color = colors.tertiaryContainer, contentColor = colors.onTertiaryContainer) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("Last update", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(timeLabel(reservation.checkedAt))
            Text(reservation.updatedLabel, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun JourneyTimeline(reservation: MockReservation) {
    val tint = LocalContentColor.current
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.width(13.dp).height(66.dp)) {
            val inset = 5.dp.toPx()
            drawLine(tint.copy(alpha = .4f), Offset(center.x, inset), Offset(center.x, size.height - inset), 2.dp.toPx())
            drawCircle(tint, 4.dp.toPx(), Offset(center.x, inset))
            drawCircle(tint, 4.dp.toPx(), Offset(center.x, size.height - inset))
        }
        Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
            TimelineStation("Bhubaneswar", reservation.departure)
            TimelineStation("Mumbai CSMT", reservation.arrival)
        }
    }
}

@Composable
private fun TimelineStation(name: String, time: ZonedDateTime) {
    Text(name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
    Text("${time.format(journeyTimeFormat)} IST", style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun Passenger(name: String, booking: String, current: String, confirmed: Boolean) {
    val colors = MaterialTheme.colorScheme
    Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    Text(booking, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = if (confirmed) colors.primaryContainer else colors.secondaryContainer,
        contentColor = if (confirmed) colors.onPrimaryContainer else colors.onSecondaryContainer
    ) {
        Text("Current · $current", Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun DetailsCard(title: String, description: String, fields: List<Pair<String, String>>) {
    Panel {
        Section(title, description)
        HorizontalDivider()
        fields.forEach { (label, value) -> Fact(label, value) }
    }
}

@Composable
private fun Fact(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}
