package com.re.railexpert.screen.others.upcomingtrains

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.re.railexpert.data.station.StationEntry
import com.re.railexpert.screen.others.*
import com.re.railexpert.screen.track.trackTrains
import java.time.LocalTime

@Composable
internal fun UpcomingTrainsScreen(back: () -> Unit) {
    StationLookup("Search Upcoming Trains", OtherFeatureIcon.UPCOMING, "upcoming", back) { station, close ->
        UpcomingBoard(station, close)
    }
}

private enum class Movement(val label: String) { ALL("All trains"), ARRIVALS("Arrivals"), DEPARTURES("Departures") }
private enum class BoardSort(val label: String) {
    ARRIVAL("Earliest arrival"), DEPARTURE("Earliest departure"), DELAY("Longest delay")
}
private data class BoardTrain(val number: String, val name: String, val route: String, val platform: String?,
    val arrival: String?, val departure: String?, val delay: Int)

@Composable
private fun UpcomingBoard(station: StationEntry, back: () -> Unit) {
    val refresh = rememberPreviewRefresh(5 * 60_000L)
    val trains = remember(station) {
        trackTrains.mapIndexedNotNull { index, train ->
            val stop = train.route.firstOrNull { it.station.canonicalCode == station.canonicalCode && !it.intermediate }
                ?: return@mapIndexedNotNull null
            BoardTrain(train.number, train.name, "${train.route.first().station.name} → ${train.route.last().station.name}",
                stop.platform, stop.arrival, stop.departure, listOf(12, 4, 0, 18)[index % 4])
        }
    }
    var query by rememberSaveable { mutableStateOf("") }
    var movement by rememberSaveable { mutableStateOf(Movement.ALL) }
    var platform by rememberSaveable { mutableStateOf("") }
    var delayedOnly by rememberSaveable { mutableStateOf(false) }
    var filtersOpen by rememberSaveable { mutableStateOf(false) }
    var sort by rememberSaveable { mutableStateOf(BoardSort.ARRIVAL) }
    var sortOpen by remember { mutableStateOf(false) }
    val filtered = trains.filter { train ->
        (train.number.contains(query.trim(), true) || train.name.contains(query.trim(), true)) &&
            (platform.isEmpty() || train.platform == platform) && (!delayedOnly || train.delay > 0) &&
            when (movement) {
                Movement.ALL -> true
                Movement.ARRIVALS -> train.arrival != null
                Movement.DEPARTURES -> train.departure != null
            }
    }.let { matches ->
        when (sort) {
            BoardSort.ARRIVAL -> matches.sortedBy { it.arrival ?: "99:99" }
            BoardSort.DEPARTURE -> matches.sortedBy { it.departure ?: "99:99" }
            BoardSort.DELAY -> matches.sortedByDescending(BoardTrain::delay)
        }
    }
    OtherScreen(station.name, back, actions = { PreviewRefreshButton(refresh) }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                OtherResultHeader("Upcoming trains", station.code,
                    "Next 8 hours · Sample updated ${sampleTime(refresh.updatedAt)}", OtherFeatureIcon.UPCOMING)
            }
            item {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), label = { Text("Train name or number") },
                    singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ filtersOpen = true }) { Text("Train filters") }
                    Box {
                        OutlinedButton({ sortOpen = true }) { Text("Sort") }
                        DropdownMenu(sortOpen, { sortOpen = false }) {
                            BoardSort.entries.forEach { option ->
                                DropdownMenuItem({ Text(option.label) }, { sort = option; sortOpen = false })
                            }
                        }
                    }
                }
            }
            if (filtered.isEmpty()) item {
                Text(if (trains.isEmpty()) "No sample upcoming trains for this station." else "No trains match your search or filters.")
            }
            items(filtered, key = BoardTrain::number) { train ->
                OtherPanel {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(train.number, color = MaterialTheme.colorScheme.primary)
                            Text(train.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                            Text(train.route, style = MaterialTheme.typography.bodySmall)
                        }
                        OtherBadge("Platform ${train.platform ?: "—"}")
                    }
                    HorizontalDivider()
                    train.arrival?.let { TimingRow("Arrival", it, train.delay) }
                    train.departure?.let { TimingRow("Departure", it, train.delay) }
                }
            }
        }
    }
    if (filtersOpen) AlertDialog(
        onDismissRequest = { filtersOpen = false },
        title = { Text("Train filters") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("Arrivals and departures", style = MaterialTheme.typography.titleSmall)
                Movement.entries.forEach { option ->
                    FilterChip(movement == option, { movement = option }, label = { Text(option.label) })
                }
                FilterChip(delayedOnly, { delayedOnly = !delayedOnly }, label = { Text("Delayed trains only") })
                Text("Platform", style = MaterialTheme.typography.titleSmall)
                FilterChip(platform.isEmpty(), { platform = "" }, label = { Text("All platforms") })
                trains.mapNotNull(BoardTrain::platform).distinct().sorted().forEach { value ->
                    FilterChip(platform == value, { platform = value }, label = { Text(value) })
                }
            }
        },
        confirmButton = { Button({ filtersOpen = false }) { Text("Done") } },
        dismissButton = { TextButton({ movement = Movement.ALL; delayedOnly = false; platform = "" }) { Text("Reset") } }
    )
}

@Composable
private fun TimingRow(label: String, time: String, delay: Int) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text("Scheduled $time · Expected ${LocalTime.parse(time).plusMinutes(delay.toLong())}",
                style = MaterialTheme.typography.bodySmall)
        }
        OtherBadge(if (delay > 0) "+$delay min" else "On time", alert = delay > 0)
    }
}
