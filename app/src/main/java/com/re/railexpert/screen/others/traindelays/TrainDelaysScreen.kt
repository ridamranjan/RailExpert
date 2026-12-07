package com.re.railexpert.screen.others.traindelays

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.re.railexpert.screen.others.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalFocusManager
import com.re.railexpert.backend.BackendConfig
import com.re.railexpert.screen.common.RailSuggestion
import com.re.railexpert.screen.common.RailSuggestionField
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.text.NumberFormat
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlin.math.roundToInt

private val delaySamples = mapOf(
    "11020" to listOf(12, 0, 28, 8),
    "12841" to listOf(0, 9, 15, 32),
    "12002" to listOf(0, 4, 0, 8),
    "11019" to listOf(18, 23, 6, 0)
)
private val sampleDate = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH)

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

    OtherScreen("Train Delays", back) { insets ->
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
                Button(showHistory, Modifier.fillMaxWidth(), enabled = (directory != null || api != null) &&
                    query.isNotBlank() && (api == null || !submitted || number == null || report != null)) {
                    Text("Show delay history")
                }
            }
            if (submitted) {
                if (api != null) {
                    val data = report?.getOrNull()
                    when {
                        number == null -> OtherPanel { Text("Choose a train name or enter its five-digit number.") }
                        report == null -> OtherPanel { CircularProgressIndicator() }
                        data == null -> OtherPanel {
                            val message = report?.exceptionOrNull() as? java.io.IOException
                            Text(message?.message ?: "Could not load delay history.")
                            TextButton(showHistory) { Text("Retry") }
                        }
                        else -> LiveDelayResults(number, data, train?.name)
                    }
                } else if (train == null || delays == null) {
                    OtherPanel {
                        Text(if (train == null) "Choose a train from the directory."
                        else "No sample delay history for this train. Try train 11020.")
                    }
                } else {
                    OtherPanel {
                        Text(train.label, style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OtherBadge("Average delay ${delays.average().roundToInt()} min")
                            OtherBadge("Longest ${delays.max()} min", alert = true)
                        }
                    }
                    val today = LocalDate.now(otherRailZone)
                    delays.forEachIndexed { index, minutes ->
                        OtherPanel {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically) {
                                Text(today.minusDays(index + 1L).format(sampleDate))
                                OtherBadge(if (minutes == 0) "On time" else "$minutes min late", alert = minutes >= 15)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveDelayResults(number: String, data: TrainDelayReport, directoryName: String?) {
    val format = remember { NumberFormat.getNumberInstance().apply { maximumFractionDigits = 1 } }
    fun minutes(value: Double) = format.format(value)
    OtherPanel {
        val name = data.trainName.ifBlank { directoryName.orEmpty() }
        Text(listOf(number, name).filter(String::isNotBlank).joinToString(" · "), style = MaterialTheme.typography.titleMedium)
        val subtitle = listOfNotNull(data.period.ifBlank { null }, data.totalRuns?.let { "$it completed runs" })
        if (subtitle.isNotEmpty()) Text(subtitle.joinToString(" · "), style = MaterialTheme.typography.bodySmall)
        if (data.averageMinutes != null || data.destinationArrivalMinutes != null) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                data.averageMinutes?.let { OtherBadge("Average delay ${minutes(it)} min") }
                data.destinationArrivalMinutes?.let { OtherBadge("Destination avg. ${minutes(it)} min") }
            }
        }
    }
    if (data.stations.isEmpty()) OtherPanel { Text("No station delay averages were reported.") }
    data.stations.forEach { station ->
        OtherPanel {
            Text("${station.code} · ${station.name}", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                station.arrivalMinutes?.let { OtherBadge("Arrival ${minutes(it)} min", alert = it >= 15) }
                station.departureMinutes?.let { OtherBadge("Departure ${minutes(it)} min", alert = it >= 15) }
            }
        }
    }
}
