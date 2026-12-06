package com.re.railexpert.screen.searchtrain

import android.app.DatePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.re.railexpert.data.station.StationCatalog
import com.re.railexpert.data.station.StationEntry
import com.re.railexpert.data.train.TrainCatalog
import com.re.railexpert.screen.track.TrackStop
import com.re.railexpert.screen.track.trackTrains
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class SearchCatalogs(val stations: StationCatalog, val trains: TrainCatalog)

@Composable
internal fun SearchTrain(onResults: (Boolean) -> Unit) {
    val assets = LocalContext.current.assets
    val loaded by produceState<Result<SearchCatalogs>?>(null, assets) {
        value = withContext(Dispatchers.IO) { runCatching { SearchCatalogs(StationCatalog(assets), TrainCatalog(assets)) } }
    }
    val catalogs = loaded?.getOrNull()
    var savedSearch by rememberSaveable { mutableStateOf<String?>(null) }
    val search = savedSearch?.let(SeatSearch::restore)
    val pages = rememberSaveableStateHolder()
    SideEffect { onResults(search != null) }
    BackHandler(search != null) { savedSearch = null }
    when {
        catalogs == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (loaded == null) CircularProgressIndicator() else Text("The offline railway directory could not be loaded.")
        }
        search != null -> {
            val from = catalogs.stations.byCode(search.from)
            val to = catalogs.stations.byCode(search.to)
            if (from != null && to != null) key(search) { SeatResultsScreen(search, from, to) { savedSearch = null } }
            else LaunchedEffect(search) { savedSearch = null }
        }
        else -> pages.SaveableStateProvider("search-form") { SearchTrainForm(catalogs) { savedSearch = it.save() } }
    }
}

@Composable
private fun SearchTrainForm(catalogs: SearchCatalogs, open: (SeatSearch) -> Unit) {
    val today = LocalDate.now(searchRailZone)
    var day by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    var quota by rememberSaveable { mutableStateOf(SeatQuota.GN) }
    var originText by rememberSaveable { mutableStateOf("") }
    var destinationText by rememberSaveable { mutableStateOf("") }
    var trainText by rememberSaveable { mutableStateOf("") }
    var boarding by rememberSaveable { mutableStateOf("") }
    var destination by rememberSaveable { mutableStateOf("") }
    var stationError by rememberSaveable { mutableStateOf<String?>(null) }
    val journeyDate = maxOf(today, LocalDate.ofEpochDay(day))
    val train = remember(trainText) { catalogs.trains.resolve(trainText) }
    val route = remember(train?.number) {
        trackTrains.firstOrNull { it.number == train?.number }?.route.orEmpty().filterNot(TrackStop::intermediate)
    }
    val boardingIndex = route.indexOfFirst { it.station.code == boarding }
    val onRoute = if (boardingIndex >= 0) route.drop(boardingIndex + 1) else emptyList()
    val focus = LocalFocusManager.current
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val dateFormat = remember { DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.getDefault()) }

    fun editTrain(value: String) {
        trainText = value
        boarding = ""
        destination = ""
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 620.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(15.dp),
                color = colors.primaryContainer, contentColor = colors.onPrimaryContainer,
                border = BorderStroke(1.dp, colors.primary.copy(alpha = .24f))
            ) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SeatMark()
                    Text("Search Train", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
            }
            SearchFormCard {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
                    JourneyOption("Journey date", journeyDate.format(dateFormat), Modifier.weight(1f)) {
                        focus.clearFocus()
                        DatePickerDialog(
                            context, { _, year, month, date ->
                                day = maxOf(LocalDate.of(year, month + 1, date), LocalDate.now(searchRailZone)).toEpochDay()
                            }, journeyDate.year, journeyDate.monthValue - 1, journeyDate.dayOfMonth
                        ).apply {
                            datePicker.minDate = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        }.show()
                    }
                    Box(Modifier.weight(1f)) {
                        var expanded by remember { mutableStateOf(false) }
                        JourneyOption("Quota", quota.name, Modifier.fillMaxWidth()) { focus.clearFocus(); expanded = true }
                        DropdownMenu(expanded, { expanded = false }) {
                            SeatQuota.entries.forEach { option ->
                                DropdownMenuItem({ Text("${option.name} · ${option.label}") }, {
                                    quota = option
                                    expanded = false
                                })
                            }
                        }
                    }
                }
            }
            SearchFormCard {
                Text("Search by station", style = MaterialTheme.typography.titleMedium)
                ValuedField("From station", "Station name or code", originText, { originText = it; stationError = null },
                    suggestions = { value -> catalogs.stations.suggest(value).map(StationEntry::label) })
                ValuedField("To station", "Station name or code", destinationText, { destinationText = it; stationError = null },
                    suggestions = { value -> catalogs.stations.suggest(value).map(StationEntry::label) })
                stationError?.let { Text(it, color = colors.error, style = MaterialTheme.typography.bodySmall) }
                Button(
                    onClick = {
                        val from = catalogs.stations.resolve(originText)
                        val to = catalogs.stations.resolve(destinationText)
                        when {
                            from == null || to == null -> stationError = "Choose a valid From and To station."
                            from.canonicalCode == to.canonicalCode -> stationError = "Choose two different stations."
                            else -> {
                                originText = from.label
                                destinationText = to.label
                                focus.clearFocus()
                                open(SeatSearch(from.code, to.code, journeyDate, quota))
                            }
                        }
                    },
                    enabled = originText.isNotBlank() && destinationText.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Search by stations") }
            }
            SearchFormCard {
                Text("Search by train", style = MaterialTheme.typography.titleMedium)
                ValuedField("Train name or number", null, trainText, ::editTrain,
                    suggestions = { value -> catalogs.trains.suggest(value).map { it.label } })
                if (train != null) {
                    if (route.isEmpty()) {
                        Text("No mock route is available for this train.", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        StopPicker("Boarding station", route.dropLast(1), boarding) { boarding = it; destination = "" }
                        StopPicker("Destination station", onRoute, destination) { destination = it }
                        Button(
                            { focus.clearFocus(); open(SeatSearch(boarding, destination, journeyDate, quota, train.number)) },
                            enabled = boarding.isNotEmpty() && destination.isNotEmpty(),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Search by train") }
                    }
                }
            }
        }
    }
}

@Composable
private fun SeatMark() {
    Surface(modifier = Modifier.size(32.dp), shape = RoundedCornerShape(9.dp), color = Color(0xFF112640)) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(22.dp)) {
                val u = size.width / 24
                val mint = Color(0xFF8BE5C1)
                drawRoundRect(mint, Offset(4 * u, 3 * u), Size(7 * u, 13 * u), CornerRadius(2 * u))
                drawRoundRect(mint, Offset(8 * u, 12 * u), Size(13 * u, 5 * u), CornerRadius(2 * u))
                drawLine(mint, Offset(9 * u, 17 * u), Offset(9 * u, 21 * u), 1.8f * u, StrokeCap.Round)
                drawLine(mint, Offset(18 * u, 17 * u), Offset(18 * u, 21 * u), 1.8f * u, StrokeCap.Round)
            }
        }
    }
}

@Composable
private fun JourneyOption(label: String, value: String, modifier: Modifier, open: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = open, modifier = modifier, shape = RoundedCornerShape(16.dp),
        color = colors.primaryContainer, contentColor = colors.onPrimaryContainer,
        border = BorderStroke(1.dp, colors.primary.copy(alpha = .24f))
    ) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun SearchFormCard(content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
private fun ValuedField(
    label: String, hint: String?, value: String, edit: (String) -> Unit, suggestions: (String) -> List<String>
) {
    val focus = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    val choices = remember(value, focused) {
        if (!focused || value.isBlank()) emptyList() else suggestions(value)
    }
    OutlinedTextField(
        value, edit, Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
        label = { Text(label) }, placeholder = hint?.let { { Text(it) } }, singleLine = true,
        shape = RoundedCornerShape(16.dp)
    )
    if (choices.isNotEmpty()) {
        Surface(
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainer
        ) {
            Column {
                choices.take(4).forEach { option ->
                    Text(option, Modifier.fillMaxWidth().clickable { edit(option); focus.clearFocus() }
                        .padding(horizontal = 12.dp, vertical = 10.dp), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
private fun StopPicker(label: String, stops: List<TrackStop>, selected: String, select: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val station = stops.firstOrNull { it.station.code == selected }?.station
    Box(Modifier.fillMaxWidth()) {
        OutlinedButton(
            { expanded = true }, enabled = stops.isNotEmpty(), modifier = Modifier.fillMaxWidth()
                .semantics { contentDescription = label }, shape = RoundedCornerShape(16.dp)
        ) {
            Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(label, style = MaterialTheme.typography.labelMedium)
                if (station == null) Text("Choose a stop", style = MaterialTheme.typography.bodyMedium)
                else SeatIdentifier(station.code, station.name)
            }
        }
        DropdownMenu(expanded, { expanded = false }) {
            stops.forEach { stop ->
                DropdownMenuItem(
                    { Text(stop.station.label) },
                    { select(stop.station.code); expanded = false }
                )
            }
        }
    }
}
