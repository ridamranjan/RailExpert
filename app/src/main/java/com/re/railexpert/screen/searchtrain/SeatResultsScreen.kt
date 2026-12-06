package com.re.railexpert.screen.searchtrain

import com.re.railexpert.screen.common.railwayTime
import com.re.railexpert.screen.common.timetableTime
import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.re.railexpert.data.station.StationEntry
import com.re.railexpert.screen.track.TrackGlyph
import com.re.railexpert.screen.track.TrackIcon
import kotlinx.coroutines.delay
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
    val journeys = remember(from, to) { findSeatJourneys(from, to) }
    val dates = remember(search.day) {
        val first = maxOf(LocalDate.now(searchRailZone), search.day.minusDays(3))
        List(14) { first.plusDays(it.toLong()) }
    }
    var selected by rememberSaveable { mutableLongStateOf(search.day.toEpochDay()) }
    val date = LocalDate.ofEpochDay(selected)
    var refreshHistory by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    val reports = remember(refreshHistory) { refreshHistory.map(DateRefresh::decode).associateBy(DateRefresh::day) }
    val daysScroll = rememberLazyListState(initialFirstVisibleItemIndex = dates.indexOf(date).coerceAtLeast(0))
    var refreshAt by rememberSaveable { mutableLongStateOf(0L) }
    val cooldown by produceState(0L, refreshAt) {
        do {
            val left = (refreshAt - SystemClock.elapsedRealtime()).coerceAtLeast(0)
            value = (left + 999) / 1_000
            if (left != 0L) delay((left - (value - 1) * 1_000).coerceAtLeast(1))
        } while (left != 0L)
    }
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
                            if (cooldown > 0) Text("${cooldown}s", style = MaterialTheme.typography.labelMedium)
                            IconButton(
                                onClick = {
                                    val elapsed = SystemClock.elapsedRealtime()
                                    if (elapsed >= refreshAt) {
                                        refreshAt = elapsed + 60_000L
                                        val visible = daysScroll.layoutInfo.visibleItemsInfo.mapNotNull { dates.getOrNull(it.index) }
                                            .map(LocalDate::toEpochDay).ifEmpty { listOf(selected) }
                                        val changed = reports.toMutableMap()
                                        val checkedAt = System.currentTimeMillis()
                                        visible.forEach { day ->
                                            changed[day] = DateRefresh(day, (reports[day]?.revision ?: 0) + 1, checkedAt)
                                        }
                                        refreshHistory = ArrayList(changed.values.map(DateRefresh::encode))
                                    }
                                },
                                enabled = journeys.isNotEmpty() && cooldown == 0L,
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
                                val revision = reports[day.toEpochDay()]?.revision ?: 0
                                val summary = journeys.asSequence().flatMap { journey ->
                                    journey.classes.asSequence().map { seatPreview(journey, it, search.quota, day, revision).status }
                                }.minByOrNull(MockSeatStatus::ordinal)
                                SeatDate(day, day == date, summary) { selected = day.toEpochDay() }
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
                if (journeys.isEmpty()) item { Text("No direct trains in the mock timetable for this route.") }
                items(journeys, key = { it.train.number }) { journey ->
                    SeatJourneyCard(journey, from, to, search.quota, date, reports[selected])
                }
            }
        }
    }
}

@Composable
private fun SeatDate(day: LocalDate, active: Boolean, status: MockSeatStatus?, select: () -> Unit) {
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
            Text(status?.dateLabel ?: "No sample trains", Modifier.padding(top = 4.dp, bottom = 8.dp),
                style = MaterialTheme.typography.labelMedium, color = status?.accent(background) ?: text)
            Box(Modifier.width(80.dp).height(3.dp).background(if (active) colors.primary else Color.Transparent, RoundedCornerShape(2.dp)))
        }
    }
}

@Composable
private fun SeatJourneyCard(
    journey: SeatJourney, from: StationEntry, to: StationEntry, quota: SeatQuota, date: LocalDate, refresh: DateRefresh?
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SeatIdentifier(journey.train.number, journey.train.name, train = true)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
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
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(journey.classes, key = { it }) { cabin ->
                    ClassSeatCard(cabin, quota, seatPreview(journey, cabin, quota, date, refresh?.revision ?: 0), refresh?.at)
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
private fun ClassSeatCard(cabin: String, quota: SeatQuota, seats: MockSeat, refreshedAt: Long?) {
    val colors = MaterialTheme.colorScheme
    val accent = seats.status.accent(colors.surfaceContainer)
    val background = lerp(colors.surfaceContainer, accent, .14f)
    Surface(
        modifier = Modifier.width(184.dp), shape = RoundedCornerShape(16.dp),
        color = background, border = BorderStroke(1.dp, lerp(colors.outlineVariant, accent, .42f))
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End)) {
                Text("$cabin · ${quota.name}", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                Text("₹${seats.fare}")
            }
            Text(seats.label, fontWeight = FontWeight.SemiBold, color = seats.status.accent(background))
            seats.chance?.let {
                Surface(shape = RoundedCornerShape(8.dp), color = colors.secondaryContainer, contentColor = colors.onSecondaryContainer) {
                    Text("$it% Chance", Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
                }
            }
            Text(if (refreshedAt == null) "Sample availability" else "Sample checked ${railwayTime(Instant.ofEpochMilli(refreshedAt).atZone(searchRailZone), withSeconds = true)} IST",
                style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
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
    }
}
