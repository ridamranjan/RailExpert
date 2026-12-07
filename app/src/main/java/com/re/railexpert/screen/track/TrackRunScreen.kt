package com.re.railexpert.screen.track

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.re.railexpert.screen.common.railwayTime
import com.re.railexpert.screen.common.railwayTextTime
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.re.railexpert.ui.RailExpertTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val railZone = ZoneId.of("Asia/Kolkata")

@Composable
internal fun delayedSampleTime(time: String?): String =
    time?.let { railwayTime(LocalTime.parse(it).plusMinutes(12)) } ?: "—"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TrackRunScreen(initialTrain: SampleTrain, onBack: () -> Unit, reload: (suspend () -> SampleTrain)? = null) {
    var train by remember(initialTrain) { mutableStateOf(initialTrain) }
    val live = train.live
    val timetable = train.timetable
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(false) }
    var refreshError by remember { mutableStateOf<String?>(null) }
    var showMap by rememberSaveable { mutableStateOf(false) }
    val views = rememberSaveableStateHolder()
    var mode by rememberSaveable { mutableStateOf(TrackingMode.NTES) }
    var pendingMode by rememberSaveable { mutableStateOf<TrackingMode?>(null) }
    var footerExpanded by rememberSaveable { mutableStateOf(false) }
    var learning by rememberSaveable { mutableStateOf(false) }
    var deviceRefresh by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        deviceRefresh++
    }
    fun requestLocation() {
        permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }
    val device = rememberDeviceReading(train, mode, learning, deviceRefresh)
    var updateCount by rememberSaveable { mutableIntStateOf(0) }
    var reportAt by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    var nextRefresh by rememberSaveable { mutableLongStateOf(0) }
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    val remaining = ((nextRefresh - now).coerceAtLeast(0) + 999) / 1_000
    suspend fun refresh() {
        if (loading) return
        loading = true
        try {
            if (reload != null) {
                val updated = reload()
                if (train.live != null && updated.timetable != null) {
                    refreshError = updated.timetable.note
                    return
                }
                train = updated
            }
            updateCount++
            reportAt = System.currentTimeMillis()
            refreshError = null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            refreshError = "Could not update the NTES report."
        } finally {
            loading = false
        }
    }
    LaunchedEffect(lifecycle, initialTrain.number, reload != null) {
        if (reload == null) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(120_000)
                if (SystemClock.elapsedRealtime() >= nextRefresh) refresh()
            }
        }
    }
    LaunchedEffect(nextRefresh) {
        now = SystemClock.elapsedRealtime()
        while (now < nextRefresh) {
            delay(250)
            now = SystemClock.elapsedRealtime()
        }
    }

    val currentIndex = live?.currentIndex ?: if (timetable != null) -1
        else (1 + updateCount).coerceAtMost((train.route.lastIndex - 1).coerceAtLeast(0))
    val current = train.route.getOrNull(currentIndex)
    val mapIndex = when (mode) {
        TrackingMode.NTES -> currentIndex
        TrackingMode.GPS -> -1
        TrackingMode.CELL -> train.route.indexOfFirst { it.station.code == device?.stationCode && !it.intermediate }
    }
    val nextIndex = if (timetable != null) -1
        else train.route.indices.firstOrNull { it > currentIndex && !train.route[it].intermediate } ?: -1
    val next = train.route.getOrNull(nextIndex)
    val date = live?.originDate ?: timetable?.originDate ?: LocalDate.now(railZone).takeIf { timetable == null }
    val originDate = remember(date) {
        date?.format(DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH))
    }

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
                                if (originDate != null) Text(originDate, style = MaterialTheme.typography.labelMedium,
                                    color = colors.onSurfaceVariant)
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
                                    if (target == TrackingMode.NTES) {
                                        mode = target
                                        learning = false
                                    } else pendingMode = target
                                },
                                modifier = Modifier.semantics {
                                    val selected = if (mode == TrackingMode.NTES) live?.source ?: mode.label else mode.label
                                    contentDescription = "Tracking mode: $selected. Switch to ${target.label}"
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
                        train, current, next, mode, updateCount, reportAt, remaining, footerExpanded, learning, loading,
                        refreshError, device,
                        onExpansionChange = { footerExpanded = it }, toggleLearning = { learning = !learning },
                        refresh = {
                            if (mode != TrackingMode.NTES) {
                                if (!context.hasPreciseLocation()) requestLocation() else deviceRefresh++
                            } else if (remaining == 0L && !loading) {
                                now = SystemClock.elapsedRealtime()
                                nextRefresh = now + 60_000L
                                scope.launch { refresh() }
                            }
                        }
                    )
                }
            ) { padding ->
                val body = Modifier.fillMaxSize().padding(padding)
                if (showMap) {
                    views.SaveableStateProvider("map") {
                        TrackRouteMap(train, mapIndex, body.padding(12.dp), device?.position,
                            cellPosition = mode == TrackingMode.CELL)
                    }
                } else {
                    views.SaveableStateProvider("timeline") { TrackTimeline(train, currentIndex, nextIndex, body) }
                }
            }
        }
        pendingMode?.let { target ->
            AlertDialog(
                onDismissRequest = { pendingMode = null },
                title = { Text("Switch to ${target.label}?") },
                text = {
                    Text(if (target == TrackingMode.GPS) "Use your device’s GPS while this tracker is open."
                        else "Use serving cell information to locate stops learned with GPS on this device.")
                },
                confirmButton = {
                    TextButton({
                        mode = target
                        learning = false
                        pendingMode = null
                        if (!context.hasPreciseLocation()) requestLocation()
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
    current: TrackStop?,
    next: TrackStop?,
    mode: TrackingMode,
    count: Int,
    reportAt: Long,
    remaining: Long,
    expanded: Boolean,
    learning: Boolean,
    loading: Boolean,
    refreshError: String?,
    device: DeviceReading?,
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
                    val live = train.live
                    val timetable = train.timetable
                    val status = if (mode != TrackingMode.NTES) device?.status ?: "Waiting for ${mode.label}…"
                        else if (timetable != null) timetable.note
                        else if (live != null) live.status.ifBlank { current?.station?.name ?: "Position unavailable" }
                        else if (mode == TrackingMode.NTES) "Arrived ${current?.station?.name}" else "Near ${current?.station?.name}"
                    Text(railwayTextTime(status), style = MaterialTheme.typography.titleMedium)
                    val update = when {
                        mode != TrackingMode.NTES -> "Device location"
                        loading -> "Updating report…"
                        live != null -> "Live report"
                        timetable != null -> "Timetable"
                        count == 0 -> "Sample report"
                        else -> "Sample report refreshed"
                    }
                    val source = if (mode == TrackingMode.NTES) live?.source ?: mode.label else mode.label
                    Text("$source · $update", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    val updated = if (live != null) railwayTextTime(live.updated) else if (timetable != null) ""
                        else railwayTime(Instant.ofEpochMilli(reportAt).atZone(railZone))
                    if (mode == TrackingMode.NTES && updated.isNotBlank()) Text("Updated $updated",
                        style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    if (mode == TrackingMode.NTES) refreshError?.let {
                        Text(it, style = MaterialTheme.typography.labelSmall, color = colors.error)
                    }
                }
                if (mode == TrackingMode.GPS && device?.speedKmh != null) {
                    Surface(shape = CircleShape, color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
                        Text("${device.speedKmh} km/h", Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelMedium)
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    FilledIconButton(
                        onClick = refresh, enabled = mode != TrackingMode.NTES || remaining == 0L && !loading,
                        modifier = Modifier.semantics {
                            contentDescription = if (mode != TrackingMode.NTES || remaining == 0L) "Refresh live location"
                                else "Refresh available in $remaining seconds"
                        }
                    ) { TrackIcon(TrackGlyph.REFRESH) }
                    if (mode == TrackingMode.NTES && remaining > 0L) Text("${remaining}s", style = MaterialTheme.typography.labelSmall)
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
                    if (mode == TrackingMode.GPS && train.route.any { !it.intermediate && it.latitude != null && it.longitude != null }) {
                        OutlinedButton(toggleLearning) { Text(if (learning) "Stop learning" else "Learn this route") }
                        if (learning) Text("Learning serving cells near scheduled stops on this device.",
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressTiles(train: SampleTrain, current: TrackStop?, next: TrackStop?) {
    val colors = MaterialTheme.colorScheme
    val origin = train.route.first()
    val destination = train.route.last()
    val distance = current?.distance ?: 0
    val progress = (distance.toFloat() / destination.distance.coerceAtLeast(1)).coerceIn(0f, 1f)
    JourneyTile(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(origin.station.name, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            Text(destination.station.name, Modifier.weight(1f), textAlign = TextAlign.End,
                style = MaterialTheme.typography.titleSmall)
        }
        val distanceLabel = if (train.timetable != null) "${destination.distance} km" else "$distance / ${destination.distance} km"
        Text(distanceLabel, style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant)
        if (train.timetable == null) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
    }
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (next != null) JourneyTile(Modifier.weight(1f).fillMaxHeight()) { ArrivalTile("Next stop", next, train.live != null) }
        JourneyTile(Modifier.weight(1f).fillMaxHeight()) {
            ArrivalTile("To reach", destination, train.live != null || train.timetable != null)
        }
    }
    val delay = train.live?.delay ?: if (train.timetable == null) "12 min" else ""
    if (delay.isBlank()) return
    Surface(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp),
        color = trackingLate.copy(alpha = .14f), contentColor = trackingLate) {
        Text("Total delay · $delay", Modifier.padding(7.dp), textAlign = TextAlign.Center,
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
private fun ArrivalTile(title: String, stop: TrackStop, live: Boolean) {
    val colors = MaterialTheme.colorScheme
    Text(title, color = colors.primary, style = MaterialTheme.typography.labelMedium)
    Text(stop.station.name, style = MaterialTheme.typography.titleSmall)
    val expected = if (live) com.re.railexpert.screen.common.timetableTime(stop.observedArrival ?: stop.arrival)
        else delayedSampleTime(stop.arrival)
    Text("Expected $expected", style = MaterialTheme.typography.bodySmall, color = trackingLate)
}
