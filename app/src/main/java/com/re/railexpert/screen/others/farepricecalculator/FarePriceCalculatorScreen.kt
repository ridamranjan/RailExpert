package com.re.railexpert.screen.others.farepricecalculator

import android.app.DatePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.ui.platform.LocalContext
import com.re.railexpert.screen.common.JourneyOption
import com.re.railexpert.screen.common.OptionDropdown
import com.re.railexpert.screen.common.SearchGlyph
import com.re.railexpert.screen.common.SearchIcon
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.re.railexpert.screen.others.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.re.railexpert.screen.common.StationSearchFields
import com.re.railexpert.screen.common.RailSuggestion
import com.re.railexpert.screen.common.RailSuggestionField
import com.re.railexpert.backend.BackendConfig
import com.re.railexpert.data.station.StationEntry
import com.re.railexpert.data.train.TrainCatalog
import com.re.railexpert.data.train.TrainEntry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

private val fareDateFormat = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH)

private data class FareSelection(val train: TrainEntry, val from: String, val to: String, val date: LocalDate, val cabin: String)
private data class FareEstimate(val journey: String, val train: TrainEntry, val date: LocalDate,
                                val cabin: String, val quota: FareQuota, val fare: FareBreakdown)

private val fareEstimateSaver = listSaver<FareEstimate?, String>(
    save = { result ->
        if (result == null) emptyList() else listOf(result.journey, result.train.number, result.train.name,
            result.date.toString(), result.cabin, result.quota.name, result.fare.total,
            result.fare.distance?.toString().orEmpty()) + result.fare.lines.flatMap { listOf(it.first, it.second) }
    },
    restore = { fields ->
        if (fields.size < 8) null else FareEstimate(fields[0], TrainEntry(fields[1], fields[2]), LocalDate.parse(fields[3]),
            fields[4], FareQuota.valueOf(fields[5]), FareBreakdown(
                fields.drop(8).chunked(2).map { it[0] to it[1] }, fields[6], fields[7].toIntOrNull()))
    }
)

@Composable
internal fun FarePriceCalculatorScreen(back: () -> Unit) {
    val catalog = rememberOtherStations()
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val context = LocalContext.current
    val assets = context.assets
    val trains by produceState<TrainCatalog?>(null, assets) {
        value = withContext(Dispatchers.IO) { runCatching { TrainCatalog(assets) }.getOrNull() }
    }
    val api = BackendConfig.track
    val fares = BackendConfig.fares
    val scope = rememberCoroutineScope()
    var from by rememberSaveable { mutableStateOf("") }
    var to by rememberSaveable { mutableStateOf("") }
    var travelClass by rememberSaveable { mutableStateOf("3A") }
    var trainText by rememberSaveable { mutableStateOf("") }
    var chosenNumber by rememberSaveable { mutableStateOf<String?>(null) }
    var stationFirst by rememberSaveable { mutableStateOf(false) }
    var journeyDay by rememberSaveable { mutableLongStateOf(LocalDate.now(otherRailZone).toEpochDay()) }
    var dateWasPicked by rememberSaveable { mutableStateOf(false) }
    var quota by rememberSaveable { mutableStateOf(FareQuota.GN) }
    var error by remember { mutableStateOf<String?>(null) }
    var estimate by rememberSaveable(stateSaver = fareEstimateSaver) { mutableStateOf<FareEstimate?>(null) }
    var loadingFare by remember { mutableStateOf(false) }
    var routeAttempt by remember { mutableIntStateOf(0) }
    var pairAttempt by remember { mutableIntStateOf(0) }
    val lookup = catalog?.getOrNull()
    val journeyDate = LocalDate.ofEpochDay(journeyDay)
    val today = LocalDate.now(otherRailZone)
    val number = chosenNumber ?: trains?.resolve(trainText)?.number
        ?: trainText.trim().takeIf { it.matches(Regex("[0-9]{5}")) }
    val routeResult by key(number, routeAttempt) {
        produceState<Result<FareRoute>?>(null, api, number) {
            if (number != null) value = fareResult {
                if (api != null) api.fareRoute(number)
                else sampleFareRoutes.firstOrNull { it.train.number == number }
                    ?: throw IOException("No sample fare for this train.")
            }
        }
    }
    val route = routeResult?.getOrNull()

    fun resolveStation(value: String): StationEntry? =
        route?.stops?.firstOrNull { it.station.label == value || it.station.code.equals(value, ignoreCase = true) }
            ?.station ?: lookup?.resolve(value)

    val start = resolveStation(from)
    val end = resolveStation(to)
    val pair = if (start != null && end != null && start.canonicalCode != end.canonicalCode)
        start.canonicalCode to end.canonicalCode else null

    val pairResult by key(stationFirst, pair, pairAttempt) {
        produceState<Result<List<TrainEntry>>?>(null, api, stationFirst, pair) {
            if (stationFirst && pair != null) value = fareResult {
                if (api != null) api.fareTrains(pair.first, pair.second)
                else sampleFareRoutes.filter { it.segment(pair.first, pair.second) != null }.map(FareRoute::train)
            }
        }
    }
    val pairTrains = pairResult?.getOrNull()
    val segment = route?.segment(start?.canonicalCode, end?.canonicalCode)

    fun chooseTrain(train: TrainEntry) {
        chosenNumber = train.number
        trainText = train.label
        error = null
        focus.clearFocus()
    }

    fun editStations() {
        if (number == null || stationFirst) {
            stationFirst = true
            chosenNumber = null
            trainText = ""
        }
        error = null
    }

    LaunchedEffect(pairTrains, stationFirst, number) {
        if (stationFirst && number == null) pairTrains?.singleOrNull()?.let(::chooseTrain)
    }
    LaunchedEffect(route, stationFirst) {
        if (route != null && !stationFirst && segment == null) {
            from = route.stops.first().station.label
            to = route.stops.last().station.label
        }
    }
    val boarding = segment?.first
    val runsOnDate = route == null || boarding == null || route.runsOn(journeyDate, boarding)
    val nextDate = if (route != null && boarding != null) route.nextBoardingDate(maxOf(journeyDate, today), boarding) else null
    LaunchedEffect(route, boarding) {
        if (!dateWasPicked && route != null && boarding != null) {
            route.nextBoardingDate(today, boarding)?.let { journeyDay = it.toEpochDay() }
        }
    }

    val classes = route?.classes.orEmpty()
    val selectedClass = travelClass.takeIf { it in classes } ?: classes.firstOrNull()
    val selection = if (route != null && segment != null && selectedClass != null && journeyDate >= today && runsOnDate)
        FareSelection(route.train, segment.first.station.canonicalCode, segment.second.station.canonicalCode,
            journeyDate, selectedClass) else null
    val latestSelection by rememberUpdatedState(selection)
    val latestQuota by rememberUpdatedState(quota)

    val calculate: () -> Unit = calculate@{
        focus.clearFocus()
        val request = selection
        val selected = quota
        if (loadingFare) return@calculate
        if (request == null || segment == null) {
            error = when {
                journeyDate < today -> "Choose today or a future journey date."
                route == null -> "Choose a valid train name or number."
                segment == null -> "Choose a boarding station before the destination."
                selectedClass == null -> "No reservable classes were reported for this train."
                !runsOnDate -> "This train is not scheduled on the selected date."
                else -> "Check the selected journey details."
            }
            return@calculate
        }
        val journey = "${segment.first.station.name} → ${segment.second.station.name}"
        loadingFare = true
        error = null
        scope.launch {
            try {
                val result = fares?.quote(request.train.number, request.from, request.to, request.date,
                    request.cabin, selected.name)?.fareBreakdown() ?: sampleFare(segment, request.cabin, selected)
                if (latestSelection == request && latestQuota == selected) {
                    estimate = FareEstimate(journey, request.train, request.date, request.cabin, selected, result)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                if (latestSelection == request && latestQuota == selected) {
                    error = (failure as? IOException)?.message ?: "Could not read the fare."
                }
            } finally {
                loadingFare = false
            }
        }
    }

    estimate?.let { result ->
        val editFare = { estimate = null }
        BackHandler(onBack = editFare)
        FareResultScreen(
            journey = result.journey, trainLabel = result.train.label, date = result.date.format(fareDateFormat),
            journeyDetails = listOfNotNull(result.fare.distance?.let { "$it km" }, result.cabin, result.quota.label)
                .joinToString(" · "),
            fare = result.fare, editFare = editFare
        )
        return
    }

    OtherScreen("Fare Price Calculator", back, titleIcon = OtherFeatureIcon.FARE) { insets ->
        Column(Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OtherResultHeader("Estimate your fare", if (fares == null) "Sample calculator" else "RailKit fares",
                "Choose your train, date, route, class and quota.", OtherFeatureIcon.FARE)
            OtherPanel {
                Text("Journey details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (stationFirst && pair != null && !pairTrains.isNullOrEmpty()) {
                    val changeStations = TrainEntry("", "Change stations")
                    OptionDropdown("Train name or number", pairTrains + changeStations,
                        pairTrains.firstOrNull { it.number == number } ?: changeStations,
                        labelFor = { if (it.number.isBlank()) it.name else it.label },
                        select = {
                            if (it.number.isBlank()) {
                                chosenNumber = null
                                trainText = ""
                                stationFirst = false
                                to = ""
                                error = null
                            } else chooseTrain(it)
                        },
                        selectedLabel = pairTrains.firstOrNull { it.number == number }?.label.orEmpty())
                } else {
                    RailSuggestionField(
                        "Train name or number", trainText, { value ->
                            trainText = value
                            chosenNumber = null
                            if (value.isNotBlank()) stationFirst = false
                            error = null
                        }, "Trains",
                        suggestions = { text -> trains?.suggest(text).orEmpty().map { RailSuggestion(it.number, it.name, it.label) } },
                        onSelect = { chooseTrain(TrainEntry(it.code, it.name)) }
                    )
                }
                JourneyOption("Journey date", journeyDate.format(fareDateFormat), SearchGlyph.CALENDAR, Modifier.fillMaxWidth()) {
                    focus.clearFocus()
                    val minimum = LocalDate.now(otherRailZone)
                    val initial = maxOf(journeyDate, minimum)
                    DatePickerDialog(context, { _, year, month, day ->
                        journeyDay = maxOf(LocalDate.of(year, month + 1, day), LocalDate.now(otherRailZone)).toEpochDay()
                        dateWasPicked = true
                        error = null
                    }, initial.year, initial.monthValue - 1, initial.dayOfMonth).apply {
                        datePicker.minDate = minimum.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    }.show()
                }
                when {
                    route != null && !stationFirst -> {
                        val boarding = route.stops.dropLast(1).map(FareStop::station).distinctBy(StationEntry::canonicalCode)
                        val originIndex = route.stops.indexOfFirst { it.station.canonicalCode == start?.canonicalCode }
                        val destinations = route.stops.drop(originIndex + 1).map(FareStop::station)
                            .filter { it.canonicalCode != start?.canonicalCode }.distinctBy(StationEntry::canonicalCode)
                        OptionDropdown("From station", boarding, start, { it?.label.orEmpty() }, { station ->
                            if (station != null) {
                                from = station.label
                                if (route.segment(station.canonicalCode, end?.canonicalCode) == null) {
                                    to = route.stops.last().station.label
                                }
                                error = null
                            }
                        })
                        OptionDropdown("To station", destinations, end, { it?.label.orEmpty() }, { station ->
                            if (station != null) to = station.label
                            error = null
                        })
                    }
                    lookup != null -> StationSearchFields(
                        lookup, from, to,
                        { from = it; editStations() },
                        { to = it; editStations() },
                        { val previous = from; from = to; to = previous; editStations() },
                        calculate
                    )
                    catalog == null -> CircularProgressIndicator()
                    else -> Text("Station directory is unavailable.")
                }
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                Text("Ticket options", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    key(number, classes) {
                        OptionDropdown("Class", classes, selectedClass.orEmpty(), { it },
                            { travelClass = it; error = null }, Modifier.weight(1f),
                            leadingIcon = { SearchIcon(SearchGlyph.SEAT) },
                            menuModifier = Modifier.heightIn(max = 240.dp),
                            onOpen = {
                                focus.clearFocus()
                                keyboard?.hide()
                            })
                    }
                    OptionDropdown("Quota", FareQuota.entries, quota, { "${it.label} (${it.name})" },
                        { quota = it; error = null }, Modifier.weight(1.25f),
                        selectedLabel = if (quota == FareQuota.SS) quota.name else quota.label,
                        leadingIcon = { SearchIcon(SearchGlyph.QUOTA) }, matchAnchorWidth = false)
                }
                if (number != null && routeResult == null) Text("Loading train route…")
                if (stationFirst && pair != null) {
                    when {
                        pairResult == null -> Text("Checking trains for this route…")
                        pairResult?.isFailure == true -> {
                            Text("Could not find trains for this route.")
                            TextButton({ pairAttempt++ }) { Text("Retry train search") }
                        }
                        pairTrains?.isEmpty() == true -> Text("No direct trains found for these stations.")
                    }
                }
                routeResult?.exceptionOrNull()?.let {
                    Text(it.message ?: "Could not load the train route.")
                    if (api != null) TextButton({ routeAttempt++ }) { Text("Retry train route") }
                }
                if (!runsOnDate) {
                    Text("This train is not scheduled on the selected date.")
                    nextDate?.let { date ->
                        TextButton({ journeyDay = date.toEpochDay(); dateWasPicked = true; error = null }) {
                            Text("Use ${date.format(fareDateFormat)}")
                        }
                    }
                }
                Button(calculate, Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    enabled = !loadingFare && selection != null, shape = RoundedCornerShape(16.dp)) {
                    FeatureGlyph(OtherFeatureIcon.FARE, LocalContentColor.current, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (loadingFare) "Checking fare…" else "Calculate fare")
                }
            }
            error?.let { message -> OtherPanel { Text(message, color = MaterialTheme.colorScheme.error) } }
        }
    }
}

private suspend fun <T> fareResult(load: suspend () -> T): Result<T> = try {
    Result.success(load())
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (failure: Exception) {
    Result.failure(failure)
}

private fun sampleFare(segment: Pair<FareStop, FareStop>, cabin: String, quota: FareQuota): FareBreakdown {
    val distance = (segment.second.distance ?: 0) - (segment.first.distance ?: 0)
    val rate = when (cabin) {
        "2S", "SL" -> 1
        "CC", "3E" -> 2
        "3A" -> 3
        "2A", "EC" -> 4
        else -> 5
    }
    val base = 60 + distance * rate
    val reservation = if (cabin in listOf("SL", "2S")) 20 else 40
    val extra = if (quota == FareQuota.TQ) 100 else 0
    val lines = listOf("Base fare" to "$base", "Reservation charge" to "$reservation") +
        if (extra > 0) listOf("Sample Tatkal charge" to "$extra") else emptyList()
    return FareBreakdown(lines, (base + reservation + extra).toString(), distance)
}

@Composable
private fun FareResultScreen(
    journey: String,
    trainLabel: String,
    date: String,
    journeyDetails: String,
    fare: FareBreakdown,
    editFare: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    OtherScreen("Fare estimate", editFare, titleIcon = OtherFeatureIcon.FARE) { insets ->
        Column(
            Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                color = colors.primaryContainer,
                contentColor = colors.onPrimaryContainer,
                border = BorderStroke(1.dp, colors.primary.copy(alpha = .3f))
            ) {
                Column(Modifier.background(Brush.linearGradient(listOf(
                    colors.onPrimaryContainer.copy(alpha = .10f), colors.primaryContainer
                ))).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Surface(Modifier.size(46.dp), shape = RoundedCornerShape(14.dp),
                            color = colors.primary, contentColor = colors.onPrimary) {
                            Box(contentAlignment = Alignment.Center) { SearchIcon(SearchGlyph.TRAIN) }
                        }
                        Column(Modifier.weight(1f)) {
                            Text("Illustrative fare", style = MaterialTheme.typography.labelMedium)
                            Text(trainLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text(journey, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        SearchIcon(SearchGlyph.CALENDAR)
                        Text(date, style = MaterialTheme.typography.bodyMedium)
                    }
                    Text(journeyDetails, style = MaterialTheme.typography.bodyMedium)
                    HorizontalDivider(color = colors.onPrimaryContainer.copy(alpha = .24f))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically) {
                        Text("Estimated total", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        Text("₹${fare.total}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
            OtherPanel {
                Text("Fare breakdown", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                fare.lines.forEach { (label, amount) -> FareLine(label, amount) }

            }
            FilledTonalButton(editFare, Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                SearchIcon(SearchGlyph.RESET)
                Spacer(Modifier.width(8.dp))
                Text("Calculate another fare")
            }
        }
    }
}

@Composable
private fun FareLine(label: String, amount: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label)
        Text("₹$amount", style = MaterialTheme.typography.titleSmall)
    }
}
