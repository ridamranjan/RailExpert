package com.re.railexpert.screen.track

import com.re.railexpert.screen.common.timetableTime
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.re.railexpert.data.station.StationEntry
import com.re.railexpert.backend.api.TrackApi
import java.time.LocalTime

internal data class PairResult(
    val train: SampleTrain,
    val departure: TrackStop,
    val arrival: TrackStop,
    val duration: String? = null
)

internal suspend fun TrackApi.pairResults(from: StationEntry, to: StationEntry): List<PairResult> {
    val rows = between(from.canonicalCode, to.canonicalCode)
    return (0 until rows.length()).mapNotNull { index ->
        val row = rows.getJSONObject(index)
        val number = row.trackValue("train_no")
        val start = row.trackValue("from_stn_code")
        val end = row.trackValue("to_stn_code")
        if (!number.matches(Regex("[0-9]{5}")) || start != from.canonicalCode || end != to.canonicalCode) {
            return@mapNotNull null
        }
        val departure = TrackStop(from, null, trackClock(row.trackValue("from_time")))
        val arrival = TrackStop(to, trackClock(row.trackValue("to_time")), null)
        val train = SampleTrain(number, row.trackValue("train_name").ifBlank { number },
            emptyList(), row.trackValue("train_type_name"))
        PairResult(train, departure, arrival, row.trackValue("travel_time").ifBlank { null })
    }.distinctBy { it.train.number }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StationPairResults(
    from: StationEntry, to: StationEntry, live: Boolean, result: Result<List<PairResult>>?,
    retry: () -> Unit, onBack: () -> Unit, open: (String) -> Unit
) {
    val samples = remember(from, to) {
        trackTrains.mapNotNull { train ->
            train.segment(from, to)?.let { (departure, arrival) -> PairResult(train, departure, arrival) }
        }
    }
    val matches = if (live) result?.getOrNull().orEmpty() else samples
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Scaffold(
            modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                TopAppBar(
                    title = { Text("${from.code} → ${to.code}", Modifier.semantics { heading() }) },
                    navigationIcon = {
                        IconButton(onBack, Modifier.semantics { contentDescription = "Back" }) {
                            TrackIcon(TrackGlyph.BACK)
                        }
                    },
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
                )
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when {
                    live && result == null -> item { CircularProgressIndicator() }
                    live && result?.isFailure == true -> item {
                        Text(result.exceptionOrNull()?.takeIf { it is java.io.IOException }?.message
                            ?: "Could not load trains between these stations.")
                        OutlinedButton(retry) { Text("Retry") }
                    }
                    matches.isEmpty() -> item {
                        Text(if (live) "No trains found between these stations." else "No sample trains found between these stations.")
                    }
                }
                items(matches, key = { it.train.number }) { result ->
                    PairResultCard(result, from, to) { open(result.train.number) }
                }
            }
        }
    }
}

@Composable
private fun PairResultCard(result: PairResult, from: StationEntry, to: StationEntry, open: () -> Unit) {
    val typography = MaterialTheme.typography
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    OutlinedCard(onClick = open, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(result.train.name, style = typography.titleMedium)
            val metadata = listOfNotNull("Train ${result.train.number}", result.train.serviceType.ifBlank { null },
                result.duration ?: result.durationLabel())
            Text(metadata.joinToString(" · "), style = typography.bodySmall, color = secondary)
            HorizontalDivider()
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                EndpointTime("Departs", result.departure.departure, from, Modifier.weight(1f))
                EndpointTime("Arrives", result.arrival.arrival, to, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun EndpointTime(title: String, time: String?, station: StationEntry, modifier: Modifier) {
    val typography = MaterialTheme.typography
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = typography.labelMedium, color = secondary)
        Text(timetableTime(time), style = typography.titleMedium)
        Text(station.label, style = typography.bodySmall, color = secondary)
    }
}

private fun PairResult.durationLabel(): String? {
    val start = departure.departure?.let(LocalTime::parse) ?: return null
    val end = arrival.arrival?.let(LocalTime::parse) ?: return null
    val minutes = (arrival.day - departure.day) * 1_440 + (end.toSecondOfDay() - start.toSecondOfDay()) / 60
    if (minutes < 0) return null
    return if (minutes >= 60) "${minutes / 60}h ${minutes % 60}m" else "${minutes}m"
}
