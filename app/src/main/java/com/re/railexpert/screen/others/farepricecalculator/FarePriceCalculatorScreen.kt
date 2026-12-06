package com.re.railexpert.screen.others.farepricecalculator

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import com.re.railexpert.screen.common.SearchGlyph
import com.re.railexpert.screen.common.SearchIcon
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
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

private enum class FareQuota(val label: String) {
    GN("General"), TQ("Tatkal"), LD("Ladies"), SS("Lower Berth / Senior Citizen")
}

private val fareDateFormat = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH)

@Composable
internal fun FarePriceCalculatorScreen(back: () -> Unit) {
    val catalog = rememberOtherStations()
    val focus = LocalFocusManager.current
    var from by rememberSaveable { mutableStateOf("") }
    var to by rememberSaveable { mutableStateOf("") }
    var travelClass by rememberSaveable { mutableStateOf("3A") }
    val context = LocalContext.current
    var trainNumber by rememberSaveable { mutableStateOf("") }
    var journeyDay by rememberSaveable { mutableLongStateOf(LocalDate.now(otherRailZone).toEpochDay()) }
    val today = LocalDate.now(otherRailZone)
    val journeyDate = LocalDate.ofEpochDay(journeyDay)
    var quota by rememberSaveable { mutableStateOf(FareQuota.GN) }
    var submitted by rememberSaveable { mutableStateOf(false) }
    val lookup = catalog?.getOrNull()
    val fromStation = lookup?.resolve(from)
    val toStation = lookup?.resolve(to)
    val train = trackTrains.firstOrNull { it.number == trainNumber }
    val segment = if (submitted && journeyDate >= today && fromStation != null && toStation != null) {
        train?.segment(fromStation, toStation)
    } else null
    val calculate: () -> Unit = { focus.clearFocus(); submitted = true }

    OtherScreen("Fare Price Calculator", back) { insets ->
        Column(Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OtherResultHeader("Estimate your fare", "Sample calculator",
                "Choose your train, date, route, class and quota.", OtherFeatureIcon.FARE)
            OtherPanel {
                OutlinedTextField(
                    trainNumber, { input ->
                        trainNumber = input.filter { it in '0'..'9' }.take(5)
                        submitted = false
                    }, Modifier.fillMaxWidth(),
                    label = { Text("Train number") },
                    supportingText = { Text("Try 11020 for Bhubaneswar to Khurda Road.") },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                OutlinedButton(
                    onClick = {
                        focus.clearFocus()
                        val minimum = LocalDate.now(otherRailZone)
                        val initial = maxOf(journeyDate, minimum)
                        DatePickerDialog(context, { _, year, month, day ->
                            journeyDay = maxOf(LocalDate.of(year, month + 1, day), LocalDate.now(otherRailZone)).toEpochDay()
                            submitted = false
                        }, initial.year, initial.monthValue - 1, initial.dayOfMonth).apply {
                            datePicker.minDate = minimum.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        }.show()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SearchIcon(SearchGlyph.CALENDAR)
                    Spacer(Modifier.width(8.dp))
                    Text("Journey date · ${journeyDate.format(fareDateFormat)}")
                }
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
                    listOf("2S", "SL", "3E", "3A", "2A", "1A", "CC", "EC").forEach { option ->
                        FilterChip(travelClass == option, { travelClass = option; submitted = false }, { Text(option) })
                    }
                }
                Text("Quota", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FareQuota.entries.forEach { option ->
                        FilterChip(quota == option, { quota = option; submitted = false }, { Text("${option.label} (${option.name})") })
                    }
                }
                Button(calculate, Modifier.fillMaxWidth(), enabled = lookup != null) { Text("Calculate fare") }
            }
            if (submitted) {
                if (segment == null) {
                    val message = when {
                        journeyDate < today -> "Choose today or a future journey date."
                        trainNumber.length != 5 -> "Enter a five-digit train number."
                        train == null -> "No sample fare for this train. Try 11020."
                        fromStation == null || toStation == null -> "Choose both stations from the directory."
                        fromStation.canonicalCode == toStation.canonicalCode -> "Choose two different stations."
                        else -> "No sample fare for this train between the selected stations."
                    }
                    OtherPanel { Text(message) }
                } else {
                    val distance = segment.second.distance - segment.first.distance
                    val rate = when (travelClass) {
                        "2S", "SL" -> 1
                        "CC", "3E" -> 2
                        "3A" -> 3
                        "2A", "EC" -> 4
                        else -> 5
                    }
                    val base = 60 + distance * rate
                    val reservation = if (travelClass == "SL" || travelClass == "2S") 20 else 40
                    val quotaCharge = if (quota == FareQuota.TQ) 100 else 0
                    OtherPanel {
                        Text("Illustrative fare", style = MaterialTheme.typography.titleMedium)
                        Text("${segment.first.station.name} → ${segment.second.station.name}")
                        Text("Train $trainNumber · ${journeyDate.format(fareDateFormat)}", style = MaterialTheme.typography.bodySmall)
                        Text("$distance km · $travelClass · ${quota.label}", style = MaterialTheme.typography.bodySmall)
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
