package com.re.railexpert.screen.track

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.re.railexpert.BackBubble

private enum class TrackInput { FROM, TO, TRAIN }

@Composable
internal fun TrackTrain(
    onSubscreen: (Boolean, Boolean) -> Unit,
    openSettings: () -> Unit
) {
    val context = LocalContext.current
    val preferences = remember(context) { context.getSharedPreferences("track_train", Context.MODE_PRIVATE) }
    var history by remember { mutableStateOf(preferences.getString("recent", "").orEmpty().split('|').filter(String::isNotEmpty)) }
    var trainNumber by rememberSaveable { mutableStateOf<String?>(null) }
    var pair by rememberSaveable { mutableStateOf<String?>(null) }
    val train = trackTrains.firstOrNull { it.number == trainNumber }
    val from = pair?.substringBefore('/')?.let(::resolveTrackStation)
    val to = pair?.substringAfter('/')?.let(::resolveTrackStation)
    val routeOpen = train != null || from != null && to != null
    val pages = rememberSaveableStateHolder()
    val focus = LocalFocusManager.current
    SideEffect { onSubscreen(routeOpen, train != null) }

    fun goBack() {
        if (trainNumber != null) trainNumber = null else pair = null
    }
    fun open(key: String) {
        history = (listOf(key) + history.filter { it != key }).take(5)
        preferences.edit().putString("recent", history.joinToString("|")).apply()
        focus.clearFocus()
        if ('/' in key) pair = key else trainNumber = key
    }

    BackHandler(routeOpen, onBack = ::goBack)

    when {
        train != null -> key(train.number) { TrackRunScreen(train, onBack = ::goBack) }
        from != null && to != null -> TrackPairScreen(from, to, onBack = ::goBack) { trainNumber = it.number }
        else -> pages.SaveableStateProvider("search") {
            TrackSearchScreen(
                history = history,
                open = ::open,
                removeRecent = { item ->
                    history = history.filter { it != item }
                    preferences.edit().putString("recent", history.joinToString("|")).apply()
                },
                openSettings = openSettings
            )
        }
    }
}

@Composable
private fun TrackSearchScreen(
    history: List<String>,
    open: (String) -> Unit,
    removeRecent: (String) -> Unit,
    openSettings: () -> Unit
) {
    var from by rememberSaveable { mutableStateOf("") }
    var to by rememberSaveable { mutableStateOf("") }
    var query by rememberSaveable { mutableStateOf("") }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var field by remember { mutableStateOf<TrackInput?>(null) }
    var swapAngle by remember { mutableFloatStateOf(0f) }
    val turn by animateFloatAsState(swapAngle, label = "Swap stations")
    val colors = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current

    fun searchPair() {
        val start = resolveTrackStation(from)
        val end = resolveTrackStation(to)
        when {
            start == null || end == null -> error = "Choose both stations from the sample directory."
            start == end -> error = "Choose two different stations."
            else -> { error = null; open("${start.code}/${end.code}") }
        }
    }
    fun searchTrain() {
        val train = resolveSampleTrain(query)
        if (train == null) error = "Choose a matching train or enter its number."
        else { error = null; open(train.number) }
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 620.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                color = colors.primaryContainer, contentColor = colors.onPrimaryContainer,
                shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, colors.primary.copy(alpha = .24f))
            ) {
                Column(Modifier.padding(horizontal = 15.dp, vertical = 12.dp)) {
                    Text("Track Train", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("Sample railway data", style = MaterialTheme.typography.labelMedium)
                }
            }

            if (error != null) Text(requireNotNull(error), color = colors.error, style = MaterialTheme.typography.bodyMedium)
            TrackPanel {
                Box(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(end = 48.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        TrackField("From station", from, { from = it; error = null },
                            onFocus = { if (it) field = TrackInput.FROM })
                        TrackField("To station", to, { to = it; error = null },
                            onFocus = { if (it) field = TrackInput.TO }, submit = ::searchPair)
                    }
                    OutlinedIconButton(
                        onClick = {
                            val previous = from
                            from = to
                            to = previous
                            error = null
                            field = null
                            focus.clearFocus()
                            swapAngle += 180f
                        },
                        modifier = Modifier.align(Alignment.CenterEnd).semantics { contentDescription = "Swap stations" }
                    ) { Text("⇅", Modifier.rotate(turn), style = MaterialTheme.typography.titleLarge) }
                }
                Button(::searchPair, Modifier.fillMaxWidth(), enabled = from.isNotBlank() && to.isNotBlank()) {
                    Text("Show Trains →")
                }
            }
            val stationInput = if (field == TrackInput.FROM) from else to
            if ((field == TrackInput.FROM || field == TrackInput.TO) && stationInput.isNotBlank()) {
                val matches = trackStations.filter { it.matches(stationInput.trim()) }.take(5)
                TrackSuggestions(matches.map { it.label }, "No matching stations") { index ->
                    if (field == TrackInput.FROM) from = matches[index].label else to = matches[index].label
                    field = null
                    focus.clearFocus()
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.outlineVariant)
            ) {
                Row(
                    Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    TrackField("Train name or number", query, { query = it; error = null },
                        onFocus = { if (it) field = TrackInput.TRAIN }, submit = ::searchTrain,
                        modifier = Modifier.weight(1f))
                    Button(::searchTrain, enabled = query.isNotBlank()) { Text("Search") }
                }
            }
            if (field == TrackInput.TRAIN && query.isNotBlank()) {
                val matches = trackTrains.filter { it.matches(query.trim()) }
                TrackSuggestions(matches.map { it.label }, "No matching trains") { index ->
                    query = matches[index].label
                    field = null
                    focus.clearFocus()
                }
            }

            if (history.isNotEmpty()) {
                TrackPanel {
                    Text("Recent searches", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    history.forEach { item ->
                        val fromStation = resolveTrackStation(item.substringBefore('/'))
                        val toStation = resolveTrackStation(item.substringAfter('/'))
                        val title = if ('/' in item && fromStation != null && toStation != null) {
                            "${fromStation.name} → ${toStation.name}"
                        } else trackTrains.firstOrNull { it.number == item }?.label
                        if (title != null) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(title, Modifier.weight(1f).clickable { open(item) }.padding(vertical = 10.dp))
                                IconButton(
                                    onClick = { removeRecent(item) },
                                    modifier = Modifier.semantics { contentDescription = "Remove recent search $title" }
                                ) { Text("×") }
                            }
                        }
                    }
                }
            }
            OutlinedButton(openSettings, modifier = Modifier.semantics { contentDescription = "Track Train settings" }) { Text("Settings") }
        }
    }
}

@Composable
private fun TrackField(
    label: String,
    value: String,
    setValue: (String) -> Unit,
    onFocus: (Boolean) -> Unit,
    submit: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value, setValue, modifier.fillMaxWidth().onFocusChanged { onFocus(it.isFocused) },
        label = { Text(label) }, singleLine = true, shape = RoundedCornerShape(14.dp),
        trailingIcon = if (value.isEmpty()) null else {
            { IconButton({ setValue("") }, Modifier.semantics { contentDescription = "Clear $label" }) { Text("×") } }
        },
        keyboardOptions = KeyboardOptions(imeAction = if (submit == null) ImeAction.Default else ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { submit?.invoke() })
    )
}

@Composable
private fun TrackSuggestions(labels: List<String>, emptyMessage: String, select: (Int) -> Unit) {
    TrackPanel {
        if (labels.isEmpty()) Text(emptyMessage, style = MaterialTheme.typography.bodySmall)
        labels.forEachIndexed { index, label ->
            if (index > 0) HorizontalDivider()
            Text(label, Modifier.fillMaxWidth().clickable { select(index) }.padding(vertical = 9.dp),
                style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun TrackPairScreen(from: TrackStation, to: TrackStation, onBack: () -> Unit, open: (SampleTrain) -> Unit) {
    val matches = trackTrains.filter { it.serves(from.code, to.code) }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 620.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            BackBubble("Search", onBack)
            Text("${from.code} → ${to.code}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("${from.name} to ${to.name} · Sample services", style = MaterialTheme.typography.bodyMedium)
            if (matches.isEmpty()) TrackPanel { Text("No sample trains serve this station pair in that direction.") }
            matches.forEach { train ->
                val start = train.route.first { it.station == from }
                val end = train.route.first { it.station == to }
                Card(onClick = { open(train) }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(train.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        HorizontalDivider()
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Departs ${start.departure ?: "—"}")
                            Text("Arrives ${end.arrival ?: "—"}")
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TrackPanel(content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
        color = colors.surface, border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}
