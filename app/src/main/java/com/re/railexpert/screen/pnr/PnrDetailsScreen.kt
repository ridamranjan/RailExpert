package com.re.railexpert.screen.pnr

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.re.railexpert.screen.common.railwayTextTime
import com.re.railexpert.screen.common.LocalClockFormat

import com.re.railexpert.BackBubble

@Composable
internal fun PnrDetailsScreen(
    reservation: MockReservation,
    onBack: () -> Unit,
    onAction: (PnrAction) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    BackBubble("Saved PNRs", onBack)
    PnrAccentCard(colors.primaryContainer, colors.onPrimaryContainer) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DetailIcon(DetailMark.TRAIN, colors.onPrimaryContainer.copy(alpha = .10f),
                    colors.onPrimaryContainer, compact = true)
                Text("TRAIN ${reservation.trainNumber}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
            PnrActionButton(PnrAction.REFRESH) { onAction(PnrAction.REFRESH) }
            PnrActionButton(PnrAction.DELETE) { onAction(PnrAction.DELETE) }
        }
        Text(reservation.trainName, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Text("PNR", style = MaterialTheme.typography.labelLarge)
            Surface(color = colors.onPrimaryContainer.copy(alpha = .10f), shape = RoundedCornerShape(14.dp)) {
                Text(reservation.pnr, Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            PnrActionButton(PnrAction.COPY) { copyPnr(context, reservation.pnr) }
        }
        HorizontalDivider(color = colors.onPrimaryContainer.copy(alpha = .22f))
        JourneyRoute(reservation)
        val duration = reservation.snapshot?.field("duration") ?: "36 h 40 min"
        if (duration.isNotBlank()) Text("Journey duration · $duration", style = MaterialTheme.typography.labelMedium)
    }

    val snapshot = reservation.snapshot
    if (snapshot == null) {
        PassengerCard(reservation)
        DetailsCard(DetailMark.JOURNEY, "Journey information", "Travel and reservation details", listOf(
            "Travel class" to "3A",
            "Quota" to "General",
            "Boarding station" to "Bhubaneswar (BBS)",
            "Reservation up to" to "Mumbai CSMT",
            "Chart status" to if (reservation.confirmed) "Chart prepared" else "Chart not prepared"
        ))
        ReservationCard(reservation)
        PnrDetailCard {
            DetailHeading(DetailMark.TICKET, "Ticket information", "Sample fare and booking details")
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
    } else {
        PnrDetailCard {
            DetailHeading(DetailMark.PASSENGERS, "Passengers")
            snapshot.passengers.forEach { passenger ->
                PassengerRow(passenger.number, passenger.booking.takeIf { it.isNotBlank() && it != passenger.current }, passenger.current)
            }
        }
        val facts = listOf(
            "Travel class" to "journeyClass",
            "Quota" to "quota",
            "Boarding station" to "boardingPoint",
            "Reservation up to" to "reservationUpto",
            "Chart status" to "chartStatus"
        ).mapNotNull { (label, field) ->
            snapshot.field(field).takeIf { it.isNotBlank() }?.let {
                label to if (field == "chartStatus") railwayTextTime(it) else it
            }
        }
        if (facts.isNotEmpty()) DetailsCard(DetailMark.JOURNEY, "Journey information", "Travel and reservation details", facts)
        PnrDetailCard {
            DetailHeading(DetailMark.TICKET, "Ticket information", "Fare and booking details")
            Surface(shape = RoundedCornerShape(14.dp), color = colors.secondaryContainer,
                contentColor = colors.onSecondaryContainer, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Booking fare", style = MaterialTheme.typography.labelLarge)
                    Text(fareLabel(snapshot.field("bookingFare")), style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold)
                }
            }
            snapshot.field("bookingDate").takeIf { it.isNotBlank() }?.let { Fact("Booking date", LocalClockFormat.current.formatText(it, includeSeconds = false)) }
            snapshot.field("ticketType").takeIf { it.isNotBlank() }?.let { Fact("Ticket type", it) }
        }
    }
    PnrAccentCard(colors.tertiaryContainer, colors.onTertiaryContainer) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(13.dp)) {
            DetailIcon(DetailMark.CLOCK, colors.onTertiaryContainer.copy(alpha = .10f), colors.onTertiaryContainer)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Last update", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(timeLabel(reservation.checkedAt), fontWeight = FontWeight.SemiBold)
                Text("Last successful PNR check · ${reservation.updatedLabel}", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

private fun fareLabel(value: String): String = value.trim().takeIf { it.isNotEmpty() }
    ?.let { if (it.startsWith("₹")) it else "₹$it" } ?: "Unavailable"

@Composable
private fun JourneyRoute(reservation: MockReservation) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        val snapshot = reservation.snapshot
        RouteStation("Departure", reservation.source, snapshot?.let { pnrSchedule(it.field("dateOfJourney"), it.field("departureTime")) }
            ?: journeyTimeLabel(reservation.departure), Modifier.weight(1f))
        Text("→", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
            modifier = Modifier.clearAndSetSemantics { })
        RouteStation("Destination", reservation.destination, snapshot?.let { pnrSchedule(it.field("arrivalDate"), it.field("arrivalTime")) }
            ?: journeyTimeLabel(reservation.arrival), Modifier.weight(1f))
    }
}

@Composable
private fun RouteStation(role: String, name: String, time: String, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(name, modifier = Modifier.clearAndSetSemantics { contentDescription = "$role: $name" },
            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(time, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun PassengerCard(reservation: MockReservation) {
    PnrDetailCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f)) { DetailHeading(DetailMark.PASSENGERS, "Passengers") }
            PnrPill("2 total")
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.End)) {
            if (!reservation.confirmed) StatusLegend("Booking", passengerPalette(false).ink)
            StatusLegend("Current", passengerPalette(true).ink)
        }
        HorizontalDivider()
        PassengerRow(1, null, "CNF · B2 · 34")
        HorizontalDivider()
        PassengerRow(2, if (reservation.confirmed) null else "RAC 2", if (reservation.confirmed) "CNF · B2 · 35" else "RAC 2")
    }
}

@Composable
private fun StatusLegend(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(Modifier.size(8.dp).background(color, RoundedCornerShape(8.dp)))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun PassengerRow(index: Int, booking: String?, current: String) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stacked = maxWidth < 250.dp || LocalDensity.current.fontScale >= 1.3f
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = if (stacked) Alignment.Top else Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PnrPill("P$index")
            if (stacked) {
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (booking != null) PassengerBadge(booking, false)
                    PassengerBadge(current, true)
                }
            } else {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.End)) {
                    if (booking != null) {
                        PassengerBadge(booking, false, Modifier.weight(1f, fill = false))
                        Text("/")
                    }
                    PassengerBadge(current, true, Modifier.weight(1f, fill = false))
                }
            }
        }
    }
}

@Composable
private fun PassengerBadge(status: String, current: Boolean, modifier: Modifier = Modifier) {
    val palette = passengerPalette(current)
    Surface(
        modifier = modifier.semantics { contentDescription = "${if (current) "Current status" else "Booking status"}: $status" },
        shape = RoundedCornerShape(10.dp), color = palette.base, contentColor = palette.ink,
        border = BorderStroke(1.dp, palette.ink.copy(alpha = .28f))
    ) {
        Text(status, Modifier.padding(horizontal = 7.dp, vertical = 7.dp), textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ReservationCard(reservation: MockReservation) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.surface.luminance() < .35f
    PnrDetailCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DetailIcon(DetailMark.SEAT, colors.secondaryContainer, colors.onSecondaryContainer)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Reservation Information", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("What the current statuses mean", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
        }
        HorizontalDivider()
        ReservationRow("CNF", "Confirmed", "A seat or berth has been allocated.", passengerPalette(true))
        if (!reservation.confirmed) {
            HorizontalDivider()
            val rac = if (dark) PnrBadgePalette(Color(0xFF4B3517), Color(0xFFF7D58C))
                else PnrBadgePalette(Color(0xFFFFEFC9), Color(0xFF783E0D))
            ReservationRow("RAC", "Reservation Against Cancellation",
                "A seat is reserved. A full berth may be allocated if one becomes available.", rac)
        }
    }
}

@Composable
private fun ReservationRow(code: String, title: String, description: String, palette: PnrBadgePalette) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Surface(shape = RoundedCornerShape(10.dp), color = palette.base, contentColor = palette.ink) {
            Text(code, Modifier.padding(horizontal = 9.dp, vertical = 6.dp), fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelMedium)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DetailsCard(mark: DetailMark, title: String, description: String, fields: List<Pair<String, String>>) {
    PnrDetailCard {
        DetailHeading(mark, title, description)
        HorizontalDivider()
        fields.forEach { (label, value) -> Fact(label, value) }
    }
}

@Composable
private fun DetailHeading(mark: DetailMark, title: String, subtitle: String? = null) {
    val colors = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        DetailIcon(mark, colors.secondaryContainer, colors.onSecondaryContainer)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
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
