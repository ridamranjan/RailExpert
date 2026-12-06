package com.re.railexpert

import android.app.Activity
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import com.re.railexpert.screen.pnr.BinRetention
import com.re.railexpert.screen.common.ClockFormat
import com.re.railexpert.screen.common.LocalClockFormat
import com.re.railexpert.screen.common.SearchGlyph
import com.re.railexpert.screen.common.SearchIcon
import com.re.railexpert.screen.settings.SettingsPage
import com.re.railexpert.screen.settings.SettingsScreen
import com.re.railexpert.screen.pnr.BinRetentionDialog
import com.re.railexpert.screen.pnr.MockPnrStore
import com.re.railexpert.screen.pnr.PnrScreen
import com.re.railexpert.screen.track.TrackTrain
import com.re.railexpert.screen.searchtrain.SearchTrain
import com.re.railexpert.screen.others.home.OthersHomeScreen
import com.re.railexpert.ui.BackgroundDesign
import com.re.railexpert.ui.BackgroundMotion
import com.re.railexpert.ui.LocalBackgroundDrift
import com.re.railexpert.ui.RailExpertTheme
import com.re.railexpert.ui.ThemeAppearance
import com.re.railexpert.ui.ThemePreferences
import com.re.railexpert.ui.appBackground
import com.re.railexpert.ui.rememberBackgroundDrift

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_RailExpert)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { RailExpert(lifecycle) }
    }
}

private enum class Destination(val label: String) { HOME("Home"), OTHER("Other"), SETTINGS("Settings") }
private enum class Feature(val label: String) { PNR("PNR"), TRACK("Track Train"), SEATS("Search Train") }

@Composable
private fun RailExpert(lifecycle: Lifecycle) {
    val context = LocalContext.current
    val preferences = remember(context) { context.getSharedPreferences("railexpert", Context.MODE_PRIVATE) }
    var theme by remember(preferences) { mutableStateOf(ThemePreferences.load(preferences)) }
    var clockFormat by remember(preferences) {
        mutableStateOf(ClockFormat.entries.find { it.name == preferences.getString("clock_format", null) } ?: ClockFormat.HOUR_24)
    }
    var settingsPage by rememberSaveable { mutableStateOf(SettingsPage.HOME) }
    var destination by rememberSaveable { mutableStateOf(Destination.HOME) }
    var feature by rememberSaveable { mutableStateOf(Feature.PNR) }
    var trackSubscreen by rememberSaveable { mutableStateOf(false) }
    var seatResults by rememberSaveable { mutableStateOf(false) }
    var trackRun by rememberSaveable { mutableStateOf(false) }
    var showBin by rememberSaveable { mutableStateOf(false) }
    var addingPnr by rememberSaveable { mutableStateOf(false) }
    var openedPnr by rememberSaveable { mutableStateOf<String?>(null) }
    var showRetention by rememberSaveable { mutableStateOf(false) }
    var fromBin by rememberSaveable { mutableStateOf(false) }
    var retention by remember { mutableStateOf(BinRetention.load(preferences)) }
    val pnrStore = remember(context) { MockPnrStore(context) }
    var binRevision by remember { mutableIntStateOf(0) }
    LaunchedEffect(lifecycle, pnrStore, retention, binRevision) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                if (pnrStore.expireBin(retention)) binRevision++
                delay(pnrStore.nextBinCheck(retention))
            }
        }
    }
    val pageState = rememberSaveableStateHolder()
    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    val darkTheme = if (theme.appearance == ThemeAppearance.SYSTEM) systemDark else theme.appearance.dark
    val fullTrackScreen = destination == Destination.HOME && feature == Feature.TRACK && trackSubscreen
    val fullSearchScreen = destination == Destination.HOME && feature == Feature.SEATS && seatResults
    SideEffect {
        val window = (context as? Activity)?.window
        if (window != null) {
            val bars = WindowCompat.getInsetsController(window, window.decorView)
            val lightBars = !darkTheme && !(fullTrackScreen && trackRun)
            bars.isAppearanceLightStatusBars = lightBars
            bars.isAppearanceLightNavigationBars = lightBars
        }
    }

    BackHandler(destination != Destination.HOME) {
        destination = Destination.HOME
        fromBin = false
    }

    val lifecycleState by lifecycle.currentStateFlow.collectAsState()
    val animated = theme.motion == BackgroundMotion.ANIMATED
    val drift = if (animated && theme.design != BackgroundDesign.NONE &&
        lifecycleState.isAtLeast(Lifecycle.State.STARTED) && !(fullTrackScreen && trackRun)
    ) rememberBackgroundDrift() else null

    RailExpertTheme(darkTheme = darkTheme, preferences = theme) {
        CompositionLocalProvider(
            LocalClockFormat provides clockFormat,
            LocalBackgroundDrift provides drift
        ) {
            Scaffold(
                modifier = Modifier.appBackground(theme.background, MaterialTheme.colorScheme, theme.design, drift = drift),
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onBackground,
                topBar = {
                    if (destination == Destination.HOME && !fullTrackScreen && !fullSearchScreen && !(feature == Feature.PNR && (showBin || addingPnr || openedPnr != null))) {
                        Surface(color = Color.Transparent) {
                            Row(
                                Modifier.statusBarsPadding().fillMaxWidth().padding(horizontal = 16.dp, vertical = 9.dp)
                                    .clip(RoundedCornerShape(26.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
                                    .selectableGroup().padding(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Feature.entries.forEach { item ->
                                    val selected = feature == item
                                    Box(
                                        Modifier.weight(if (item == Feature.PNR) .7f else 1.2f)
                                            .clip(RoundedCornerShape(24.dp))
                                            .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                                            .selectable(selected, role = Role.Tab) { feature = item }
                                            .heightIn(min = 46.dp).padding(horizontal = 4.dp, vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(item.label, style = MaterialTheme.typography.labelLarge,
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                },
                bottomBar = {
                    if (!fullTrackScreen && !fullSearchScreen) NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                        Destination.entries.forEach { item ->
                            NavigationBarItem(
                                selected = item == destination,
                                onClick = {
                                    if (item == Destination.SETTINGS) settingsPage = SettingsPage.HOME
                                    destination = item
                                    fromBin = false
                                },
                                icon = { NavIcon(item) },
                                label = { Text(item.label) }
                            )
                        }
                    }
                }
            ) { insets ->
                val page = when (destination) {
                    Destination.HOME -> feature.name
                    Destination.OTHER -> "other"
                    Destination.SETTINGS -> "settings"
                }
                Crossfade(
                    targetState = page, modifier = Modifier.padding(insets).imePadding().fillMaxSize(),
                    animationSpec = tween(180), label = "Screen"
                ) { screen ->
                    pageState.SaveableStateProvider(screen) {
                        if (screen == Feature.TRACK.name) {
                            TrackTrain(
                                onSubscreen = { open, run ->
                                    trackSubscreen = open
                                    trackRun = run
                                }
                            )
                            return@SaveableStateProvider
                        }
                        if (screen == Feature.SEATS.name) {
                            SearchTrain { seatResults = it }
                            return@SaveableStateProvider
                        }
                        if (screen == "other") {
                            OthersHomeScreen()
                            return@SaveableStateProvider
                        }
                        if (screen == "settings") {
                            SettingsScreen(
                                page = settingsPage, navigate = { settingsPage = it },
                                theme = theme, changeTheme = {
                                    it.save(preferences)
                                    theme = it
                                },
                                clockFormat = clockFormat, changeClock = {
                                    clockFormat = it
                                    preferences.edit().putString("clock_format", it.name).apply()
                                },
                                retention = retention, highlightRetention = fromBin,
                                openRetention = { showRetention = true },
                                openBin = {
                                    feature = Feature.PNR
                                    addingPnr = false
                                    openedPnr = null
                                    showBin = true
                                    fromBin = false
                                    destination = Destination.HOME
                                }
                            )
                            return@SaveableStateProvider
                        }
                        val scroll = rememberScrollState()
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                            Column(
                                Modifier.widthIn(max = 620.dp).fillMaxWidth().verticalScroll(scroll)
                                    .padding(horizontal = 22.dp, vertical = 15.dp),
                                verticalArrangement = Arrangement.spacedBy(17.dp)
                            ) {
                                PnrScreen(
                                    scroll = scroll,
                                    showBin = showBin,
                                    setShowBin = { showBin = it },
                                    adding = addingPnr,
                                    setAdding = { addingPnr = it },
                                    openPnr = openedPnr,
                                    setOpenPnr = { openedPnr = it },
                                    retention = retention,
                                    binRevision = binRevision,
                                    binChanged = { binRevision++ },
                                    openRetention = {
                                        settingsPage = SettingsPage.HOME
                                        fromBin = true
                                        destination = Destination.SETTINGS
                                    }
                                )
                            }
                        }
                    }
                }
                if (animated && !(fullTrackScreen && trackRun)) {
                    Box(
                        Modifier.fillMaxSize().padding(insets).padding(end = 8.dp, bottom = 8.dp),
                        contentAlignment = Alignment.BottomEnd
                    ) {
                        val colors = MaterialTheme.colorScheme
                        Surface(
                            shape = CircleShape,
                            color = colors.surfaceContainerHigh,
                            contentColor = colors.onSurfaceVariant,
                            border = BorderStroke(1.dp, colors.outlineVariant)
                        ) {
                            Box(
                                Modifier.size(27.dp).semantics {
                                    contentDescription = "Animated backgrounds may use more battery"
                                },
                                contentAlignment = Alignment.Center
                            ) { SearchIcon(SearchGlyph.WARNING, Modifier.size(16.dp)) }
                        }
                    }
                }
            }
        }
        if (destination == Destination.SETTINGS && showRetention) {
            fun closeRetention() {
                showRetention = false
            }
            BinRetentionDialog(retention, ::closeRetention) { selected ->
                selected.save(preferences)
                retention = selected
                if (pnrStore.expireBin(selected)) binRevision++
                closeRetention()
            }
        }
    }
}

@Composable
private fun NavIcon(destination: Destination) {
    val tint = LocalContentColor.current
    Canvas(Modifier.size(22.dp)) {
        val unit = size.width / 24
        fun point(x: Float, y: Float) = Offset(x * unit, y * unit)
        fun line(x: Float, y: Float, x2: Float, y2: Float) =
            drawLine(tint, point(x, y), point(x2, y2), 1.8f * unit, StrokeCap.Round)
        when (destination) {
            Destination.HOME -> {
                line(3f, 11f, 12f, 3f)
                line(12f, 3f, 21f, 11f)
                line(6f, 10f, 6f, 21f)
                line(18f, 10f, 18f, 21f)
                line(6f, 21f, 18f, 21f)
                line(12f, 16f, 12f, 21f)
            }
            Destination.OTHER -> {
                listOf(7f, 17f).forEach { x ->
                    listOf(7f, 17f).forEach { y -> drawCircle(tint, 2.6f * unit, point(x, y)) }
                }
            }
            Destination.SETTINGS -> {
                listOf(6f to 9f, 12f to 15f, 18f to 10f).forEach { (y, x) ->
                    line(3f, y, 21f, y)
                    drawCircle(tint, 2.3f * unit, point(x, y))
                }
            }
        }
    }
}

@Composable
internal fun Hero(category: String, title: String, description: String) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(colors.primaryContainer)
    ) {
        Canvas(Modifier.matchParentSize()) {
            val origin = Offset(size.width, size.height * .16f)
            repeat(6) { index ->
                drawArc(colors.onPrimaryContainer.copy(alpha = .12f), 90f, 165f, false,
                    topLeft = origin - Offset(32.dp.toPx() + index * 13.dp.toPx(), 32.dp.toPx() + index * 13.dp.toPx()),
                    size = Size(64.dp.toPx() + index * 26.dp.toPx(), 64.dp.toPx() + index * 26.dp.toPx()),
                    style = Stroke(1.dp.toPx()))
            }
        }
        Column(Modifier.padding(horizontal = 21.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(category.uppercase(), color = colors.onPrimaryContainer, fontSize = 11.sp, letterSpacing = 1.7.sp, fontWeight = FontWeight.Bold)
            Text(title, color = colors.onPrimaryContainer, fontSize = 32.sp, lineHeight = 35.sp, letterSpacing = (-1.2).sp,
                fontWeight = FontWeight.SemiBold)
            Text(description, color = colors.onPrimaryContainer, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
internal fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(23.dp), color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
internal fun Section(title: String, detail: String? = null) {
    Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
    if (detail != null) Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun BackBubble(label: String, onBack: () -> Unit) {
    FilledTonalButton(onBack, shape = CircleShape) { Text("←  $label") }
}

@Composable
internal fun Action(label: String, onClick: () -> Unit) {
    Button(onClick, Modifier.fillMaxWidth().heightIn(min = 49.dp), shape = RoundedCornerShape(15.dp)) {
        Text(label, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun Tag(label: String) {
    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = CircleShape) {
        Text(label, Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

@Composable
internal fun InfoRow(title: String, detail: String, end: String? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (end != null) Tag(end)
    }
}
