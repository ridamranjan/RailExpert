package com.re.railexpert.screen.track

import com.re.railexpert.screen.common.timetableTime
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp

internal val trackingLate = Color(0xFFFF846F)

private enum class StopState(val caption: String, val background: Color) {
    PASSED("Passed", Color(0xFF2C2C2C)),
    CURRENT("Current location", Color(0xFF162B1E)),
    NEXT("Next stop", Color.Black),
    UPCOMING("Upcoming", Color.Black)
}
private data class RouteSection(val from: Int, val endExclusive: Int, val intermediate: Boolean)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TrackTimeline(train: SampleTrain, current: Int, next: Int, modifier: Modifier = Modifier) {
    var expanded by rememberSaveable { mutableStateOf(intArrayOf()) }
    var selected by rememberSaveable { mutableIntStateOf(-1) }
    val sections = remember(train) {
        buildList {
            var index = 0
            while (index < train.route.size) {
                val intermediate = train.route[index].intermediate
                val end = if (intermediate) {
                    (index until train.route.size).firstOrNull { !train.route[it].intermediate } ?: train.route.size
                } else index + 1
                add(RouteSection(index, end, intermediate))
                index = end
            }
        }
    }
    val list = rememberLazyListState()
    val colors = MaterialTheme.colorScheme

    Column(modifier.fillMaxWidth()) {
        Surface(color = colors.surfaceContainerHighest, contentColor = colors.onSurfaceVariant) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                Text("Arrival", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                Text("Station", Modifier.weight(2f), style = MaterialTheme.typography.labelMedium)
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    Text("Departure", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        LazyColumn(state = list, modifier = Modifier.fillMaxSize()) {
            var lastDay: Int? = null
            sections.forEach { section ->
                val indices = section.from until section.endExclusive
                val isOpen = section.from in expanded
                val firstDay = train.route[section.from].day
                if (firstDay != lastDay) {
                    lastDay = firstDay
                    item(key = "day-${section.from}") { TrackDay(firstDay) }
                }
                if (section.intermediate) {
                    item(key = "group-${section.from}") {
                        val currentStation = train.route.getOrNull(current)?.station?.name?.takeIf { current in indices }
                        val groupState = if (!isOpen && currentStation != null) StopState.CURRENT else stateFor(section.from, current, next)
                        PassingStations(indices.count(), isOpen, currentStation, groupState) {
                            expanded = if (isOpen) expanded.filter { it != section.from }.toIntArray() else expanded + section.from
                        }
                    }
                }
                if (!section.intermediate || isOpen) {
                    indices.forEach { index ->
                        val day = train.route[index].day
                        if (day != lastDay) {
                            lastDay = day
                            item(key = "day-$index") { TrackDay(day) }
                        }
                        addTimelineStop(train, index, current, next) { selected = index }
                    }
                }
            }
        }
    }
    val selectedIndex = selected
    if (selectedIndex in train.route.indices) {
        val stop = train.route[selectedIndex]
        val following = train.route.drop(selectedIndex + 1).takeWhile(TrackStop::intermediate)
        ModalBottomSheet(onDismissRequest = { selected = -1 }) {
            LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                item {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text(stop.station.name, style = MaterialTheme.typography.titleLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            StopTiming("Arrival", stop.arrival, stop.observedArrival, train.live != null,
                                selectedIndex, current, next, Modifier.weight(1f))
                            StopTiming("Departure", stop.departure, stop.observedDeparture, train.live != null,
                                selectedIndex, current, next, Modifier.weight(1f))
                        }
                        Text(if (following.isEmpty()) "No following intermediate stations" else "Following intermediate stations",
                            style = MaterialTheme.typography.titleSmall)
                    }
                }
                following.indices.forEach { offset ->
                    addTimelineStop(train, selectedIndex + offset + 1, current, next)
                }
            }
        }
    }
}

private fun stateFor(index: Int, current: Int, next: Int) = when {
    index < current -> StopState.PASSED
    index == current -> StopState.CURRENT
    index == next -> StopState.NEXT
    else -> StopState.UPCOMING
}

private fun LazyListScope.addTimelineStop(
    train: SampleTrain, index: Int, current: Int, next: Int, open: (() -> Unit)? = null
) {
    item(key = "station-$index") {
        TimelineStop(train.route[index], stateFor(index, current, next), index == 0, index == train.route.lastIndex,
            train.live != null, open)
    }
}

@Composable
private fun TrackDay(day: Int) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().background(colors.surfaceContainerLowest).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        HorizontalDivider(Modifier.weight(1f))
        Text("Day $day", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        HorizontalDivider(Modifier.weight(1f))
    }
}

@Composable
private fun PassingStations(count: Int, open: Boolean, currentStation: String?, state: StopState, toggle: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    Row(
        Modifier.fillMaxWidth().background(state.background)
            .rail(accent, state.background, dotted = true)
            .clickable(role = Role.Button, onClick = toggle)
            .semantics { stateDescription = if (open) "Expanded" else "Collapsed" }
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Spacer(Modifier.weight(1f))
        Column(Modifier.weight(3f).heightIn(min = 48.dp), verticalArrangement = Arrangement.Center) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val label = if (count == 1) "1 intermediate station" else "$count intermediate stations"
                Text("$label ${if (open) "▴" else "▾"}", color = accent, style = MaterialTheme.typography.labelLarge)
                HorizontalDivider(Modifier.weight(1f))
            }
            if (!open && currentStation != null) Text("Current location · $currentStation", color = Color.White,
                style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun TimelineStop(stop: TrackStop, state: StopState, origin: Boolean, end: Boolean, live: Boolean, open: (() -> Unit)?) {
    val colors = MaterialTheme.colorScheme
    val marker = when {
        state == StopState.CURRENT -> if (stop.intermediate) StopMarker.CURRENT_PASS else StopMarker.CURRENT
        state == StopState.NEXT -> StopMarker.FLAG
        stop.intermediate -> StopMarker.DIAMOND
        else -> StopMarker.TRAIN
    }
    val action = if (stop.intermediate || open == null) Modifier
        else Modifier.clickable(role = Role.Button, onClickLabel = "Open station timeline", onClick = open)
    Row(
        Modifier.fillMaxWidth().then(action).background(state.background)
            .rail(colors.primary, state.background, stop.intermediate, marker, origin, end)
            .semantics { stateDescription = state.caption }
            .padding(horizontal = 16.dp, vertical = if (stop.intermediate) 10.dp else 16.dp),
        verticalAlignment = Alignment.Top
    ) {
        TimeCell(stop.arrival, stop.observedArrival, if (origin) "Start" else null, state, live,
            Modifier.weight(1f).padding(end = 19.dp))
        Column(Modifier.weight(2f).padding(end = 7.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(stop.station.name, color = Color.White,
                style = if (stop.intermediate) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                StopTag("${stop.distance} km")
                stop.platform?.takeUnless { stop.intermediate }?.let { StopTag("PF $it") }
            }
            if (state == StopState.CURRENT || state == StopState.NEXT) {
                Text(state.caption, style = MaterialTheme.typography.labelMedium, color = colors.primary)
            }
        }
        TimeCell(stop.departure, stop.observedDeparture, if (end) "End" else null, state, live, Modifier.weight(1f), Alignment.End)
    }
}

@Composable
private fun StopTag(label: String) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(6.dp), color = colors.surfaceContainerHighest, contentColor = colors.onSurfaceVariant) {
        Text(label, Modifier.padding(horizontal = 7.dp, vertical = 2.dp), style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun TimeCell(scheduled: String?, observed: String?, fallback: String?, state: StopState, live: Boolean,
                     modifier: Modifier, align: Alignment.Horizontal = Alignment.Start) {
    val showObservation = scheduled != null && state != StopState.UPCOMING
    Column(modifier, horizontalAlignment = align, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(timetableTime(scheduled ?: fallback), style = MaterialTheme.typography.bodyMedium, color = Color.White)
        if (showObservation || fallback == null) {
            val actual = if (!showObservation) "—" else if (live) timetableTime(observed) else delayedSampleTime(scheduled)
            Text(actual, style = MaterialTheme.typography.bodySmall,
                color = if (showObservation) trackingLate else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun StopTiming(label: String, scheduled: String?, observed: String?, live: Boolean,
                       index: Int, current: Int, next: Int, modifier: Modifier) {
    val actual = if (live) timetableTime(observed) else delayedSampleTime(scheduled)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        Text("Scheduled ${timetableTime(scheduled)}", style = MaterialTheme.typography.bodySmall)
        Text("Actual ${if (index <= current) actual else "—"}", style = MaterialTheme.typography.bodySmall)
        if (index == next) Text("Estimated $actual", color = trackingLate,
            style = MaterialTheme.typography.bodySmall)
    }
}

private fun Modifier.rail(
    ink: Color, background: Color, dotted: Boolean, marker: StopMarker? = null,
    start: Boolean = false, end: Boolean = false
) = drawBehind {
    val x = 2.dp.toPx() + (size.width - 32.dp.toPx()) * .25f
    val y = (if (dotted) 20.dp else 26.dp).toPx().coerceAtMost(size.height)
    drawLine(ink, Offset(x, if (start) y else 0f), Offset(x, if (end) y else size.height), 3.dp.toPx(),
        cap = if (dotted) StrokeCap.Round else StrokeCap.Butt,
        pathEffect = if (dotted) PathEffect.dashPathEffect(floatArrayOf(.7.dp.toPx(), 6.dp.toPx())) else null)
    if (marker != null) drawStopMarker(Offset(x, y), ink, background, marker)
}
