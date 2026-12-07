package com.re.railexpert.screen.track

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.re.railexpert.BackBubble
import com.re.railexpert.R
import com.re.railexpert.backend.BackendConfig
import com.re.railexpert.backend.api.TrackApi
import com.re.railexpert.screen.common.RailSuggestion
import com.re.railexpert.screen.common.RailSuggestionField
import com.re.railexpert.screen.common.RecentSearchRow
import com.re.railexpert.screen.common.StationSearchFields
import com.re.railexpert.data.station.StationCatalog
import com.re.railexpert.data.train.TrainCatalog
import com.re.railexpert.data.train.TrainEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext


private val starterSearches = listOf("BBS/KUR", "11020", "NDLS/AGC", "12841")
private data class TrackCatalogs(val stations: StationCatalog, val trains: TrainCatalog)

@Composable
internal fun TrackTrain(onSubscreen: (Boolean, Boolean) -> Unit) {
    val assets = LocalContext.current.assets
    val loaded by produceState<Result<TrackCatalogs>?>(null, assets) {
        value = withContext(Dispatchers.IO) {
            runCatching { TrackCatalogs(StationCatalog(assets), TrainCatalog(assets)) }
        }
    }
    val catalogs = loaded?.getOrNull()
    if (catalogs == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (loaded == null) CircularProgressIndicator()
            else Text("Could not load the offline railway directory.")
        }
        return
    }
    TrackDirectoryScreen(catalogs, onSubscreen)
}

@Composable
private fun TrackDirectoryScreen(catalogs: TrackCatalogs, onSubscreen: (Boolean, Boolean) -> Unit) {
    val context = LocalContext.current
    val preferences = remember(context) { context.getSharedPreferences("track_train", Context.MODE_PRIVATE) }
    var history by remember {
        mutableStateOf(preferences.getString("recent", null)?.split('|')?.filter(String::isNotEmpty) ?: starterSearches)
    }
    var trainNumber by rememberSaveable { mutableStateOf<String?>(null) }
    var pair by rememberSaveable { mutableStateOf<String?>(null) }
    val train = trackTrains.firstOrNull { it.number == trainNumber }
    val from = pair?.substringBefore('/')?.let(catalogs.stations::byCode)
    val to = pair?.substringAfter('/')?.let(catalogs.stations::byCode)
    val directoryTrain = trainNumber?.let(catalogs.trains::byCode)
    val api = BackendConfig.track
    var pairAttempt by remember { mutableIntStateOf(0) }
    val pairResult by key(pair) {
        produceState<Result<List<PairResult>>?>(null, api, from, to, pairAttempt) {
            value = null
            if (api != null && from != null && to != null) {
                value = try {
                    Result.success(api.pairResults(from, to))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    Result.failure(failure)
                }
            }
        }
    }
    val routeOpen = trainNumber != null || from != null && to != null
    val pages = rememberSaveableStateHolder()
    val focus = LocalFocusManager.current
    SideEffect { onSubscreen(routeOpen, trainNumber != null && (api != null || train != null)) }

    fun goBack() {
        if (trainNumber != null) trainNumber = null else pair = null
    }
    fun open(key: String) {
        history = (listOf(key) + history.filter { it != key }).take(5)
        preferences.edit().putString("recent", history.joinToString("|")).apply()
        focus.clearFocus()
        if ('/' in key) pair = key else trainNumber = key
    }

    BackHandler(routeOpen, onBack = ::goBack)

    when {
        trainNumber != null && api != null -> key(trainNumber) {
            LiveTrackScreen(requireNotNull(trainNumber), api, ::goBack)
        }
        train != null -> key(train.number) { TrackRunScreen(train, onBack = ::goBack) }
        directoryTrain != null -> TrainDirectoryDetails(directoryTrain, ::goBack)
        from != null && to != null -> StationPairResults(
            from, to, api != null, pairResult, retry = { pairAttempt++ }, onBack = ::goBack, open = ::open
        )
        else -> pages.SaveableStateProvider("search") {
            TrackSearchScreen(
                catalogs = catalogs,
                history = history,
                open = ::open,
                removeRecent = { item ->
                    history = history.filter { it != item }
                    preferences.edit().putString("recent", history.joinToString("|")).apply()
                },
            )
        }
    }
}

@Composable
private fun TrackSearchScreen(
    catalogs: TrackCatalogs,
    history: List<String>,
    open: (String) -> Unit,
    removeRecent: (String) -> Unit,
) {
    var from by rememberSaveable { mutableStateOf("") }
    var to by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    val colors = MaterialTheme.colorScheme

    fun searchPair() {
        val start = catalogs.stations.resolve(from)
        val end = catalogs.stations.resolve(to)
        when {
            start == null || end == null -> error = "Choose both stations from the offline directory."
            start.canonicalCode == end.canonicalCode -> error = "Choose two different stations."
            else -> { error = null; open("${start.code}/${end.code}") }
        }
    }
    fun searchTrain() {
        val number = query.trim().takeIf { BackendConfig.track != null && it.matches(Regex("[0-9]{5}")) }
            ?: (catalogs.trains.resolve(query) ?: catalogs.trains.suggest(query).singleOrNull())?.number
        if (number == null) error = "Choose a matching train or enter its number."
        else { error = null; open(number) }
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 620.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                color = colors.primaryContainer, contentColor = colors.onPrimaryContainer,
                shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, colors.primary.copy(alpha = .24f))
            ) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(painterResource(R.drawable.railexpert_logo), null, Modifier.size(48.dp))
                    Column {
                        Text("Track Train", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text("Offline railway directory", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            if (error != null) Text(requireNotNull(error), color = colors.error, style = MaterialTheme.typography.bodyMedium)
            TrackPanel {
                StationSearchFields(
                    catalogs.stations, from, to,
                    onFromChange = { from = it; error = null },
                    onToChange = { to = it; error = null },
                    swap = {
                        val previous = from
                        from = to
                        to = previous
                        error = null
                    },
                    search = ::searchPair
                )
                Button(::searchPair, Modifier.fillMaxWidth(), enabled = from.isNotBlank() && to.isNotBlank()) {
                    Text("Show Trains →")
                }
            }
            TrackPanel {
                RailSuggestionField(
                    "Train name or number", query, { entered ->
                        query = entered
                        error = null
                        if (BackendConfig.track != null) {
                            val text = entered.trim()
                            val number = text.takeIf { it.matches(Regex("[0-9]{5}")) }
                                ?: catalogs.trains.resolve(text)?.number
                            number?.let(open)
                        }
                    }, "Trains",
                    suggestions = { value -> catalogs.trains.suggest(value).map { RailSuggestion(it.number, it.name, it.label) } },
                    modifier = Modifier.fillMaxWidth(),
                    submit = ::searchTrain,
                    onSelect = { query = it.value; error = null; open(it.code) }
                )
                Button(::searchTrain, Modifier.fillMaxWidth(), enabled = query.isNotBlank()) {
                    Text("Search")
                }
            }
            if (history.isNotEmpty()) {
                TrackPanel {
                    Text("Recent searches", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    history.forEach { item ->
                        val fromStation = catalogs.stations.byCode(item.substringBefore('/'))
                        val toStation = catalogs.stations.byCode(item.substringAfter('/'))
                        val title = if ('/' in item && fromStation != null && toStation != null) {
                            "${fromStation.name} → ${toStation.name}"
                        } else catalogs.trains.byCode(item)?.label
                        if (title != null) {
                            RecentSearchRow(title, if ('/' in item) "Station pair" else "Train lookup",
                                "Remove recent search $title", open = { open(item) }, remove = { removeRecent(item) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveTrackScreen(number: String, api: TrackApi, onBack: () -> Unit) {
    var attempt by remember { mutableIntStateOf(0) }
    val result by produceState<Result<Pair<SampleTrain, TrackLookup>>?>(null, number, attempt) {
        value = null
        value = try {
            val lookup = api.lookup(number)
            val train = try {
                lookup.report()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                lookup.fallback((failure as? java.io.IOException)?.message ?: "Could not read the NTES report.")
            }
            Result.success(train to lookup)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            Result.failure(failure)
        }
    }
    val loaded = result?.getOrNull()
    if (loaded != null) {
        val (run, lookup) = loaded
        TrackRunScreen(run, onBack, reload = lookup::report)
    } else {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            BackBubble("Back", onBack)
            Text("Train $number", style = MaterialTheme.typography.titleLarge)
            if (result == null) CircularProgressIndicator()
            else {
                Text(result?.exceptionOrNull()?.takeIf { it is java.io.IOException }?.message
                    ?: "Could not load the NTES report.")
                OutlinedButton({ attempt++ }) { Text("Retry") }
            }
        }
    }
}

@Composable
private fun TrainDirectoryDetails(entry: TrainEntry, onBack: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 620.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BackBubble("Back", onBack)
            TrackPanel {
                Text("Train ${entry.number}", style = MaterialTheme.typography.titleMedium)
                Text(entry.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Offline directory entry", style = MaterialTheme.typography.labelMedium)
                Text("No mock timetable or tracking preview is available for this train.")
            }
        }
    }
}

@Composable
internal fun TrackPanel(content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
        color = colors.surface, border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}
