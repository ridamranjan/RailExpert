package com.re.railexpert.screen.others

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.re.railexpert.data.station.StationCatalog
import com.re.railexpert.data.station.StationEntry
import com.re.railexpert.data.train.TrainCatalog
import com.re.railexpert.screen.common.RailSuggestion
import com.re.railexpert.screen.common.RailSuggestionField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun rememberOtherStations(): Result<StationCatalog>? {
    val assets = LocalContext.current.assets
    return produceState<Result<StationCatalog>?>(null, assets) {
        value = withContext(Dispatchers.IO) { runCatching { StationCatalog(assets) } }
    }.value
}

@Composable
internal fun rememberOtherTrains(): Result<TrainCatalog>? {
    val assets = LocalContext.current.assets
    return produceState<Result<TrainCatalog>?>(null, assets) {
        value = withContext(Dispatchers.IO) { runCatching { TrainCatalog(assets) } }
    }.value
}

@Composable
internal fun StationLookup(
    title: String, icon: OtherFeatureIcon, historyKey: String, back: () -> Unit,
    results: @Composable (StationEntry, () -> Unit) -> Unit
) {
    val stored = rememberOtherStations()
    val stations = stored?.getOrNull()
    val preferences = LocalContext.current.getSharedPreferences("other_station_search", Context.MODE_PRIVATE)
    var history by remember(preferences, historyKey) {
        mutableStateOf(preferences.getString(historyKey, null).orEmpty().split('|').filter(String::isNotBlank))
    }
    var stationCode by rememberSaveable { mutableStateOf<String?>(null) }
    val pages = rememberSaveableStateHolder()
    val station = stationCode?.let { stations?.byCode(it) }
    val closeResult: () -> Unit = { stationCode = null }
    BackHandler(station != null, onBack = closeResult)

    fun record(items: List<String>) {
        history = items
        preferences.edit().putString(historyKey, history.joinToString("|")).apply()
    }
    fun open(station: StationEntry) {
        record((listOf(station.code) + history.filter { it != station.code }).take(6))
        stationCode = station.code
    }
    if (station != null) {
        key(station.code) { results(station, closeResult) }
    } else {
        OtherScreen(title, back) { padding ->
            pages.SaveableStateProvider("station-form") {
                val focus = LocalFocusManager.current
                var query by rememberSaveable { mutableStateOf("") }
                var error by rememberSaveable { mutableStateOf(false) }
                val colors = MaterialTheme.colorScheme
                fun submit() {
                    val found = stations?.resolve(query)
                    error = found == null
                    if (found != null) {
                        query = found.label
                        focus.clearFocus()
                        open(found)
                    }
                }
                Column(
                    Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    OtherResultHeader(title, "Station Master", "Find a station by name or code.", icon)
                    OtherPanel {
                        if (stored == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                        if (stored?.isFailure == true) Text("The offline station directory could not be loaded.", color = colors.error)
                        RailSuggestionField(
                            "Station name or code", query, { query = it; error = false }, "Stations",
                            suggestions = { input -> stations?.suggest(input).orEmpty().map { RailSuggestion(it.code, it.name, it.label) } },
                            submit = ::submit
                        )
                        if (error) Text("Choose a station from the offline directory.", color = colors.error)
                        Button(::submit, modifier = Modifier.fillMaxWidth(), enabled = stations != null && query.isNotBlank()) {
                            Text("Search")
                        }
                    }
                    val recent = history.mapNotNull { stations?.byCode(it) }
                    if (recent.isNotEmpty()) OtherPanel {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text("Recent searches", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                            TextButton({ record(emptyList()) }) { Text("Clear history") }
                        }
                        recent.forEach { item ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                TextButton({ open(item) }, Modifier.weight(1f)) { Text(item.label) }
                                IconButton(
                                    { record(history.filter { it != item.code }) },
                                    Modifier.semantics { contentDescription = "Remove ${item.label} from history" }
                                ) { Text("×") }
                            }
                        }
                    }
                }
            }
        }
    }
}
