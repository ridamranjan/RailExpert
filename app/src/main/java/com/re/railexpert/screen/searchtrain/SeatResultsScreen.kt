package com.re.railexpert.screen.searchtrain

import com.re.railexpert.screen.common.railwayTime
import com.re.railexpert.screen.common.railwayTextTime
import com.re.railexpert.screen.common.timetableTime
import android.os.SystemClock
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.clip
import com.re.railexpert.R
import com.re.railexpert.screen.common.SearchGlyph
import com.re.railexpert.screen.common.SearchIcon
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.re.railexpert.data.station.StationEntry
import com.re.railexpert.backend.BackendConfig
import com.re.railexpert.screen.track.TrackGlyph
import com.re.railexpert.screen.track.TrackIcon
import kotlinx.coroutines.CancellationException
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class DateRefresh(val day: Long, val revision: Int, val at: Long) {
    fun encode() = "$day/$revision/$at"

    companion object {
        fun decode(value: String): DateRefresh {
            val (day, revision, at) = value.split('/')
            return DateRefresh(day.toLong(), revision.toInt(), at.toLong())
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SeatResultsScreen(search: SeatSearch, from: StationEntry, to: StationEntry, onBack: () -> Unit) {
    val live = remember(from, to, search.quota) {
        val railway = BackendConfig.track
        val seats = BackendConfig.seats
        if (railway != null && seats != null) LiveSeatSearch(railway, seats, from, to, search.quota) else null
    }
    var routeAttempt by remember { mutableIntStateOf(0) }
    val liveTrains by produceState<Result<List<SeatJourney>>?>(null, live, routeAttempt) {
        value = null
        if (live != null) {
            value = try {
                Result.success(live.journeys())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                Result.failure(failure)
            }
        }
    }
    val samples = remember(from, to) { findSeatJourneys(from, to) }
    val candidates = if (live == null) samples else liveTrains?.getOrNull().orEmpty()
    val dates = remember(search.day) {
        val first = maxOf(LocalDate.now(searchRailZone), search.day.minusDays(3))
        List(14) { first.plusDays(it.toLong()) }
    }
    var selected by rememberSaveable { mutableLongStateOf(search.day.toEpochDay()) }
    val date = LocalDate.ofEpochDay(selected)
    var booking by remember { mutableStateOf<SeatBooking?>(null) }
    val journeys = candidates.filter { journey ->
        live?.knownSchedule(journey)?.let { it.classes.isNotEmpty() && it.runsOn(date) } ?: true
    }
    var refreshHistory by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    val reports = remember(refreshHistory) { refreshHistory.map(DateRefresh::decode).associateBy(DateRefresh::day) }
    val daysScroll = rememberLazyListState(initialFirstVisibleItemIndex = dates.indexOf(date).coerceAtLeast(0))
    var refreshAt by rememberSaveable { mutableLongStateOf(0L) }
    val colors = MaterialTheme.colorScheme

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Scaffold(
            modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                Column {
                    TopAppBar(
                        title = { Text("${from.code} → ${to.code}", Modifier.semantics { heading() }) },
                        navigationIcon = {
                            IconButton(onBack, Modifier.semantics { contentDescription = "Back" }) { TrackIcon(TrackGlyph.BACK) }
                        },
                        actions = {
                            Surface(shape = RoundedCornerShape(14.dp), color = colors.tertiaryContainer,
                                contentColor = colors.onTertiaryContainer) {
                                Column(Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Quota", style = MaterialTheme.typography.labelSmall)
                                    Text(search.quota.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                }
                            }
                            IconButton(
                                onClick = {
                                    val elapsed = SystemClock.elapsedRealtime()
                                    if (candidates.isNotEmpty() && elapsed >= refreshAt) {
                                        refreshAt = elapsed + 60_000L
                                        val visible = daysScroll.layoutInfo.visibleItemsInfo.mapNotNull { dates.getOrNull(it.index) }
                                            .map(LocalDate::toEpochDay).plus(selected).distinct()
                                        val changed = reports.toMutableMap()
                                        val checkedAt = System.currentTimeMillis()
                                        visible.forEach { day ->
                                            changed[day] = DateRefresh(day, (reports[day]?.revision ?: 0) + 1, checkedAt)
                                        }
                                        refreshHistory = ArrayList(changed.values.map(DateRefresh::encode))
                                    }
                                },
                                modifier = Modifier.semantics { contentDescription = "Refresh availability" }
                            ) { TrackIcon(TrackGlyph.REFRESH) }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.surface),
                        windowInsets = WindowInsets(0, 0, 0, 0)
                    )
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, colors.outlineVariant)
                    ) {
                        LazyRow(state = daysScroll) {
                            items(dates, key = LocalDate::toEpochDay) { day ->
                                val refresh = reports[day.toEpochDay()]
                                val revision = refresh?.revision ?: 0
                                LaunchedEffect(live, candidates, day, refresh) {
                                    if (live != null) live.checkSummary(candidates, day, refresh?.at ?: 0L)
                                }
                                val summary = if (live != null) live.summary(day) else journeys.asSequence().flatMap { journey ->
                                    journey.classes.asSequence().map { seatPreview(journey, it, search.quota, day, revision).status }
                                }.minByOrNull(MockSeatStatus::ordinal)
                                SeatDate(day, day == date, summary, live != null) { selected = day.toEpochDay() }
                            }
                        }
                    }
                }
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when {
                    live != null && liveTrains == null -> item { CircularProgressIndicator() }
                    live != null && liveTrains?.isFailure == true -> item {
                        Text("Could not load trains for this route.")
                        OutlinedButton({ routeAttempt++ }) { Text("Retry") }
                    }
                    journeys.isEmpty() -> item {
                        Text(if (live == null) "No direct trains in the mock timetable for this route."
                            else "No bookable direct trains found for this date.")
                    }
                }
                items(journeys, key = { it.train.number }) { journey ->
                    SeatJourneyCard(journey, from, to, search.quota, date, reports[selected], live) { cabin ->
                        booking = SeatBooking(journey.train.number, journey.train.name, from.canonicalCode,
                            to.canonicalCode, date, cabin, search.quota)
                    }
                }
            }
        }
    }
    booking?.let { selection -> SeatBookingDialog(selection) { booking = null } }
}

internal data class SeatBooking(
    val number: String, val name: String, val from: String, val to: String,
    val date: LocalDate, val cabin: String, val quota: SeatQuota
) {
    val confirmTktUrl: Uri
        get() = Uri.Builder().scheme("https").authority("www.confirmtkt.com")
            .appendPath("rbooking").appendPath("seat-availability")
            .appendPath(number).appendPath(from).appendPath(to).appendPath(cabin).appendPath(quota.name)
            .appendPath(date.format(DateTimeFormatter.ofPattern("dd-MM-uuuu", Locale.ROOT)))
            .build()
}

@Composable
private fun SeatBookingDialog(booking: SeatBooking, dismiss: () -> Unit) {
    val context = LocalContext.current
    val date = booking.date.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.getDefault()))
    var error by remember(booking) { mutableStateOf<String?>(null) }
    fun open(url: Uri) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, url))
            dismiss()
        } catch (_: ActivityNotFoundException) {
            error = "No browser or booking app is available to open this link."
        }
    }
    AlertDialog(
        onDismissRequest = dismiss,
        title = { Text("Continue to booking?") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${booking.number} · ${booking.name}", fontWeight = FontWeight.SemiBold)
                Text("${booking.from} → ${booking.to} · $date")
                Text("${booking.cabin} · ${booking.quota.label} (${booking.quota.name})")
                HorizontalDivider(Modifier.padding(vertical = 4.dp))
                BookingOption("Open ConfirmTkt", "Continue with journey details", R.drawable.booking_confirmtkt) {
                    open(booking.confirmTktUrl)
                }
                BookingOption("Open IRCTC", "Enter journey details on IRCTC", R.drawable.booking_irctc) {
                    open(Uri.parse("https://www.irctc.co.in/nget/train-search"))
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            FilledTonalButton(dismiss, colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer
            )) { Text("Cancel") }
        }
    )
}

@Composable
private fun BookingOption(title: String, detail: String, logo: Int, open: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = open, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
        color = colors.surface, border = BorderStroke(1.dp, colors.outlineVariant)) {
        Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(logo), contentDescription = null,
                modifier = Modifier.size(38.dp).clip(RoundedCornerShape(9.dp)))
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            SearchIcon(SearchGlyph.NEXT)
        }
    }
}

@Composable
private fun SeatDate(day: LocalDate, active: Boolean, status: MockSeatStatus?, live: Boolean, select: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val format = remember { DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault()) }
    val label = day.format(format)
    val background = if (active) colors.primaryContainer else colors.surface
    val text = if (active) colors.onPrimaryContainer else colors.onSurface
    Surface(
        onClick = select, color = background, contentColor = text,
        modifier = Modifier.width(122.dp).semantics { contentDescription = "Journey date $label"; selected = active }
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, Modifier.padding(top = 10.dp), fontWeight = if (active) FontWeight.Bold else FontWeight.Normal)
            Text(status?.dateLabel ?: if (live) "No data yet" else "No sample trains", Modifier.padding(top = 4.dp, bottom = 8.dp),
                style = MaterialTheme.typography.labelMedium, color = status?.accent(background) ?: text)
            Box(Modifier.width(80.dp).height(3.dp).background(if (active) colors.primary else Color.Transparent, RoundedCornerShape(2.dp)))
        }
    }
}

@Composable
private fun SeatJourneyCard(
    journey: SeatJourney, from: StationEntry, to: StationEntry, quota: SeatQuota, date: LocalDate, refresh: DateRefresh?,
    live: LiveSeatSearch?, onBooking: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    var timetableError by remember(journey.train.number) { mutableStateOf(false) }
    val schedule = live?.knownSchedule(journey)
    LaunchedEffect(live, journey, refresh) {
        if (live != null) {
            timetableError = false
            try {
                live.schedule(journey, refresh?.at ?: 0L)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                timetableError = true
            }
        }
    }
    Surface(
        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SeatIdentifier(journey.train.number, journey.train.name, train = true)
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.surfaceContainerLow)
                .padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(timetableTime(journey.departure.departure), fontWeight = FontWeight.SemiBold)
                    SeatIdentifier(from.code, from.name)
                }
                Text(journey.duration, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(timetableTime(journey.arrival.arrival), fontWeight = FontWeight.SemiBold)
                    SeatIdentifier(to.code, to.name)
                }
            }
            if (live != null && schedule == null) {
                Text(if (timetableError) "Could not verify the timetable. Use refresh to retry." else "Checking timetable…",
                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(schedule?.classes ?: journey.classes, key = { it }) { cabin ->
                        if (live == null) {
                            ClassSeatCard(cabin, seatPreview(journey, cabin, quota, date, refresh?.revision ?: 0),
                                refresh?.at, onBooking = { onBooking(cabin) })
                        } else {
                            LaunchedEffect(live, journey, cabin, date, refresh) {
                                live.check(journey, cabin, date, refresh?.at ?: 0L)
                            }
                            val result = live.result(journey, cabin, date)
                            ClassSeatCard(cabin, result?.quote, result?.checkedAt, live = true, message = result?.message,
                                onBooking = { onBooking(cabin) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SeatIdentifier(code: String, label: String, train: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (train) colors.primaryContainer else colors.tertiaryContainer,
            contentColor = if (train) colors.onPrimaryContainer else colors.onTertiaryContainer
        ) {
            Text(code, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold, maxLines = 1)
        }
        Surface(
            modifier = Modifier.weight(1f, fill = false), shape = RoundedCornerShape(12.dp),
            color = if (train) colors.secondaryContainer else lerp(colors.surface, colors.primaryContainer, .38f),
            contentColor = if (train) colors.onSecondaryContainer else colors.onSurface
        ) {
            Text(label, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium,
                maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun ClassSeatCard(cabin: String, seats: MockSeat?, refreshedAt: Long?,
                          live: Boolean = false, message: String? = null, onBooking: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val accent = seats?.status?.accent(colors.surfaceContainer) ?: colors.onSurfaceVariant
    val background = lerp(colors.surfaceContainer, accent, .14f)
    Surface(
        onClick = onBooking,
        modifier = Modifier.width(184.dp), shape = RoundedCornerShape(16.dp),
        color = background, border = BorderStroke(1.dp, lerp(colors.outlineVariant, accent, .42f))
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End)) {
                Text(cabin, Modifier.weight(1f), fontWeight = FontWeight.Bold)
                seats?.fare?.let { Text("₹$it") }
            }
            Text(railwayTextTime(seats?.label ?: message ?: "Checking availability…"), fontWeight = FontWeight.SemiBold,
                color = seats?.status?.accent(background) ?: colors.onSurfaceVariant)
            seats?.chance?.let {
                Surface(shape = RoundedCornerShape(8.dp), color = colors.secondaryContainer, contentColor = colors.onSecondaryContainer) {
                    Text("$it% Chance", Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
                }
            }
            val timestamp = refreshedAt?.let { railwayTime(Instant.ofEpochMilli(it).atZone(searchRailZone), withSeconds = true) }
            val note = if (live) {
                if (seats == null) null else message ?: timestamp?.let { "Checked $it" }
            } else if (timestamp == null) "Sample availability" else "Sample checked $timestamp"
            if (note != null) Text(railwayTextTime(note), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
    }
}

private fun MockSeatStatus.accent(background: Color): Color {
    val dark = background.luminance() < .4f
    return when (this) {
        MockSeatStatus.AVAILABLE -> if (dark) Color(0xFFA2E6B3) else Color(0xFF196734)
        MockSeatStatus.FEW -> if (dark) Color(0xFFFFC98A) else Color(0xFF844500)
        MockSeatStatus.RAC -> if (dark) Color(0xFFBEC6FF) else Color(0xFF384995)
        MockSeatStatus.WAITLIST -> if (dark) Color(0xFFFFB2A7) else Color(0xFF9A301D)
        MockSeatStatus.UNAVAILABLE, MockSeatStatus.UNKNOWN -> if (dark) Color(0xFFE0E0E0) else Color(0xFF505050)
    }
}
