package com.re.railexpert.screen.track

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.re.railexpert.ui.theme.RailExpertTheme
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val railZone = ZoneId.of("Asia/Kolkata")
private val reportTime = DateTimeFormatter.ofPattern("HH:mm").withZone(railZone)

internal fun delayedSampleTime(time: String?): String =
    time?.let { LocalTime.parse(it).plusMinutes(12).toString() } ?: "—"

private enum class PreviewMode(val label: String, val glyph: TrackGlyph) {
    NTES("NTES", TrackGlyph.WIFI), CELL("Cell Tower", TrackGlyph.CELL), GPS("GPS", TrackGlyph.GPS);
    fun next(): PreviewMode = entries[(ordinal + 1) % entries.size]
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TrackRunScreen(train: SampleTrain, onBack: () -> Unit) {
    var showMap by rememberSaveable { mutableStateOf(false) }
    val views = rememberSaveableStateHolder()
    var mode by rememberSaveable { mutableStateOf(PreviewMode.NTES) }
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
    val originDate = remember { LocalDate.now(railZone).format(DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH)) }

    RailExpertTheme(darkTheme = true) {
        val colors = MaterialTheme.colorScheme
        Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.TopCenter) {
            Scaffold(
                modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
                containerColor = Color.Black,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                topBar = {
                    TopAppBar(
                        title = {
                            Column {
                                Text("Train ${train.number}", Modifier.semantics { heading() })
                                Text(originDate, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                            }
                        },
                        navigationIcon = {
                            IconButton(onBack, modifier = Modifier.semantics { contentDescription = "Back" }) {
                                TrackIcon(TrackGlyph.BACK)
                            }
                        },
                        actions = {
                            val target = mode.next()
                            IconButton(
                                onClick = {
                                    if (target == PreviewMode.NTES) {
                                        mode = target
                                        learning = false
                                    } else pendingMode = target
                                },
                                modifier = Modifier.semantics {
                                    contentDescription = "Tracking mode: ${mode.label}. Switch to ${target.label}"
                                }
                            ) { TrackIcon(mode.glyph) }
                            TextButton({ showMap = !showMap }) { Text(if (showMap) "Timeline" else "Map") }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surface),
                        windowInsets = WindowInsets(0, 0, 0, 0)
                    )
                },
                bottomBar = {
                    TrackRunFooter(
                        train, current, next, mode, updateCount, reportAt, remaining, footerExpanded, learning,
                        onExpansionChange = { footerExpanded = it }, toggleLearning = { learning = !learning },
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
            ) { padding ->
                val body = Modifier.fillMaxSize().padding(padding)
                if (showMap) {
                    views.SaveableStateProvider("map") { TrackRouteMap(train, currentIndex, body.padding(12.dp)) }
                } else {
                    views.SaveableStateProvider("timeline") { TrackTimeline(train, currentIndex, nextIndex, body) }
                }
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

@Composable
private fun TrackRunFooter(
    train: SampleTrain,
    current: TrackStop,
    next: TrackStop,
    mode: PreviewMode,
    count: Int,
    reportAt: Long,
    remaining: Long,
    expanded: Boolean,
    learning: Boolean,
    onExpansionChange: (Boolean) -> Unit,
    toggleLearning: () -> Unit,
    refresh: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var moved by remember { mutableFloatStateOf(0f) }
    val drag = rememberDraggableState { moved += it }
    val threshold = with(LocalDensity.current) { 24.dp.toPx() }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = colors.surface,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(Modifier.fillMaxWidth().animateContentSize()) {
            Box(
                Modifier.fillMaxWidth().height(32.dp)
                    .draggable(drag, Orientation.Vertical, onDragStarted = { moved = 0f }, onDragStopped = {
                        if (moved < -threshold) onExpansionChange(true)
                        if (moved > threshold) onExpansionChange(false)
                    })
                    .clickable(role = Role.Button) { onExpansionChange(!expanded) }
                    .semantics {
                        contentDescription = "Journey progress"
                        stateDescription = if (expanded) "Expanded" else "Collapsed"
                    },
                contentAlignment = Alignment.Center
            ) { Box(Modifier.size(38.dp, 4.dp).background(colors.primary, CircleShape)) }
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    val status = if (mode == PreviewMode.NTES) "Arrived ${current.station.name}" else "Near ${current.station.name}"
                    Text(status, style = MaterialTheme.typography.titleMedium)
                    val update = if (count == 0) "Sample report" else "Sample report refreshed"
                    Text("${mode.label} · $update", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    Text("Updated ${reportTime.format(Instant.ofEpochMilli(reportAt))} IST",
                        style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                }
                if (mode == PreviewMode.GPS) {
                    Surface(shape = CircleShape, color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
                        Text("64 km/h", Modifier.padding(horizontal = 9.dp, vertical = 6.dp), style = MaterialTheme.typography.labelMedium)
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    FilledIconButton(
                        onClick = refresh, enabled = remaining == 0L,
                        modifier = Modifier.semantics {
                            contentDescription = if (remaining == 0L) "Refresh live location" else "Refresh available in $remaining seconds"
                        }
                    ) { TrackIcon(TrackGlyph.REFRESH) }
                    if (remaining > 0L) Text("${remaining}s", style = MaterialTheme.typography.labelSmall)
                }
            }
            AnimatedVisibility(expanded) {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 265.dp).verticalScroll(rememberScrollState())
                        .padding(start = 20.dp, end = 20.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    HorizontalDivider()
                    ProgressTiles(train, current, next)
                    if (mode == PreviewMode.GPS) {
                        OutlinedButton(toggleLearning) { Text(if (learning) "Stop learning" else "Learn this route") }
                        if (learning) Text("Learning preview · no device data collected", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressTiles(train: SampleTrain, current: TrackStop, next: TrackStop) {
    val colors = MaterialTheme.colorScheme
    val origin = train.route.first()
    val destination = train.route.last()
    val progress = (current.distance.toFloat() / destination.distance.coerceAtLeast(1)).coerceIn(0f, 1f)
    JourneyTile(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(origin.station.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Text(destination.station.name, Modifier.weight(1f), textAlign = TextAlign.End,
                style = MaterialTheme.typography.titleSmall)
        }
        Text("${current.distance} / ${destination.distance} km", style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant)
        LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
    }
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        JourneyTile(Modifier.weight(1f).fillMaxHeight()) { ArrivalTile("Next stop", next) }
        JourneyTile(Modifier.weight(1f).fillMaxHeight()) { ArrivalTile("To reach", destination) }
    }
    Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp),
        color = trackingLate.copy(alpha = .14f), contentColor = trackingLate) {
        Text("Total delay · 12 min", Modifier.padding(7.dp), textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun JourneyTile(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier, shape = RoundedCornerShape(10.dp), color = colors.surfaceContainerHigh,
        border = BorderStroke(1.dp, colors.outlineVariant)) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp), content = content)
    }
}

@Composable
private fun ArrivalTile(title: String, stop: TrackStop) {
    val colors = MaterialTheme.colorScheme
    Text(title, color = colors.primary, style = MaterialTheme.typography.labelMedium)
    Text(stop.station.name, style = MaterialTheme.typography.titleSmall)
    Text("Expected ${delayedSampleTime(stop.arrival)}", style = MaterialTheme.typography.bodySmall, color = trackingLate)
}
