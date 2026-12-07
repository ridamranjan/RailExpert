package com.re.railexpert.screen.others.cancelledtrains

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.re.railexpert.screen.common.*
import com.re.railexpert.backend.BackendConfig
import com.re.railexpert.backend.api.sameRailwayDay
import com.re.railexpert.screen.others.*
import com.re.railexpert.screen.track.trackTrains
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class DisruptionSort(val label: String, val detail: String) {
    LATEST("Latest reports", "Keep the order of the disruption board"),
    NUMBER("Train number", "Lowest train number first")
}

private val sampleNotices = listOf(
    sampleDisruption("11020", DisruptionType.FULL, "The sample departure from Bhubaneswar is cancelled for the entire route."),
    sampleDisruption("12841", DisruptionType.PARTIAL, "The sample service terminates at Bhubaneswar instead of Vijayawada."),
    sampleDisruption("12002", DisruptionType.DIVERTED, "The sample service skips Agra Cantt on the diverted route."),
    sampleDisruption("11019", DisruptionType.RESCHEDULED, "The sample departure from Mumbai CSMT moves from 14:00 to 16:30.")
)
private val clockDate = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH).withZone(otherRailZone)

private fun sampleDisruption(number: String, type: DisruptionType, detail: String): Disruption {
    val train = trackTrains.first { it.number == number }
    val origin = train.route.first().station
    val destination = train.route.last().station
    return Disruption(number, number, train.name, type, "", "${origin.code} → ${destination.code}",
        listOf("From" to origin.label, "To" to destination.label, "Notice" to detail))
}

@Composable
internal fun CancelledTrainListScreen(back: () -> Unit) {
    val api = BackendConfig.otherFeatures
    val state = rememberOtherReport("cancelled", api != null, 2 * 60_000L, poll = 5 * 60_000L) {
        requireNotNull(api).cancellations(it)
    }
    val report = state.report
    val notices = if (api == null) sampleNotices else remember(report) { report?.data?.disruptions().orEmpty() }
    val now by produceState(Instant.now()) {
        while (true) {
            delay(1_000)
            value = Instant.now()
        }
    }
    var query by rememberSaveable { mutableStateOf("") }
    var selectedKinds by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var sort by rememberSaveable { mutableStateOf(DisruptionSort.LATEST) }
    var filterMenu by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    val matches = remember(notices, query) { notices.filter { it.matches(query.trim()) } }
    val filtered = matches.filter { selectedKinds.isEmpty() || it.type.name in selectedKinds }
    val results = if (sort == DisruptionSort.NUMBER) filtered.sortedBy { it.number }
        else filtered.sortedByDescending(Disruption::reportedAt)

    OtherScreen("Cancelled Train List", back) { insets ->
        Box(Modifier.fillMaxSize().padding(insets)) {
            DisruptionBackground()
            LazyColumn(
                Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, top = 8.dp, end = 16.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        DisruptionHeader(now, state, api != null)
                        SearchToolbar(query, { query = it }, "Train name, number or station") {
                            SearchTool("Filters", SearchGlyph.FILTER, { filterMenu = true }, selectedKinds.size)
                            SearchTool("Sort", SearchGlyph.SORT, { sortMenu = true })
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            DisruptionCount("Total", matches.size, MaterialTheme.colorScheme.primary)
                            DisruptionType.entries.forEach { type ->
                                DisruptionCount(type.label, matches.count { it.type == type }, type.ink)
                            }
                        }
                        if (api == null || report != null) {
                            val checked = report?.checkedAt ?: state.refresh.updatedAt
                            val stale = report != null &&
                                (!sameRailwayDay(checked, now.toEpochMilli()) || now.toEpochMilli() - checked >= 10 * 60_000L)
                            val status = when {
                                api == null -> "Sample updated ${sampleTime(checked)}"
                                stale -> "Last report · ${clockDate.format(Instant.ofEpochMilli(checked))} ${sampleTime(checked)}"
                                else -> "Checked ${sampleTime(checked)}"
                            }
                            Text("$status · ${results.size} results", style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                state.error?.let { message -> item { OtherPanel { Text(message, color = MaterialTheme.colorScheme.error) } } }
                if (api != null && report == null && state.error == null) item { CircularProgressIndicator() }
                else if (results.isEmpty() && (api == null || report != null)) item {
                    OtherPanel { Text(if (notices.isEmpty()) "No disruptions reported." else "No notices match your search or filters.") }
                }
                items(results, key = Disruption::key) { notice ->
                    val date = notice.date.ifBlank {
                        if (api == null) clockDate.format(Instant.ofEpochMilli(state.refresh.updatedAt)) else ""
                    }
                    DisruptionCard(notice, date)
                }
            }
        }
    }
    if (sortMenu) {
        ResultsSortSheet(DisruptionSort.entries, sort, DisruptionSort::label, DisruptionSort::detail,
            close = { sortMenu = false }, select = { sort = it })
    }
    if (filterMenu) {
        ResultsOptionsSheet(
            "Disruption filters", "Choose the disruption types to show.", SearchGlyph.FILTER,
            close = { filterMenu = false }, clearLabel = "Clear filters", clear = { selectedKinds = arrayListOf() }
        ) {
            DisruptionType.entries.forEach { type ->
                val checked = type.name in selectedKinds
                ResultsOption(type.label, checked, accent = type.ink) {
                    selectedKinds = ArrayList(if (checked) selectedKinds - type.name else selectedKinds + type.name)
                }
            }
        }
    }
}

@Composable
private fun DisruptionHeader(now: Instant, state: OtherReport, live: Boolean) {
    val colors = MaterialTheme.colorScheme
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp),
        color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
        Row(Modifier.padding(17.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            FeatureGlyph(OtherFeatureIcon.CANCELLATIONS, colors.onPrimaryContainer.copy(alpha = .55f), Modifier.size(44.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Service disruptions", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(clockDate.format(now), style = MaterialTheme.typography.bodySmall)
                Text(railwayTime(now.atZone(otherRailZone), withSeconds = true), style = MaterialTheme.typography.titleMedium)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                OtherReportRefreshButton(state, live, "Refresh cancelled train list")
            }
        }
    }
}

@Composable
private fun DisruptionCount(label: String, count: Int, ink: Color) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
        Row(Modifier.padding(horizontal = 9.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(Modifier.size(7.dp).background(ink, CircleShape))
            Text("$label $count", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun DisruptionCard(notice: Disruption, date: String) {
    val colors = MaterialTheme.colorScheme
    var expanded by rememberSaveable { mutableStateOf(false) }
    Card(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface)) {
        Column(Modifier.animateContentSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(3.dp).height(36.dp).background(notice.type.ink, CircleShape))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(notice.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(listOf(notice.type.label, notice.route, date).filter(String::isNotBlank).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                Text(if (expanded) "⌃" else "⌄", style = MaterialTheme.typography.titleMedium)
            }
            if (expanded) {
                HorizontalDivider()
                notice.details.forEach { (label, value) ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                        Text(railwayTextTime(value), Modifier.weight(2f), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun DisruptionBackground() {
    val colors = MaterialTheme.colorScheme
    Canvas(Modifier.fillMaxSize()) {
        val accent = colors.primary
        drawRect(Brush.verticalGradient(listOf(accent.copy(alpha = .10f), colors.background), endY = size.height * .72f))
        val junction = Offset(size.width * .84f, size.height * .37f)
        val line = Path().apply {
            moveTo(size.width * .50f, 0f)
            quadraticTo(size.width * .97f, size.height * .15f, junction.x, junction.y)
            cubicTo(size.width * .65f, size.height * .60f, size.width * .10f, size.height * .58f, size.width * .20f, size.height)
        }
        drawPath(line, accent.copy(alpha = .19f), style = Stroke(1.dp.toPx()))
        drawCircle(accent.copy(alpha = .38f), 4.dp.toPx(), junction)
    }
}
