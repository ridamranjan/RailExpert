package com.re.railexpert.screen.others.stationamenities

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.re.railexpert.data.station.StationEntry
import com.re.railexpert.screen.others.*

@Composable
internal fun StationAmenitiesScreen(back: () -> Unit) {
    StationLookup("Search Station Amenities", OtherFeatureIcon.AMENITIES, "amenities", back) { station, close ->
        AmenitiesResults(station, close)
    }
}

private data class Facility(val label: String, val value: String, val detail: String, val available: Boolean = true)
private data class FacilityGroup(val title: String, val facilities: List<Facility>)

private val sampleAmenities = listOf(
    FacilityGroup("Passenger facilities", listOf(
        Facility("Waiting rooms", "2 rooms", "Sample rooms near the main concourse."),
        Facility("Drinking water", "Available", "Sample water points on platforms 1 and 2."),
        Facility("Retiring rooms", "Unavailable", "No retiring room is included in this sample.", false),
        Facility("Toilets", "3 facilities", "Sample facilities near the entrance and platform 1.")
    )),
    FacilityGroup("Accessibility", listOf(
        Facility("Wheelchairs", "Available", "Sample wheelchair assistance at the enquiry desk."),
        Facility("Lifts", "1 lift", "Sample access from the main footbridge."),
        Facility("Escalators", "0", "No escalators are shown in this sample.", false),
        Facility("Step-free access", "Available", "Sample access at the main entrance.")
    )),
    FacilityGroup("Travel services", listOf(
        Facility("Enquiry counter", "1 counter", "Sample passenger information desk in the concourse."),
        Facility("Parking", "Available", "Sample parking outside the main entrance."),
        Facility("Food stalls", "2 stalls", "Sample food stalls around the concourse.")
    ))
)

@Composable
private fun AmenitiesResults(station: StationEntry, back: () -> Unit) {
    val refresh = rememberPreviewRefresh(24 * 60 * 60_000L)
    var collapsed by rememberSaveable { mutableStateOf(intArrayOf()) }
    var selected by rememberSaveable { mutableStateOf<String?>(null) }
    val item = sampleAmenities.flatMap(FacilityGroup::facilities).firstOrNull { it.label == selected }
    OtherScreen(station.name, back, actions = { PreviewRefreshButton(refresh) }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                OtherResultHeader("Station amenities", station.code,
                    "Sample facilities · Updated ${sampleTime(refresh.updatedAt)}", OtherFeatureIcon.AMENITIES)
            }
            itemsIndexed(sampleAmenities, key = { _, group -> group.title }) { index, group ->
                val expanded = index !in collapsed
                OtherPanel {
                    TextButton(
                        onClick = { collapsed = if (expanded) collapsed + index else collapsed.filter { it != index }.toIntArray() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(group.title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold)
                        Text("${group.facilities.size}  ${if (expanded) "▴" else "▾"}")
                    }
                    if (expanded) group.facilities.chunked(2).forEach { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { facility ->
                                val colors = MaterialTheme.colorScheme
                                Surface(
                                    onClick = { selected = facility.label }, modifier = Modifier.weight(1f),
                                    color = if (facility.available) colors.primaryContainer else colors.errorContainer,
                                    contentColor = if (facility.available) colors.onPrimaryContainer else colors.onErrorContainer,
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text(facility.label, style = MaterialTheme.typography.labelLarge)
                                        Text(facility.value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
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
    if (item != null) AlertDialog(
        onDismissRequest = { selected = null },
        title = { Text(item.label) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OtherBadge(item.value, alert = !item.available)
            Text(item.detail)
        } },
        confirmButton = { TextButton({ selected = null }) { Text("Done") } }
    )
}
