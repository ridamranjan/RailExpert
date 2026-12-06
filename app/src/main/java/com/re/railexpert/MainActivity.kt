package com.re.railexpert

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import com.re.railexpert.screen.pnr.BinRetention
import com.re.railexpert.screen.pnr.BinRetentionCard
import com.re.railexpert.screen.pnr.BinRetentionDialog
import com.re.railexpert.screen.pnr.MockPnrStore
import com.re.railexpert.screen.pnr.PnrScreen
import com.re.railexpert.ui.theme.RailExpertTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { RailExpert(lifecycle) }
    }
}

private enum class Destination(val label: String) { HOME("Home"), OTHER("Other"), SETTINGS("Settings") }
private enum class Feature(val label: String) { PNR("PNR"), TRACK("Train Track"), SEATS("Seat Availability") }
private enum class Tool { STATION, DISRUPTIONS }
private enum class Appearance(val label: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark") }

@Composable
private fun RailExpert(lifecycle: Lifecycle) {
    val context = LocalContext.current
    val preferences = remember(context) { context.getSharedPreferences("railexpert", Context.MODE_PRIVATE) }
    var appearance by remember {
        mutableStateOf(Appearance.entries.find { it.name == preferences.getString("appearance", null) } ?: Appearance.SYSTEM)
    }
    var destination by rememberSaveable { mutableStateOf(Destination.HOME) }
    var feature by rememberSaveable { mutableStateOf(Feature.PNR) }
    var tool by rememberSaveable { mutableStateOf<Tool?>(null) }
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

    BackHandler(destination != Destination.HOME) {
        if (destination == Destination.OTHER && tool != null) tool = null else destination = Destination.HOME
        fromBin = false
    }

    RailExpertTheme(darkTheme = appearance == Appearance.DARK || appearance == Appearance.SYSTEM && systemDark) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                if (destination == Destination.HOME && !(feature == Feature.PNR && (showBin || addingPnr || openedPnr != null))) {
                    Surface(color = MaterialTheme.colorScheme.background) {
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
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface, tonalElevation = 0.dp) {
                    Destination.entries.forEach { item ->
                        NavigationBarItem(
                            selected = item == destination,
                            onClick = {
                                if (item == Destination.OTHER && destination == Destination.OTHER) tool = null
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
                Destination.OTHER -> tool?.name ?: "other"
                Destination.SETTINGS -> "settings"
            }
            Crossfade(
                targetState = page, modifier = Modifier.padding(insets).imePadding().fillMaxSize(),
                animationSpec = tween(180), label = "Screen"
            ) { screen ->
                pageState.SaveableStateProvider(screen) {
                    val scroll = rememberScrollState()
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                        Column(
                            Modifier.widthIn(max = 620.dp).fillMaxWidth().verticalScroll(scroll)
                                .padding(horizontal = 22.dp, vertical = 15.dp),
                            verticalArrangement = Arrangement.spacedBy(17.dp)
                        ) {
                            when (screen) {
                                Feature.PNR.name -> PnrScreen(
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
                                        fromBin = true
                                        destination = Destination.SETTINGS
                                    }
                                )
                                Feature.TRACK.name -> TrackingScreen()
                                Feature.SEATS.name -> SeatsScreen()
                                Tool.STATION.name -> StationScreen { tool = null }
                                Tool.DISRUPTIONS.name -> DisruptionsScreen { tool = null }
                                "other" -> OtherScreen { tool = it }
                                else -> SettingsScreen(appearance, retention, highlightRetention = fromBin, openRetention = { showRetention = true }) {
                                    appearance = it
                                    preferences.edit().putString("appearance", it.name).apply()
                                }
                            }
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

private val HeroColor = Color(0xFF163D33)
private val HeroText = Color(0xFFF3F7E9)
private val HeroMuted = Color(0xFFBFD9C8)

@Composable
internal fun Hero(category: String, title: String, description: String) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(HeroColor)
    ) {
        Canvas(Modifier.matchParentSize()) {
            val origin = Offset(size.width, size.height * .16f)
            repeat(6) { index ->
                drawArc(Color(0xFF8DD8B0).copy(alpha = .13f), 90f, 165f, false,
                    topLeft = origin - Offset(32.dp.toPx() + index * 13.dp.toPx(), 32.dp.toPx() + index * 13.dp.toPx()),
                    size = Size(64.dp.toPx() + index * 26.dp.toPx(), 64.dp.toPx() + index * 26.dp.toPx()),
                    style = Stroke(1.dp.toPx()))
            }
        }
        Column(Modifier.padding(horizontal = 21.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(category.uppercase(), color = HeroMuted, fontSize = 11.sp, letterSpacing = 1.7.sp, fontWeight = FontWeight.Bold)
            Text(title, color = HeroText, fontSize = 32.sp, lineHeight = 35.sp, letterSpacing = (-1.2).sp,
                fontWeight = FontWeight.SemiBold)
            Text(description, color = HeroMuted, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
internal fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(23.dp), color = MaterialTheme.colorScheme.surface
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
internal fun RailField(
    label: String, value: String, onChange: (String) -> Unit, placeholder: String,
    keyboard: KeyboardType = KeyboardType.Text, error: String? = null
) {
    OutlinedTextField(
        value, onChange, modifier = Modifier.fillMaxWidth(), label = { Text(label) },
        placeholder = { Text(placeholder) }, singleLine = true,
        isError = error != null, supportingText = error?.let { message -> { Text(message) } },
        keyboardOptions = KeyboardOptions(keyboardType = keyboard), shape = RoundedCornerShape(15.dp)
    )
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

private data class DemoTrain(val number: String, val name: String, val stops: List<String>)
private val trains = listOf(
    DemoTrain("11020", "Konark Express", listOf("Bhubaneswar", "Jatni", "Khurda Road", "Balugaon")),
    DemoTrain("12841", "Coromandel Express", listOf("Shalimar", "Santragachi", "Kharagpur", "Balasore")),
    DemoTrain("12002", "Shatabdi Express", listOf("New Delhi", "Tilak Bridge", "Agra Cantt", "Gwalior"))
)

@Composable
private fun TrackingScreen() {
    var query by rememberSaveable { mutableStateOf("") }
    var selected by rememberSaveable { mutableStateOf(trains.first().number) }
    var showIntermediate by rememberSaveable { mutableStateOf(true) }
    val train = trains.first { it.number == selected }
    val matches = trains.filter { it.name.contains(query.trim(), true) || it.number.contains(query.trim()) }
    Hero("Running status", "Follow your train", "See the route, reported position and upcoming stops.")
    Panel {
        RailField("Train name or number", query, { query = it }, "e.g. Konark Express")
        if (matches.isEmpty()) Section("No matching sample trains", "Try 11020, 12841 or 12002.")
        ChoiceRow(matches.map { it.number }, selected) { selected = it }
    }
    Panel {
        InfoRow(train.name, train.number + " · NTES preview", "12 min late")
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Intermediate stations", Modifier.weight(1f))
            Switch(showIntermediate, { showIntermediate = it })
        }
        train.stops.forEachIndexed { index, stop ->
            if (index != 1 || showIntermediate) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(12.dp).clip(CircleShape).background(
                        if (index == 2) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ))
                    InfoRow(stop, listOf("Departed · 08:20", "Intermediate station · 08:38", "Last reported · 08:47", "Next stop · 09:24")[index])
                }
            }
        }
    }
}

@Composable
private fun ChoiceRow(values: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        values.forEach { value ->
            FilterChip(selected = selected == value, onClick = { onSelect(value) }, label = { Text(value) })
        }
    }
}

private val seatStations = listOf("Bhubaneswar", "Kharagpur", "Mumbai CSMT")
private val seatClasses = listOf("SL", "3A", "2A", "1A")
private val seatQuotas = listOf("General", "Tatkal", "Ladies", "Senior")
private val seatDates = listOf("Today", "Tomorrow", "In 2 days")

@Composable
private fun SeatsScreen() {
    var from by rememberSaveable { mutableStateOf(seatStations[0]) }
    var to by rememberSaveable { mutableStateOf(seatStations[2]) }
    var cabin by rememberSaveable { mutableStateOf("3A") }
    var quota by rememberSaveable { mutableStateOf("General") }
    var date by rememberSaveable { mutableStateOf("Today") }
    var lookedUp by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf(false) }
    Hero("Journey planning", "Find a seat", "Compare sample fares and availability for your journey.")
    Panel {
        Text("From", fontWeight = FontWeight.SemiBold)
        ChoiceRow(seatStations, from) { from = it; lookedUp = false; error = false }
        Text("To", fontWeight = FontWeight.SemiBold)
        ChoiceRow(seatStations, to) { to = it; lookedUp = false; error = false }
        HorizontalDivider()
        Text("Boarding date", fontWeight = FontWeight.SemiBold)
        ChoiceRow(seatDates, date) { date = it; lookedUp = false }
        Text("Class", fontWeight = FontWeight.SemiBold)
        ChoiceRow(seatClasses, cabin) { cabin = it; lookedUp = false }
        Text("Quota", fontWeight = FontWeight.SemiBold)
        ChoiceRow(seatQuotas, quota) { quota = it; lookedUp = false }
        if (error) Text("Choose two different stations.", color = MaterialTheme.colorScheme.error)
        Action("Check availability") { error = from == to; lookedUp = !error }
    }
    val resultPosition = remember { BringIntoViewRequester() }
    AnimatedVisibility(lookedUp, modifier = Modifier.bringIntoViewRequester(resultPosition)) {
        LaunchedEffect(Unit) {
            withFrameNanos { }
            resultPosition.bringIntoView()
        }
        Panel {
            val fare = listOf(615, 1580, 2290, 3630)[seatClasses.indexOf(cabin)]
            val availability = listOf("Available 18", "RAC 5", "Waitlist 12")[(seatDates.indexOf(date) + seatQuotas.indexOf(quota)) % 3]
            InfoRow("Sample service", "$from to $to", availability)
            InfoRow("Sample fare", "$cabin · $quota · $date", "₹$fare")
        }
    }
}

@Composable
private fun OtherScreen(open: (Tool) -> Unit) {
    Hero("Rail tools", "At the station", "Look up station facilities and changes to train services.")
    Panel {
        ToolRow("Station Master", "Arrival and departure boards, platforms and amenities") { open(Tool.STATION) }
        HorizontalDivider()
        ToolRow("Train disruptions", "Cancellations, diversions and reschedules") { open(Tool.DISRUPTIONS) }
    }
}

@Composable
internal fun ToolRow(title: String, subtitle: String, open: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = open)
        .padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
        Text("→", fontSize = 24.sp, modifier = Modifier.padding(start = 10.dp), color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun StationScreen(back: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    var station by rememberSaveable { mutableStateOf("BBS") }
    var tab by rememberSaveable { mutableStateOf("Live board") }
    val stations = mapOf("BBS" to "Bhubaneswar", "NDLS" to "New Delhi", "KGP" to "Kharagpur")
    val matches = stations.filter { (code, name) -> code.contains(query.trim(), true) || name.contains(query.trim(), true) }
    BackBubble("Other", back)
    Hero("Station tools", "Station Master", "Find arrivals, departures and facilities.")
    Panel {
        RailField("Station name or code", query, { query = it }, "e.g. BBS or New Delhi")
        ChoiceRow(matches.keys.toList(), station) { station = it }
        if (matches.isEmpty()) Section("No matching sample stations", "Try BBS, NDLS or KGP.")
    }
    Panel {
        InfoRow(stations.getValue(station), "$station · Sample station", "Demo")
        ChoiceRow(listOf("Live board", "Amenities"), tab) { tab = it }
        HorizontalDivider()
        if (tab == "Live board") {
            InfoRow("Intercity Express", "Arrival 09:24 · Platform 2", "On time")
            InfoRow("Regional Express", "Departure 09:51 · Platform 4", "+12 min")
        } else {
            InfoRow("Step-free access", "Main entrance and platform 1")
            InfoRow("Waiting rooms", "Near the main concourse", "2")
            InfoRow("Drinking water", "Platforms 1 and 2")
        }
    }
}

private data class Disruption(val train: String, val kind: String, val detail: String)
private val disruptions = listOf(
    Disruption("12841 · Coromandel Express", "Cancelled", "Service cancelled for the full journey."),
    Disruption("11020 · Konark Express", "Diverted", "Selected intermediate stops are being bypassed."),
    Disruption("12002 · Shatabdi Express", "Rescheduled", "Expected departure moved to 11:40.")
)

@Composable
private fun DisruptionsScreen(back: () -> Unit) {
    var filter by rememberSaveable { mutableStateOf("All") }
    var query by rememberSaveable { mutableStateOf("") }
    val matches = disruptions.filter { (filter == "All" || it.kind == filter) && it.train.contains(query.trim(), true) }
    BackBubble("Other", back)
    Hero("Service updates", "Train disruptions", "Check cancellations, diversions and reschedules.")
    Panel {
        RailField("Filter by train", query, { query = it }, "Train name or number")
        ChoiceRow(listOf("All", "Cancelled", "Diverted", "Rescheduled"), filter) { filter = it }
        Text("Sample update · 08:40 IST", style = MaterialTheme.typography.bodySmall)
    }
    if (matches.isEmpty()) Panel { Section("No matching updates", "Try another train or filter.") }
    matches.forEach { item -> Panel { Tag(item.kind); Section(item.train, item.detail) } }
}

@Composable
private fun SettingsScreen(
    appearance: Appearance,
    retention: BinRetention,
    highlightRetention: Boolean,
    openRetention: () -> Unit,
    change: (Appearance) -> Unit
) {
    Hero("Preferences", "Settings", "Choose how RailExpert looks on this device.")
    Panel {
        Section("Appearance")
        ChoiceRow(Appearance.entries.map { it.label }, appearance.label) { label ->
            change(Appearance.entries.first { it.label == label })
        }
    }
    BinRetentionCard(retention, highlightRetention, openRetention)
    Panel { InfoRow("Mock data", "Searches and results are simulated on this device.") }
}
