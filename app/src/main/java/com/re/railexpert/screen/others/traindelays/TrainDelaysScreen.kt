package com.re.railexpert.screen.others.traindelays

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import com.re.railexpert.screen.track.StopMarker
import com.re.railexpert.screen.track.drawStopMarker
import com.re.railexpert.screen.track.trackTrains
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.re.railexpert.screen.others.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalFocusManager
import com.re.railexpert.backend.BackendConfig
import com.re.railexpert.screen.common.RailSuggestion
import com.re.railexpert.screen.common.RailSuggestionField
import java.text.NumberFormat
import kotlinx.coroutines.CancellationException

private val delaySamples = mapOf(
    "11020" to listOf(12, 0, 28, 8),
    "12841" to listOf(0, 9, 15, 32),
    "12002" to listOf(0, 4, 0, 8),
    "11019" to listOf(18, 23, 6, 0)
)

@Composable
internal fun TrainDelaysScreen(back: () -> Unit) {
    val catalog = rememberOtherTrains()
    val directory = catalog?.getOrNull()
    val focus = LocalFocusManager.current
    val api = BackendConfig.otherFeatures
    var query by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    val train = if (submitted) directory?.resolve(query) else null
    val number = if (submitted) train?.number ?: query.trim().takeIf { it.matches(Regex("[0-9]{5}")) } else null
    val delays = train?.let { delaySamples[it.number] }
    val report by key(api, number, attempt) {
        produceState<Result<TrainDelayReport>?>(null, api, number, attempt) {
            if (api != null && number != null) {
                value = try {
                    Result.success(api.trainDelays(number).delayReport(number))
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    Result.failure(failure)
                }
            }
        }
    }
    val showHistory: () -> Unit = { focus.clearFocus(); submitted = true; attempt++ }

    if (submitted && number != null) {
        val close = { submitted = false }
        BackHandler(onBack = close)
        val sample = remember(number, delays) {
            if (api != null || delays == null) null else {
                val stops = trackTrains.firstOrNull { it.number == number }?.route.orEmpty().filterNot { it.intermediate }
                val stations = stops.mapIndexed { index, stop ->
                    val sampleIndex = index * delays.lastIndex / stops.lastIndex.coerceAtLeast(1)
                    val minutes = delays[sampleIndex].toDouble()
                    StationDelay(stop.station.code, stop.station.name, minutes.takeIf { stop.arrival != null },
                        minutes.takeIf { stop.departure != null })
                }
                TrainDelayReport(train?.name.orEmpty(), "Sample delay history", null, delays.average(),
                    delays.last().toDouble(), stations)
            }
        }
        val data = if (api == null) sample else report?.getOrNull()
        OtherScreen("Delay history", close, titleIcon = OtherFeatureIcon.DELAYS) { insets ->
            when {
                data != null -> DelayResults(number, data, train?.name, insets)
                else -> Column(Modifier.fillMaxSize().padding(insets).padding(16.dp)) {
                    OtherPanel {
                        when {
                            api == null -> Text("No sample delay history for this train. Try train 11020.")
                            report == null -> CircularProgressIndicator()
                            else -> {
                                val message = report?.exceptionOrNull() as? java.io.IOException
                                Text(message?.message ?: "Could not load delay history.")
                                TextButton(showHistory) { Text("Retry") }
                            }
                        }
                    }
                }
            }
        }
        return
    }

    OtherScreen("Train Delays", back, titleIcon = OtherFeatureIcon.DELAYS) { insets ->
        Column(Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OtherResultHeader("Delay history", if (api == null) "Sample arrivals" else "RailKit averages",
                if (api == null) "Look up recent arrival delays for a train."
                else "Look up average arrival and departure delays by station.", OtherFeatureIcon.DELAYS)
            OtherPanel {
                when {
                    directory != null || api != null -> RailSuggestionField(
                        label = "Train name or number", value = query,
                        edit = { query = it; submitted = false }, category = "Trains",
                        suggestions = { text -> directory?.suggest(text).orEmpty().map { RailSuggestion(it.number, it.name, it.label) } },
                        submit = showHistory
                    )
                    catalog == null -> CircularProgressIndicator()
                    else -> Text("Train directory is unavailable.")
                }
                Button(showHistory, Modifier.fillMaxWidth(), enabled = (directory != null || api != null) && query.isNotBlank()) {
                    Text("Show delay history")
                }
            }
            if (submitted) OtherPanel { Text("Choose a train name or enter its five-digit number.") }
        }
    }
}

@Composable
private fun DelayResults(number: String, data: TrainDelayReport, directoryName: String?, insets: PaddingValues) {
    val colors = MaterialTheme.colorScheme
    val format = remember { NumberFormat.getNumberInstance().apply { maximumFractionDigits = 1 } }
    fun minutes(value: Double) = "${format.format(value)} min"
    LazyColumn(Modifier.fillMaxSize().padding(insets), contentPadding = PaddingValues(16.dp)) {
        item {
            Surface(shape = RoundedCornerShape(24.dp), color = colors.primaryContainer,
                contentColor = colors.onPrimaryContainer, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.background(Brush.linearGradient(listOf(
                    colors.onPrimaryContainer.copy(alpha = .10f), colors.primaryContainer
                ))).padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Train $number", style = MaterialTheme.typography.labelLarge)
                    Text(data.trainName.ifBlank { directoryName ?: number },
                        style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    val subtitle = listOfNotNull(data.period.ifBlank { null }, data.totalRuns?.let { "$it completed runs" })
                    if (subtitle.isNotEmpty()) Text(subtitle.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OtherBadge("Average delay ${data.averageMinutes?.let(::minutes) ?: "—"}")
                        OtherBadge("Destination average ${data.destinationArrivalMinutes?.let(::minutes) ?: "—"}")
                    }
                }
            }
            Text("Station delay averages", Modifier.padding(top = 22.dp, bottom = 8.dp),
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            if (data.stations.isEmpty()) Text("No station delay averages were reported.")
        }
        itemsIndexed(data.stations) { index, station ->
            val first = index == 0
            val last = index == data.stations.lastIndex
            val marker = when {
                last -> StopMarker.FLAG
                first -> StopMarker.TRAIN
                else -> StopMarker.CURRENT
            }
            Surface(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = if (first) 20.dp else 0.dp, topEnd = if (first) 20.dp else 0.dp,
                    bottomStart = if (last) 20.dp else 0.dp, bottomEnd = if (last) 20.dp else 0.dp),
                color = if (index % 2 == 0) colors.surfaceContainerLow else colors.surface
            ) {
                Column(Modifier.drawBehind {
                    val center = Offset(23.dp.toPx(), 26.dp.toPx())
                    drawLine(colors.primary, Offset(center.x, if (first) center.y else 0f),
                        Offset(center.x, if (last) center.y else size.height), strokeWidth = 2.dp.toPx())
                    drawStopMarker(center, colors.primary, colors.surface, marker)
                }.padding(start = 44.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${station.code} · ${station.name}", style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        station.arrivalMinutes?.let { OtherBadge("Arrival ${minutes(it)}", alert = it >= 15) }
                        station.departureMinutes?.let { OtherBadge("Departure ${minutes(it)}", alert = it >= 15) }
                    }
                }
            }
        }
    }
}
