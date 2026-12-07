package com.re.railexpert.screen.others.upcomingtrains

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.re.railexpert.data.station.StationEntry
import com.re.railexpert.backend.BackendConfig
import com.re.railexpert.backend.api.StationBoardLifetime
import com.re.railexpert.backend.api.StationBoardReport
import com.re.railexpert.screen.others.*
import com.re.railexpert.screen.common.*
import com.re.railexpert.screen.track.trackTrains
import com.re.railexpert.screen.track.TrackGlyph
import com.re.railexpert.screen.track.TrackIcon
import com.re.railexpert.screen.track.trackZone
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalTime

@Composable
internal fun UpcomingTrainsScreen(back: () -> Unit) {
    StationLookup("Search Upcoming Trains", OtherFeatureIcon.UPCOMING, "upcoming", back) { station, close ->
        UpcomingBoard(station, close)
    }
}

private enum class Movement(val label: String) { ARRIVALS("Arrivals"), DEPARTURES("Departures") }
private enum class BoardSort(val label: String, val detail: String) {
    ARRIVAL("Earliest arrival", "Scheduled arrivals first"),
    DEPARTURE("Earliest departure", "Scheduled departures first"),
    DELAY("Longest delay", "Most delayed trains first")
}

@Composable
private fun UpcomingBoard(station: StationEntry, back: () -> Unit) {
    val refresh = rememberPreviewRefresh(5 * 60_000L)
    val api = BackendConfig.stationBoard
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    var report by remember(station) { mutableStateOf<StationBoardReport?>(null) }
    var loading by remember(station) { mutableStateOf(false) }
    var error by remember(station) { mutableStateOf<String?>(null) }

    suspend fun load(force: Boolean) {
        if (api == null || loading) return
        loading = true
        try {
            report = api.board(station.canonicalCode, force)
            error = null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            error = (failure as? java.io.IOException)?.message ?: "Could not load the station board."
        } finally {
            loading = false
        }
    }
    LaunchedEffect(api, station, lifecycle) {
        if (api == null) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                load(force = false)
                val age = System.currentTimeMillis() - (report?.fetchedAt ?: 0L)
                delay(if (error != null || report == null) StationBoardLifetime
                    else (StationBoardLifetime - age).coerceIn(1_000L, StationBoardLifetime))
            }
        }
    }
    val samples = remember(station) {
        trackTrains.mapIndexedNotNull { index, train ->
            val stop = train.route.firstOrNull { it.station.canonicalCode == station.canonicalCode && !it.intermediate }
                ?: return@mapIndexedNotNull null
            val delay = listOf(12, 4, 0, 18)[index % 4]
            fun timing(time: String?) = time?.let {
                BoardTiming(it, LocalTime.parse(it).plusMinutes(delay.toLong()).toString(), delay,
                    boardDelayLabel(delay))
            }
            BoardTrain(train.number, train.number, train.name,
                "${train.route.first().station.name} → ${train.route.last().station.name}",
                stop.platform, timing(stop.arrival), timing(stop.departure))
        }
    }
    val liveTrains = remember(report) { report?.trains?.boardTrains().orEmpty() }
    val trains = if (api == null) samples else liveTrains
    val anchor = remember(report) {
        report?.let { Instant.ofEpochMilli(it.fetchedAt).atZone(trackZone).toLocalTime() }
    }
    var query by rememberSaveable { mutableStateOf("") }
    var movements by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var platforms by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var delayedOnly by rememberSaveable { mutableStateOf(false) }
    var filtersOpen by rememberSaveable { mutableStateOf(false) }
    var sort by rememberSaveable { mutableStateOf(BoardSort.ARRIVAL) }
    var sortOpen by remember { mutableStateOf(false) }
    val filtered = trains.filter { train ->
        (train.number.contains(query.trim(), true) || train.name.contains(query.trim(), true)) &&
            (platforms.isEmpty() || train.platform in platforms) &&
            (!delayedOnly || train.delayed) &&
            (movements.isEmpty() ||
                (Movement.ARRIVALS.name in movements && train.arrival != null) ||
                (Movement.DEPARTURES.name in movements && train.departure != null))
    }.let { matches ->
        when (sort) {
            BoardSort.ARRIVAL -> if (anchor == null) matches.sortedBy { it.arrival?.scheduled ?: "99:99" }
                else matches.sortedBy { it.arrival?.sortTime(anchor) ?: Int.MAX_VALUE }
            BoardSort.DEPARTURE -> if (anchor == null) matches.sortedBy { it.departure?.scheduled ?: "99:99" }
                else matches.sortedBy { it.departure?.sortTime(anchor) ?: Int.MAX_VALUE }
            BoardSort.DELAY -> matches.sortedByDescending(BoardTrain::delay)
        }
    }
    OtherScreen(station.name, back, actions = {
        if (api == null) PreviewRefreshButton(refresh) else {
            IconButton(onClick = {
                if (!loading && refresh.refresh()) scope.launch { load(force = true) }
            },
                modifier = Modifier.semantics { contentDescription = "Refresh upcoming trains" }) { TrackIcon(TrackGlyph.REFRESH) }
        }
    }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                val currentReport = report
                val subtitle = when {
                    api == null -> "Next 8 hours · Sample updated ${sampleTime(refresh.updatedAt)}"
                    currentReport != null -> "Next 8 hours · Checked ${sampleTime(currentReport.fetchedAt)}"
                    else -> "Next 8 hours"
                }
                OtherResultHeader("Upcoming trains", station.code, subtitle, OtherFeatureIcon.UPCOMING)
            }
            item {
                SearchToolbar(query, { query = it }, "Train name or number") {
                    val active = movements.size + platforms.size + if (delayedOnly) 1 else 0
                    SearchTool("Train filters", SearchGlyph.FILTER, { filtersOpen = true }, active)
                    SearchTool("Sort", SearchGlyph.SORT, { sortOpen = true })
                }
            }
            error?.let { message -> item { Text(message, color = MaterialTheme.colorScheme.error) } }
            if (api != null && report == null && error == null) item { CircularProgressIndicator() }
            else if (filtered.isEmpty() && (api == null || report != null)) item {
                Text(when {
                    trains.isNotEmpty() -> "No trains match your search or filters."
                    api != null -> "No upcoming trains reported for this station."
                    else -> "No sample upcoming trains for this station."
                })
            }
            items(filtered, key = BoardTrain::key) { train ->
                OtherPanel {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(train.number, color = MaterialTheme.colorScheme.primary)
                            Text(train.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                            Text(train.route, style = MaterialTheme.typography.bodySmall)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            OtherBadge(if (train.cancelled) "Cancelled" else "Platform ${train.platform ?: "—"}",
                                alert = train.cancelled)
                            if (train.onTime) {
                                val green = Color(0xFF39CB72)
                                Canvas(Modifier.size(18.dp).clearAndSetSemantics { contentDescription = "On time" }) {
                                    drawCircle(Brush.radialGradient(listOf(green.copy(alpha = .65f), Color.Transparent)))
                                    drawCircle(green, radius = 4.dp.toPx())
                                }
                            }
                        }
                    }
                    HorizontalDivider()
                    train.arrival?.let { TimingRow("Arrival", it) }
                    train.departure?.let { TimingRow("Departure", it) }
                }
            }
        }
    }
    if (sortOpen) {
        ResultsSortSheet(BoardSort.entries, sort, BoardSort::label, BoardSort::detail,
            close = { sortOpen = false }, select = { sort = it })
    }
    if (filtersOpen) {
        ResultsOptionsSheet(
            "Train filters", "Narrow the station board by movement, delay or platform.",
            SearchGlyph.FILTER, close = { filtersOpen = false },
            clear = { movements = arrayListOf(); delayedOnly = false; platforms = arrayListOf() }
        ) {
            Text("Arrivals and departures", style = MaterialTheme.typography.titleSmall)
            Movement.entries.forEach { option ->
                val checked = option.name in movements
                ResultsOption(option.label, checked) {
                    movements = ArrayList(if (checked) movements - option.name else movements + option.name)
                }
            }
            ResultsOption("Delayed trains only", delayedOnly) { delayedOnly = !delayedOnly }
            Text("Platform", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(platforms.isEmpty(), { platforms = arrayListOf() }, label = { Text("All platforms") })
                trains.mapNotNull(BoardTrain::platform).distinct().sorted().forEach { value ->
                    FilterChip(value in platforms, {
                        platforms = ArrayList(if (value in platforms) platforms - value else platforms + value)
                    }, label = { Text(value) })
                }
            }
        }
    }
}

@Composable
private fun TimingRow(label: String, timing: BoardTiming) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            timing.scheduled?.let { Text("Scheduled ${timetableTime(it)}", style = MaterialTheme.typography.bodySmall) }
            if (timing.showsExpected) {
                Text("Expected ${timetableTime(timing.expected)}", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
            }
        }
        timing.delayLabel?.let { OtherBadge(it, alert = timing.delayed) }
    }
}
