package com.re.railexpert.screen.track

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.re.railexpert.BackBubble
import com.re.railexpert.ui.theme.RailExpertTheme
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalTime
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val reportTime = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.of("Asia/Kolkata"))

private fun delayedSampleTime(time: String?): String =
    time?.let { LocalTime.parse(it).plusMinutes(12).toString() } ?: "—"

private enum class PreviewMode(val label: String) { NTES("NTES"), GPS("GPS"), CELL("Cell Tower") }

@Composable
internal fun TrackRunScreen(train: SampleTrain, onBack: () -> Unit) {
    var showMap by rememberSaveable { mutableStateOf(false) }
    var mode by rememberSaveable { mutableStateOf(PreviewMode.NTES) }
    var modeMenu by remember { mutableStateOf(false) }
    var pendingMode by rememberSaveable { mutableStateOf<PreviewMode?>(null) }
    var footerExpanded by rememberSaveable { mutableStateOf(false) }
    var learning by rememberSaveable { mutableStateOf(false) }
    var updateCount by rememberSaveable { mutableIntStateOf(0) }
    var reportAt by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    var nextRefresh by rememberSaveable { mutableLongStateOf(0) }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    val remaining = ((nextRefresh - now).coerceAtLeast(0) + 999) / 1_000
    LaunchedEffect(nextRefresh) {
        now = SystemClock.elapsedRealtime()
        while (now < nextRefresh) {
            delay(250)
            now = SystemClock.elapsedRealtime()
        }
    }

    val currentIndex = (1 + updateCount).coerceAtMost(train.route.lastIndex - 1)
    val current = train.route[currentIndex]
    val nextIndex = train.route.indices.first { it > currentIndex && !train.route[it].intermediate }
    val next = train.route[nextIndex]
    val originDate = remember {
        LocalDate.now(ZoneId.of("Asia/Kolkata")).format(DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH))
    }

    RailExpertTheme(darkTheme = true) {
        val colors = MaterialTheme.colorScheme
        Box(Modifier.fillMaxSize().background(Color(0xFF0A110E)), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = 680.dp).fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    BackBubble("Back", onBack)
                    Box(Modifier.weight(1f).padding(start = 4.dp)) {
                        Column {
                            Text("Train ${train.number}", style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold, color = colors.onBackground)
                            Text(originDate, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        }
                    }
                    TextButton({ modeMenu = true }) { Text(mode.label) }
                    TextButton({ showMap = !showMap }) { Text(if (showMap) "Timeline" else "Map") }
                    DropdownMenu(expanded = modeMenu, onDismissRequest = { modeMenu = false }) {
                        PreviewMode.entries.forEach { item ->
                            DropdownMenuItem(text = { Text(item.label) }, onClick = {
                                modeMenu = false
                                if (item == PreviewMode.NTES) {
                                    mode = item
                                    learning = false
                                } else if (item != mode) pendingMode = item
                            })
                        }
                    }
                }
                Text(train.name, style = MaterialTheme.typography.headlineSmall,
                    color = colors.onBackground, fontWeight = FontWeight.Bold)
                if (showMap) {
                    TrackRouteMap(train, currentIndex, Modifier.weight(1f))
                } else {
                    TrackTimeline(train, currentIndex, nextIndex, Modifier.weight(1f))
                }
                TrackFooter(
                    train = train, current = current, next = next, mode = mode, count = updateCount, reportAt = reportAt,
                    progress = currentIndex.toFloat() / train.route.lastIndex, remaining = remaining,
                    expanded = footerExpanded, toggleExpanded = { footerExpanded = !footerExpanded },
                    learning = learning, toggleLearning = { learning = !learning },
                    refresh = {
                        if (remaining == 0L) {
                            now = SystemClock.elapsedRealtime()
                            nextRefresh = now + 60_000L
                            updateCount++
                            reportAt = System.currentTimeMillis()
                        }
                    }
                )
            }
        }
        pendingMode?.let { target ->
            AlertDialog(
                onDismissRequest = { pendingMode = null },
                title = { Text("Switch to ${target.label}?") },
                text = { Text("This preview uses a sample position. It does not access device location or collect cell information.") },
                confirmButton = {
                    TextButton({
                        mode = target
                        learning = false
                        pendingMode = null
                    }) { Text("Switch") }
                },
                dismissButton = { TextButton({ pendingMode = null }) { Text("Cancel") } }
            )
        }
    }
}

private data class TimelinePart(val stops: List<TrackStop>, val startIndex: Int)

@Composable
private fun TrackTimeline(train: SampleTrain, currentIndex: Int, nextIndex: Int, modifier: Modifier = Modifier) {
    val parts = remember(train) {
        buildList {
            var index = 0
            while (index < train.route.size) {
                val first = train.route[index]
                val stops = if (first.intermediate) train.route.drop(index)
                    .takeWhile { it.intermediate && it.day == first.day } else listOf(first)
                add(TimelinePart(stops, index))
                index += stops.size
            }
        }
    }
    var expanded by rememberSaveable { mutableStateOf(intArrayOf()) }
    var expandedStop by rememberSaveable { mutableIntStateOf(-1) }
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text("Arrival", Modifier.weight(1f), color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
            Text("Station", Modifier.weight(2f), color = colors.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
            Text("Departure", Modifier.weight(1f), color = colors.onSurfaceVariant, textAlign = TextAlign.End,
                style = MaterialTheme.typography.labelMedium)
        }
        LazyColumn(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            parts.forEachIndexed { partIndex, part ->
                val day = part.stops.first().day
                if (partIndex == 0 || day != parts[partIndex - 1].stops.first().day) {
                    item(key = "day-$day") { Text("Day $day", Modifier.padding(top = 4.dp, bottom = 2.dp),
                        style = MaterialTheme.typography.labelMedium, color = colors.primary) }
                }
                if (part.stops.first().intermediate) {
                    val open = part.startIndex in expanded
                    item(key = "group-${part.startIndex}") {
                        Surface(
                            modifier = Modifier.fillMaxWidth().clickable {
                                expanded = if (open) expanded.filter { it != part.startIndex }.toIntArray()
                                else expanded + part.startIndex
                            },
                            color = colors.surfaceVariant, shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(Modifier.padding(horizontal = 11.dp, vertical = 9.dp)) {
                                Text(
                                    "${part.stops.size} intermediate ${if (part.stops.size == 1) "station" else "stations"} ${if (open) "▴" else "▾"}",
                                    style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant
                                )
                                if (!open && currentIndex in part.startIndex until part.startIndex + part.stops.size) {
                                    Text("Current location · ${train.route[currentIndex].station.name}",
                                        style = MaterialTheme.typography.bodySmall, color = colors.primary)
                                }
                            }
                        }
                    }
                    if (open) part.stops.forEachIndexed { offset, stop ->
                        val index = part.startIndex + offset
                        addStop(stop, index, currentIndex, nextIndex, expandedStop) { expandedStop = if (expandedStop == index) -1 else index }
                    }
                } else {
                    val index = part.startIndex
                    addStop(part.stops.first(), index, currentIndex, nextIndex, expandedStop) { expandedStop = if (expandedStop == index) -1 else index }
                }
            }
        }
    }
}

private fun LazyListScope.addStop(
    stop: TrackStop, index: Int, currentIndex: Int, nextIndex: Int, expandedStop: Int, onToggle: () -> Unit
) {
    item(key = stop.station.code) {
        val colors = MaterialTheme.colorScheme
        val current = index == currentIndex
        val next = index == nextIndex
        val marked = current || next
        val surface = when {
            current -> colors.primaryContainer
            next -> colors.secondaryContainer
            else -> colors.surface
        }
        val ink = if (current) colors.onPrimaryContainer else colors.onSurface
        Surface(modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle), color = surface,
            contentColor = ink, shape = RoundedCornerShape(12.dp)) {
            Column(Modifier.padding(horizontal = 10.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TimelineTime(stop.arrival, index, currentIndex, next, Modifier.weight(1f))
                    Column(Modifier.weight(2f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Box(Modifier.size(if (stop.intermediate) 5.dp else 8.dp).background(
                                if (marked) colors.primary else colors.outline, CircleShape))
                            Text(stop.station.name, fontWeight = if (marked) FontWeight.Bold else FontWeight.Medium,
                                style = MaterialTheme.typography.bodyMedium)
                        }
                        Text(listOfNotNull(stop.station.code, stop.platform?.let { "PF $it" }, "${stop.distance} km").joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        if (current || next) Text(if (current) "Current location" else "Next stop",
                            style = MaterialTheme.typography.labelSmall)
                    }
                    TimelineTime(stop.departure, index, currentIndex, next, Modifier.weight(1f), end = true)
                }
                AnimatedVisibility(expandedStop == index) {
                    Column {
                        HorizontalDivider()
                        Text("Scheduled arrival ${stop.arrival ?: "—"} · Departure ${stop.departure ?: "—"}",
                            style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 5.dp))
                        Text(if (index <= currentIndex) {
                            "Sample actual arrival ${delayedSampleTime(stop.arrival)} · Departure ${delayedSampleTime(stop.departure)}"
                        } else if (next) "Sample expected arrival ${delayedSampleTime(stop.arrival)}" else "Upcoming · Schedule shown",
                            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun TimelineTime(
    scheduled: String?, index: Int, currentIndex: Int, next: Boolean, modifier: Modifier, end: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier, horizontalAlignment = if (end) Alignment.End else Alignment.Start) {
        Text(scheduled ?: "—", style = MaterialTheme.typography.bodyMedium)
        if (scheduled != null && (index <= currentIndex || next)) {
            Text(delayedSampleTime(scheduled), style = MaterialTheme.typography.labelSmall, color = colors.primary)
        }
    }
}

@Composable
private fun TrackFooter(
    train: SampleTrain,
    current: TrackStop,
    next: TrackStop,
    mode: PreviewMode,
    count: Int,
    reportAt: Long,
    progress: Float,
    remaining: Long,
    expanded: Boolean,
    toggleExpanded: () -> Unit,
    learning: Boolean,
    toggleLearning: () -> Unit,
    refresh: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.surface, shape = RoundedCornerShape(19.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${current.station.name} · 12 min late", fontWeight = FontWeight.SemiBold)
                    val freshness = if (count == 0) "Sample report" else "Sample report refreshed"
                    Text("${mode.label} · $freshness", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    Text("Updated ${reportTime.format(Instant.ofEpochMilli(reportAt))} IST",
                        style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                }
                TextButton(refresh, enabled = remaining == 0L) { Text(if (remaining == 0L) "Refresh" else "${remaining}s") }
                TextButton(toggleExpanded) { Text(if (expanded) "Less" else "More") }
            }
            AnimatedVisibility(expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    HorizontalDivider()
                    Text("Origin · ${train.route.first().station.name} · ${train.route.first().departure ?: "—"}")
                    Text("Next stop · ${next.station.name} · ${next.arrival ?: "—"}")
                    Text("Destination · ${train.route.last().station.name} · ${train.route.last().arrival ?: "—"}")
                    if (mode == PreviewMode.GPS) {
                        TextButton(toggleLearning) { Text(if (learning) "Stop learning" else "Learn this route") }
                        if (learning) Text("Learning preview · no device data collected", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}
