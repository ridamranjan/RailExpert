package com.re.railexpert.screen.others.farepricecalculator

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.re.railexpert.screen.others.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalFocusManager
import com.re.railexpert.screen.common.StationSearchFields
import com.re.railexpert.screen.track.trackTrains

@Composable
internal fun FarePriceCalculatorScreen(back: () -> Unit) {
    val catalog = rememberOtherStations()
    val focus = LocalFocusManager.current
    var from by rememberSaveable { mutableStateOf("") }
    var to by rememberSaveable { mutableStateOf("") }
    var travelClass by rememberSaveable { mutableStateOf("3A") }
    var quota by rememberSaveable { mutableStateOf("General") }
    var submitted by rememberSaveable { mutableStateOf(false) }
    val lookup = catalog?.getOrNull()
    val fromStation = lookup?.resolve(from)
    val toStation = lookup?.resolve(to)
    val segment = if (submitted && fromStation != null && toStation != null) {
        trackTrains.firstNotNullOfOrNull { it.segment(fromStation, toStation) }
    } else null
    val calculate: () -> Unit = { focus.clearFocus(); submitted = true }

    OtherScreen("Fare Price Calculator", back) { insets ->
        Column(Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OtherResultHeader("Estimate your fare", "Sample calculator",
                "Choose a route, travel class and quota.", OtherFeatureIcon.FARE)
            OtherPanel {
                when {
                    lookup != null -> StationSearchFields(
                        lookup, from, to,
                        { from = it; submitted = false }, { to = it; submitted = false },
                        { val oldFrom = from; from = to; to = oldFrom; submitted = false }, calculate
                    )
                    catalog == null -> CircularProgressIndicator()
                    else -> Text("Station directory is unavailable.")
                }
                Text("Travel class", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("SL", "3A", "2A", "CC").forEach { option ->
                        FilterChip(travelClass == option, { travelClass = option; submitted = false }, { Text(option) })
                    }
                }
                Text("Quota", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("General", "Tatkal").forEach { option ->
                        FilterChip(quota == option, { quota = option; submitted = false }, { Text(option) })
                    }
                }
                Button(calculate, Modifier.fillMaxWidth(), enabled = lookup != null) { Text("Calculate fare") }
            }
            if (submitted) {
                if (segment == null) {
                    val message = when {
                        fromStation == null || toStation == null -> "Choose both stations from the directory."
                        fromStation.canonicalCode == toStation.canonicalCode -> "Choose two different stations."
                        else -> "No sample fare for this route. Try Bhubaneswar to Khurda Road."
                    }
                    OtherPanel { Text(message) }
                } else {
                    val distance = segment.second.distance - segment.first.distance
                    val rate = when (travelClass) {
                        "SL" -> 1
                        "CC" -> 2
                        "3A" -> 3
                        else -> 4
                    }
                    val base = 60 + distance * rate
                    val reservation = if (travelClass == "SL") 20 else 40
                    val quotaCharge = if (quota == "Tatkal") 100 else 0
                    OtherPanel {
                        Text("Illustrative fare", style = MaterialTheme.typography.titleMedium)
                        Text("${segment.first.station.name} → ${segment.second.station.name}")
                        Text("$distance km · $travelClass · $quota", style = MaterialTheme.typography.bodySmall)
                        FareLine("Base fare", base)
                        FareLine("Reservation charge", reservation)
                        if (quotaCharge > 0) FareLine("Sample Tatkal charge", quotaCharge)
                        HorizontalDivider()
                        FareLine("Estimated total", base + reservation + quotaCharge)
                    }
                }
            }
        }
    }
}

@Composable
private fun FareLine(label: String, amount: Int) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label)
        Text("₹$amount", style = MaterialTheme.typography.titleSmall)
    }
}
