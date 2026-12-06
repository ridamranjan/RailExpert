package com.re.railexpert.screen.others.cancelledticket

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.re.railexpert.screen.others.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.re.railexpert.screen.track.trackTrains
import kotlinx.coroutines.delay

private enum class DisruptionType(val label: String, val shortLabel: String) {
    FULL("Fully cancelled", "Full"), PARTIAL("Partially cancelled", "Partial"),
    DIVERTED("Diverted", "Diverted"), RESCHEDULED("Rescheduled", "Rescheduled")
}

private data class Disruption(val number: String, val type: DisruptionType, val detail: String)
private val notices = listOf(
    Disruption("11020", DisruptionType.FULL, "The sample departure from Bhubaneswar is cancelled for the entire route."),
    Disruption("12841", DisruptionType.PARTIAL, "The sample service terminates at Bhubaneswar instead of Vijayawada."),
    Disruption("12002", DisruptionType.DIVERTED, "The sample service skips Agra Cantt on the diverted route."),
    Disruption("11019", DisruptionType.RESCHEDULED, "The sample departure from Mumbai CSMT moves from 14:00 to 16:30.")
)

@Composable
internal fun CancelledTicketScreen(back: () -> Unit) {
    val refresh = rememberPreviewRefresh(2 * 60_000L)
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            delay(1_000)
            value = System.currentTimeMillis()
        }
    }
    var query by rememberSaveable { mutableStateOf("") }
    var selectedKinds by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var sortByNumber by rememberSaveable { mutableStateOf(false) }
    var expandedNumber by rememberSaveable { mutableStateOf<String?>(null) }
    var filterMenu by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    val matches = notices.filter { notice ->
        val train = trackTrains.first { it.number == notice.number }
        val needle = query.trim()
        train.label.contains(needle, ignoreCase = true) || train.route.any {
            it.station.label.contains(needle, ignoreCase = true)
        }
    }
    val filtered = matches.filter { selectedKinds.isEmpty() || it.type.name in selectedKinds }
    val results = if (sortByNumber) filtered.sortedBy { it.number } else filtered

    OtherScreen("Cancelled Ticket", back, actions = { PreviewRefreshButton(refresh) }) { insets ->
        LazyColumn(
            Modifier.fillMaxSize().padding(insets),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                OtherResultHeader("Service disruptions", "Sample board", sampleTime(now), OtherFeatureIcon.CANCELLATIONS)
            }
            item {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Search train or station") },
                    trailingIcon = {
                        if (query.isNotEmpty()) TextButton(onClick = { query = "" }) { Text("Clear") }
                    })
            }
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OtherBadge("Total ${matches.size}")
                    DisruptionType.entries.forEach { type ->
                        OtherBadge("${type.shortLabel} ${matches.count { it.type == type }}")
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box {
                        OutlinedButton(onClick = { filterMenu = true }) { Text("Filters") }
                        DropdownMenu(expanded = filterMenu, onDismissRequest = { filterMenu = false }) {
                            DisruptionType.entries.forEach { type ->
                                val selected = type.name in selectedKinds
                                DropdownMenuItem(
                                    text = { Text(type.label) },
                                    leadingIcon = { Checkbox(checked = selected, onCheckedChange = null) },
                                    onClick = {
                                        selectedKinds = ArrayList(
                                            if (selected) selectedKinds - type.name else selectedKinds + type.name
                                        )
                                    }
                                )
                            }
                        }
                    }
                    Box {
                        OutlinedButton(onClick = { sortMenu = true }) { Text("Sort") }
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            listOf("Latest reports", "Train number").forEachIndexed { index, option ->
                                DropdownMenuItem(text = { Text(option) }, onClick = {
                                    sortByNumber = index == 1
                                    sortMenu = false
                                })
                            }
                        }
                    }
                }
                Text("Sample updated ${sampleTime(refresh.updatedAt)}", style = MaterialTheme.typography.bodySmall)
            }
            if (results.isEmpty()) item { OtherPanel { Text("No matching sample notices.") } }
            items(results, key = { it.number }) { notice ->
                val train = trackTrains.first { it.number == notice.number }
                val expanded = expandedNumber == notice.number
                OutlinedCard(
                    onClick = { expandedNumber = if (expanded) null else notice.number },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OtherBadge(notice.type.label, alert = notice.type == DisruptionType.FULL)
                        Text(train.label, style = MaterialTheme.typography.titleMedium)
                        Text("${train.route.first().station.name} → ${train.route.last().station.name}",
                            style = MaterialTheme.typography.bodyMedium)
                        if (expanded) Text(notice.detail)
                    }
                }
            }
        }
    }
}
