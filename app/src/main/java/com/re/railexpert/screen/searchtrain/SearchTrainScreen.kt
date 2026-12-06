package com.re.railexpert.screen.searchtrain

import android.app.DatePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.re.railexpert.data.station.StationCatalog
import com.re.railexpert.screen.common.StationSearchFields
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
internal fun SearchTrain(onResults: (Boolean) -> Unit) {
    val assets = LocalContext.current.assets
    val loaded by produceState<Result<StationCatalog>?>(null, assets) {
        value = withContext(Dispatchers.IO) { runCatching { StationCatalog(assets) } }
    }
    val stations = loaded?.getOrNull()
    var savedSearch by rememberSaveable { mutableStateOf<String?>(null) }
    val search = savedSearch?.let(SeatSearch::restore)
    val pages = rememberSaveableStateHolder()
    SideEffect { onResults(search != null) }
    BackHandler(search != null) { savedSearch = null }
    when {
        stations == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (loaded == null) CircularProgressIndicator() else Text("The offline railway directory could not be loaded.")
        }
        search != null -> {
            val from = stations.byCode(search.from)
            val to = stations.byCode(search.to)
            if (from != null && to != null) key(search) { SeatResultsScreen(search, from, to) { savedSearch = null } }
            else LaunchedEffect(search) { savedSearch = null }
        }
        else -> pages.SaveableStateProvider("search-form") { SearchTrainForm(stations) { savedSearch = it.save() } }
    }
}

@Composable
private fun SearchTrainForm(stations: StationCatalog, open: (SeatSearch) -> Unit) {
    val today = LocalDate.now(searchRailZone)
    var day by rememberSaveable { mutableLongStateOf(today.toEpochDay()) }
    var quota by rememberSaveable { mutableStateOf(SeatQuota.GN) }
    var originText by rememberSaveable { mutableStateOf("") }
    var destinationText by rememberSaveable { mutableStateOf("") }
    var stationError by rememberSaveable { mutableStateOf<String?>(null) }
    val journeyDate = maxOf(today, LocalDate.ofEpochDay(day))
    val focus = LocalFocusManager.current
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val dateFormat = remember { DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.getDefault()) }

    fun searchStations() {
        val from = stations.resolve(originText)
        val to = stations.resolve(destinationText)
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
            SearchFormCard(Modifier.padding(top = 5.dp)) {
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
                StationSearchFields(
                    stations, originText, destinationText,
                    onFromChange = { originText = it; stationError = null },
                    onToChange = { destinationText = it; stationError = null },
                    swap = {
                        val previous = originText
                        originText = destinationText
                        destinationText = previous
                        stationError = null
                    },
                    search = ::searchStations
                )
                stationError?.let { Text(it, color = colors.error, style = MaterialTheme.typography.bodySmall) }
                Button(::searchStations, enabled = originText.isNotBlank() && destinationText.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()) { Text("Search Trains") }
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
private fun SearchFormCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}
