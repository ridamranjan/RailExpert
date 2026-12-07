package com.re.railexpert.screen.others.stationamenities

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.platform.LocalContext
import com.re.railexpert.backend.BackendConfig
import com.re.railexpert.data.station.StationEntry
import com.re.railexpert.screen.common.SearchGlyph
import com.re.railexpert.screen.common.SearchIcon
import com.re.railexpert.screen.others.*
import org.json.JSONObject
import java.text.NumberFormat

@Composable
internal fun StationAmenitiesScreen(back: () -> Unit) {
    StationLookup("Search Station Amenities", OtherFeatureIcon.AMENITIES, "amenities", back) { station, close ->
        AmenitiesResults(station, close)
    }
}

internal enum class FacilityIcon {
    COMFORT, MOBILITY, TICKETING, STATION, REFRESHMENTS, CONNECTIONS,
    SEAT, BENCH, WATER, BED, RESTROOM, ACCESS, LIFT, STAIRS, INFO, PARKING, FOOD,
    FAN, BRIDGE, SUBWAY, CATEGORY, PLATFORM, PEOPLE, TICKET, RESERVATION, VENDING, DISPLAY, ATM, ENTRY, EXIT, RAMP
}
internal data class Facility(val label: String, val value: String, val detail: String, val icon: FacilityIcon, val available: Boolean = true)
internal data class FacilityGroup(val title: String, val summary: String, val icon: FacilityIcon, val facilities: List<Facility>)

private val sampleAmenities = listOf(
    FacilityGroup("Waiting & rest", "Seating and rooms", FacilityIcon.COMFORT, listOf(
        Facility("Waiting rooms", "2 rooms", "Sample rooms near the main concourse.", FacilityIcon.SEAT),
        Facility("Retiring rooms", "Unavailable", "No retiring room is included in this sample.", FacilityIcon.BED, false)
    )),
    FacilityGroup("Food, water & sanitation", "Refreshments and toilets", FacilityIcon.REFRESHMENTS, listOf(
        Facility("Drinking water", "Available", "Sample water points on platforms 1 and 2.", FacilityIcon.WATER),
        Facility("Toilets", "3 facilities", "Sample facilities near the entrance and platform 1.", FacilityIcon.RESTROOM),
        Facility("Food stalls", "2 stalls", "Sample food stalls around the concourse.", FacilityIcon.FOOD)
    )),
    FacilityGroup("Accessibility", "Assistance and step-free access", FacilityIcon.MOBILITY, listOf(
        Facility("Wheelchairs", "Available", "Sample wheelchair assistance at the enquiry desk.", FacilityIcon.ACCESS),
        Facility("Step-free access", "Available", "Sample access at the main entrance.", FacilityIcon.RAMP)
    )),
    FacilityGroup("Station access", "Connections and parking", FacilityIcon.CONNECTIONS, listOf(
        Facility("Lifts", "1 lift", "Sample access from the main footbridge.", FacilityIcon.LIFT),
        Facility("Escalators", "Unavailable", "No escalators are shown in this sample.", FacilityIcon.STAIRS, false),
        Facility("Parking", "Available", "Sample parking outside the main entrance.", FacilityIcon.PARKING)
    )),
    FacilityGroup("Tickets & assistance", "Passenger help", FacilityIcon.TICKETING, listOf(
        Facility("Enquiry counter", "1 counter", "Sample passenger information desk in the concourse.", FacilityIcon.INFO)
    ))
)

internal fun JSONObject.facilityGroups(): List<FacilityGroup> {
    val format = NumberFormat.getIntegerInstance()
    fun count(key: String, label: String, icon: FacilityIcon): Facility? {
        val quantity = optLong(key, -1).takeIf { it >= 0 } ?: return null
        return Facility(label, if (quantity > 0) format.format(quantity) else "Unavailable",
            if (quantity > 0) "Reported station count" else "Reported station count: 0", icon, quantity > 0)
    }
    fun available(key: String, label: String, icon: FacilityIcon): Facility? {
        val present = opt(key) as? Boolean ?: return null
        return Facility(label, if (present) "Available" else "Unavailable", "Availability reported by RailKit", icon, present)
    }
    fun text(key: String, label: String, icon: FacilityIcon): Facility? = opt(key)?.takeUnless { it == JSONObject.NULL }
        ?.toString()?.takeIf { it.isNotBlank() }?.let {
            val present = !it.trim().lowercase().let { value -> value in setOf("not available", "unavailable") }
            Facility(label, it, "Station information reported by RailKit", icon, present)
        }
    return listOf(
        FacilityGroup("Waiting & rest", "Seating and rooms", FacilityIcon.COMFORT, listOfNotNull(
            count("waitingRoomSeatCount", "Waiting room seats", FacilityIcon.SEAT),
            count("seatingCapacity", "Total passenger seating", FacilityIcon.BENCH),
            count("retiringRoomCount", "Retiring rooms", FacilityIcon.BED),
            count("fanCount", "Fans", FacilityIcon.FAN)
        )),
        FacilityGroup("Food, water & sanitation", "Refreshments and toilets", FacilityIcon.REFRESHMENTS, listOfNotNull(
            count("waterFacilityCount", "Water points", FacilityIcon.WATER),
            count("toiletCount", "Toilets", FacilityIcon.RESTROOM),
            available("foodPlazaAvailable", "Food plaza", FacilityIcon.FOOD)
        )),
        FacilityGroup("Accessibility", "Assistance and step-free access", FacilityIcon.MOBILITY, listOfNotNull(
            available("wheelchairAvailable", "Wheelchairs", FacilityIcon.ACCESS),
            count("liftCount", "Lifts", FacilityIcon.LIFT)
        )),
        FacilityGroup("Station access", "Connections and parking", FacilityIcon.CONNECTIONS, listOfNotNull(
            count("escalatorCount", "Escalators", FacilityIcon.STAIRS),
            count("footOverBridgeCount", "Foot overbridges", FacilityIcon.BRIDGE),
            count("subwayCount", "Subways", FacilityIcon.SUBWAY),
            available("parkingAvailable", "Parking", FacilityIcon.PARKING),
            count("entryCount", "Entrances", FacilityIcon.ENTRY),
            count("exitCount", "Exits", FacilityIcon.EXIT)
        )),
        FacilityGroup("Tickets & assistance", "Passenger help and ticket sales", FacilityIcon.TICKETING, listOfNotNull(
            count("enquiryOfficeCount", "Enquiry offices", FacilityIcon.INFO),
            count("bookingWindowCount", "Booking windows", FacilityIcon.TICKET),
            available("passengerReservationWindowAvailable", "Reservation window", FacilityIcon.RESERVATION),
            available("cashCoinSmartCardTicketVendingMachineAvailable", "Ticket vending machine", FacilityIcon.VENDING),
            count("atmCount", "ATMs", FacilityIcon.ATM)
        )),
        FacilityGroup("Station information", "Passenger traffic and platforms", FacilityIcon.STATION, listOfNotNull(
            text("stationCategory", "Station category", FacilityIcon.CATEGORY),
            text("platforms", "Platforms", FacilityIcon.PLATFORM),
            count("dailyPassengerCount", "Daily passengers", FacilityIcon.PEOPLE),
            available("electronicTrainDisplayAvailable", "Train displays", FacilityIcon.DISPLAY)
        ))
    ).filter { it.facilities.isNotEmpty() }
}

@Composable
private fun AmenitiesResults(station: StationEntry, back: () -> Unit) {
    val api = BackendConfig.otherFeatures
    val context = LocalContext.current
    val state = rememberOtherReport(station.canonicalCode, api != null, 24 * 60 * 60_000L) {
        requireNotNull(api).amenities(context, station.canonicalCode, it)
    }
    val report = state.report
    val groups = if (api == null) sampleAmenities else remember(report) { report?.data?.facilityGroups().orEmpty() }
    val colors = MaterialTheme.colorScheme
    OtherScreen(station.name, back, actions = { OtherReportRefreshButton(state, api != null, "Refresh amenities") }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                OtherResultHeader("Station amenities", station.code,
                    when {
                        api == null -> "Sample facilities · Updated ${sampleTime(state.refresh.updatedAt)}"
                        report != null -> "Checked ${sampleTime(report.checkedAt)}"
                        else -> "Station facilities"
                    }, OtherFeatureIcon.AMENITIES)
            }
            state.error?.let { message -> item { Text(message, color = colors.error) } }
            if (api != null && report == null && state.error == null) item { CircularProgressIndicator() }
            if (report != null && groups.isEmpty()) item { Text("No amenities reported for this station.") }
            items(groups, key = { it.title }) { group ->
                val accent = when (group.icon) {
                    FacilityIcon.COMFORT, FacilityIcon.TICKETING -> colors.primary
                    FacilityIcon.MOBILITY, FacilityIcon.REFRESHMENTS -> colors.tertiary
                    else -> colors.secondary
                }
                AmenityGroup(group, accent)
            }
        }
    }
}

@Composable
private fun AmenityGroup(group: FacilityGroup, accent: Color) {
    val colors = MaterialTheme.colorScheme
    var expanded by rememberSaveable { mutableStateOf(true) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val rotation by animateFloatAsState(if (expanded) -90f else 90f, label = "Category arrow")
    Surface(
        Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp),
        color = lerp(colors.surfaceContainerLow, accent, .08f),
        border = BorderStroke(1.dp, lerp(colors.outlineVariant, accent, .23f))
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { expanded = !expanded }
                    .semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" }.padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                FacilityMark(group.icon, accent, 40.dp)
                Column(Modifier.weight(1f)) {
                    Text(group.title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold)
                    Text(group.summary, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                SearchIcon(SearchGlyph.NEXT, Modifier.rotate(rotation))
            }
            AnimatedVisibility(expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    group.facilities.chunked(2).forEach { row ->
                        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { facility ->
                                val tileAccent = if (facility.available) accent else colors.error
                                Surface(onClick = { selected = facility.label }, modifier = Modifier.weight(1f).fillMaxHeight(),
                                    shape = RoundedCornerShape(12.dp), color = lerp(colors.surface, tileAccent, .08f),
                                    border = BorderStroke(1.dp, lerp(colors.outlineVariant, tileAccent, .28f))) {
                                    Row(Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                        FacilityMark(facility.icon, tileAccent, 26.dp)
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(facility.label, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                                            FacilityValue(facility, tileAccent)
                                        }
                                    }
                                }
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
    group.facilities.firstOrNull { it.label == selected }?.let { facility ->
        val detailAccent = if (facility.available) accent else colors.error
        Dialog(onDismissRequest = { selected = null }) {
            Surface(shape = RoundedCornerShape(26.dp), color = colors.surface) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FacilityMark(facility.icon, detailAccent, 40.dp)
                        Column(Modifier.weight(1f)) {
                            Text(group.title, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                            Text(facility.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        IconButton({ selected = null }, Modifier.semantics { contentDescription = "Close amenity details" }) {
                            SearchIcon(SearchGlyph.CLOSE)
                        }
                    }
                    Text(facility.detail, style = MaterialTheme.typography.bodyMedium)
                    Surface(shape = RoundedCornerShape(14.dp), color = lerp(colors.surface, detailAccent, .12f),
                        modifier = Modifier.fillMaxWidth()) {
                        Box(Modifier.padding(14.dp)) { FacilityValue(facility, detailAccent) }
                    }
                }
            }
        }
    }
}

@Composable
private fun FacilityValue(facility: Facility, accent: Color) {
    val onError = MaterialTheme.colorScheme.onError
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        if (!facility.available) {
            Canvas(Modifier.size(12.dp)) {
                drawCircle(accent)
                val ink = onError
                drawLine(ink, center - Offset(2.dp.toPx(), 2.dp.toPx()), center + Offset(2.dp.toPx(), 2.dp.toPx()), 1.dp.toPx())
                drawLine(ink, center - Offset(2.dp.toPx(), -2.dp.toPx()), center + Offset(2.dp.toPx(), -2.dp.toPx()), 1.dp.toPx())
            }
        }
        Text(facility.value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
            color = if (facility.available) MaterialTheme.colorScheme.onSurface else accent)
    }
}

@Composable
private fun FacilityMark(icon: FacilityIcon, accent: Color, size: Dp) {
    Surface(color = accent.copy(alpha = .15f), shape = RoundedCornerShape(8.dp)) {
        Box(Modifier.size(size), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(size * .66f)) {
                val scale = this.size.width / 20f
                fun point(x: Int, y: Int) = Offset(x * scale, y * scale)
                fun line(x: Int, y: Int, x2: Int, y2: Int) =
                    drawLine(accent, point(x, y), point(x2, y2), 1.5f * scale, StrokeCap.Round)
                fun dot(x: Int, y: Int) = drawCircle(accent, 1.5f * scale, point(x, y))
                fun box(left: Int, top: Int, right: Int, bottom: Int) {
                    line(left, top, right, top)
                    line(right, top, right, bottom)
                    line(right, bottom, left, bottom)
                    line(left, bottom, left, top)
                }
                when (icon) {
                    FacilityIcon.COMFORT -> { box(4, 8, 16, 14); line(5, 8, 5, 5); line(15, 8, 15, 5); line(5, 5, 15, 5) }
                    FacilityIcon.MOBILITY -> { line(3, 10, 17, 10); line(10, 3, 10, 17); dot(5, 5); dot(15, 15) }
                    FacilityIcon.TICKETING -> { box(3, 5, 17, 15); line(3, 11, 17, 11); dot(10, 8) }
                    FacilityIcon.STATION -> { box(5, 8, 15, 17); line(3, 8, 10, 3); line(10, 3, 17, 8); line(10, 13, 10, 17) }
                    FacilityIcon.REFRESHMENTS -> { box(5, 7, 13, 15); line(13, 8, 17, 8); line(17, 8, 17, 12); line(17, 12, 13, 12) }
                    FacilityIcon.CONNECTIONS -> { line(4, 15, 16, 5); line(10, 5, 16, 5); line(16, 5, 16, 11); dot(4, 15) }
                    FacilityIcon.BENCH -> { line(3, 8, 17, 8); line(3, 12, 17, 12); line(5, 12, 5, 16); line(15, 12, 15, 16) }
                    FacilityIcon.FAN -> { dot(10, 10); line(10, 8, 10, 3); line(8, 11, 4, 14); line(12, 11, 16, 14) }
                    FacilityIcon.BRIDGE -> { line(2, 9, 18, 9); line(5, 9, 5, 16); line(15, 9, 15, 16); line(3, 6, 17, 6) }
                    FacilityIcon.SUBWAY -> { line(3, 5, 7, 14); line(7, 14, 13, 14); line(13, 14, 17, 5); line(3, 17, 17, 17) }
                    FacilityIcon.CATEGORY -> { box(5, 4, 15, 16); line(8, 8, 12, 8); line(8, 12, 12, 12) }
                    FacilityIcon.PLATFORM -> { line(3, 7, 17, 7); line(3, 15, 17, 15); line(6, 10, 6, 13); line(14, 10, 14, 13) }
                    FacilityIcon.PEOPLE -> { dot(6, 6); dot(14, 6); line(6, 10, 6, 16); line(14, 10, 14, 16) }
                    FacilityIcon.TICKET -> { box(3, 6, 17, 14); line(12, 7, 12, 13); line(6, 10, 9, 10) }
                    FacilityIcon.RESERVATION -> { box(5, 4, 15, 16); line(7, 10, 9, 12); line(9, 12, 13, 8) }
                    FacilityIcon.VENDING -> { box(5, 3, 15, 17); line(7, 7, 13, 7); line(7, 13, 13, 13); dot(10, 10) }
                    FacilityIcon.DISPLAY -> { box(3, 4, 17, 13); line(10, 13, 10, 17); line(7, 17, 13, 17) }
                    FacilityIcon.ATM -> { box(4, 4, 16, 16); line(7, 8, 13, 8); line(8, 12, 12, 12) }
                    FacilityIcon.ENTRY -> { line(4, 5, 4, 15); line(5, 10, 16, 10); line(16, 10, 12, 6); line(16, 10, 12, 14) }
                    FacilityIcon.EXIT -> { line(16, 5, 16, 15); line(4, 10, 15, 10); line(4, 10, 8, 6); line(4, 10, 8, 14) }
                    FacilityIcon.RAMP -> { line(3, 15, 17, 15); line(3, 15, 17, 6); line(17, 6, 17, 15) }
                    FacilityIcon.SEAT -> { line(5, 4, 5, 13); line(5, 11, 15, 11); line(15, 11, 15, 16); line(5, 13, 5, 16) }
                    FacilityIcon.WATER -> { line(10, 3, 5, 11); line(5, 11, 7, 16); line(7, 16, 13, 16); line(13, 16, 15, 11); line(15, 11, 10, 3) }
                    FacilityIcon.BED -> { line(3, 5, 3, 15); line(3, 12, 17, 12); line(17, 9, 17, 15); line(8, 9, 17, 9); dot(6, 9) }
                    FacilityIcon.RESTROOM -> { dot(10, 4); line(10, 7, 10, 14); line(6, 9, 14, 9); line(10, 13, 7, 17); line(10, 13, 13, 17) }
                    FacilityIcon.ACCESS -> { dot(9, 4); line(9, 7, 10, 11); line(10, 11, 15, 11); line(15, 11, 17, 15); drawArc(accent, 25f, 235f, false,
                        point(4, 8), androidx.compose.ui.geometry.Size(9f * scale, 9f * scale),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f * scale)) }
                    FacilityIcon.LIFT -> { line(5, 4, 15, 4); line(5, 16, 15, 16); line(5, 4, 5, 16); line(15, 4, 15, 16); line(10, 5, 10, 15) }
                    FacilityIcon.STAIRS -> { line(3, 15, 8, 15); line(8, 15, 8, 11); line(8, 11, 12, 11); line(12, 11, 12, 7); line(12, 7, 17, 7) }
                    FacilityIcon.INFO -> { dot(10, 5); line(10, 9, 10, 15); line(8, 15, 12, 15) }
                    FacilityIcon.PARKING -> { line(7, 16, 7, 4); line(7, 4, 13, 4); line(13, 4, 14, 7); line(14, 7, 13, 10); line(13, 10, 7, 10) }
                    FacilityIcon.FOOD -> { line(7, 4, 7, 16); line(4, 4, 4, 8); line(10, 4, 10, 8); line(4, 8, 10, 8); line(15, 4, 15, 16) }
                }
            }
        }
    }
}
