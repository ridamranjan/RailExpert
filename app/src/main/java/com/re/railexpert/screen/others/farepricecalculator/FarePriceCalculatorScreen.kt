package com.re.railexpert.screen.others.farepricecalculator

import android.app.DatePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import com.re.railexpert.screen.common.JourneyOption
import com.re.railexpert.screen.common.OptionDropdown
import com.re.railexpert.screen.common.SearchGlyph
import com.re.railexpert.screen.common.SearchIcon
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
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

private val fareClasses = listOf("2S", "SL", "3E", "3A", "2A", "1A", "CC", "EC")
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
    var showResult by rememberSaveable { mutableStateOf(false) }
    val lookup = catalog?.getOrNull()
    val fromStation = lookup?.resolve(from)
    val toStation = lookup?.resolve(to)
    val train = trackTrains.firstOrNull { it.number == trainNumber }
    val segment = if (fromStation != null && toStation != null) train?.segment(fromStation, toStation) else null
    val calculate: () -> Unit = {
        focus.clearFocus()
        showResult = segment != null && journeyDate >= LocalDate.now(otherRailZone)
        submitted = !showResult
    }

    if (showResult && train != null && segment != null) {
        val distance = segment.second.distance - segment.first.distance
        val rate = when (travelClass) {
            "2S", "SL" -> 1
            "CC", "3E" -> 2
            "3A" -> 3
            "2A", "EC" -> 4
            else -> 5
        }
        val editFare = { showResult = false }
        BackHandler(onBack = editFare)
        FareResultScreen(
            journey = "${segment.first.station.name} → ${segment.second.station.name}",
            trainLabel = train.label,
            date = journeyDate.format(fareDateFormat),
            journeyDetails = "$distance km · $travelClass · ${quota.label}",
            baseFare = 60 + distance * rate,
            reservation = if (travelClass == "SL" || travelClass == "2S") 20 else 40,
            quotaCharge = if (quota == FareQuota.TQ) 100 else 0,
            editFare = editFare
        )
        return
    }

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
                    leadingIcon = { SearchIcon(SearchGlyph.TRAIN) },
                    supportingText = { Text("Try 11020 for Bhubaneswar to Khurda Road.") },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                JourneyOption(
                    "Journey date", journeyDate.format(fareDateFormat), SearchGlyph.CALENDAR,
                    Modifier.fillMaxWidth()
                ) {
                    focus.clearFocus()
                    val minimum = LocalDate.now(otherRailZone)
                    val initial = maxOf(journeyDate, minimum)
                    DatePickerDialog(context, { _, year, month, day ->
                        journeyDay = maxOf(LocalDate.of(year, month + 1, day), LocalDate.now(otherRailZone)).toEpochDay()
                        submitted = false
                    }, initial.year, initial.monthValue - 1, initial.dayOfMonth).apply {
                        datePicker.minDate = minimum.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    }.show()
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
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OptionDropdown(
                        label = "Travel class",
                        options = fareClasses,
                        current = travelClass,
                        labelFor = { it },
                        select = { travelClass = it; submitted = false },
                        modifier = Modifier.weight(1f),
                        leadingIcon = { SearchIcon(SearchGlyph.SEAT) }
                    )
                    OptionDropdown(
                        label = "Quota",
                        options = FareQuota.entries,
                        current = quota,
                        labelFor = { "${it.label} (${it.name})" },
                        select = { quota = it; submitted = false },
                        modifier = Modifier.weight(1.25f),
                        selectedLabel = if (quota == FareQuota.SS) quota.name else quota.label,
                        leadingIcon = { SearchIcon(SearchGlyph.QUOTA) },
                        matchAnchorWidth = false
                    )
                }
                Button(calculate, Modifier.fillMaxWidth(), enabled = lookup != null) { Text("Calculate fare") }
            }
            if (submitted && catalog != null) {
                val message = when {
                    journeyDate < today -> "Choose today or a future journey date."
                    trainNumber.length != 5 -> "Enter a five-digit train number."
                    train == null -> "No sample fare for this train. Try 11020."
                    fromStation == null || toStation == null -> "Choose both stations from the directory."
                    fromStation.canonicalCode == toStation.canonicalCode -> "Choose two different stations."
                    else -> "No sample fare for this train between the selected stations."
                }
                OtherPanel { Text(message, color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}

@Composable
private fun FareResultScreen(
    journey: String,
    trainLabel: String,
    date: String,
    journeyDetails: String,
    baseFare: Int,
    reservation: Int,
    quotaCharge: Int,
    editFare: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    OtherScreen("Fare estimate", editFare) { insets ->
        Column(
            Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            FilledTonalButton(editFare, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                SearchIcon(SearchGlyph.RESET)
                Spacer(Modifier.width(8.dp))
                Text("Calculate another fare")
            }
            Surface(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                color = colors.primaryContainer,
                contentColor = colors.onPrimaryContainer,
                border = BorderStroke(1.dp, colors.primary.copy(alpha = .3f))
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(Modifier.size(46.dp), shape = RoundedCornerShape(14.dp),
                            color = colors.primary, contentColor = colors.onPrimary) {
                            Box(contentAlignment = Alignment.Center) { SearchIcon(SearchGlyph.TRAIN) }
                        }
                        Column(Modifier.weight(1f)) {
                            Text("Illustrative fare", style = MaterialTheme.typography.labelMedium)
                            Text(trainLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text(journey, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        SearchIcon(SearchGlyph.CALENDAR)
                        Text(date, style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(journeyDetails, style = MaterialTheme.typography.bodyMedium)
                }
            }
            OtherPanel {
                Text("Fare breakdown", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                FareLine("Base fare", baseFare)
                FareLine("Reservation charge", reservation)
                if (quotaCharge > 0) FareLine("Sample Tatkal charge", quotaCharge)
                HorizontalDivider()
                Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(15.dp),
                    color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
                    Row(
                        Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Estimated total", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        Text("₹${baseFare + reservation + quotaCharge}",
                            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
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
