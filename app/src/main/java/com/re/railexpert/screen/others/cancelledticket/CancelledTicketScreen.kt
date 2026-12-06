package com.re.railexpert.screen.others.cancelledticket

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.re.railexpert.screen.common.*
import com.re.railexpert.screen.others.*
import com.re.railexpert.screen.track.trackTrains
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class DisruptionType(val label: String, val ink: Color) {
    FULL("Fully cancelled", Color(0xFFEF5266)), PARTIAL("Partially cancelled", Color(0xFFEAB943)),
    DIVERTED("Diverted", Color(0xFF9A76F0)), RESCHEDULED("Rescheduled", Color(0xFF24BAA7))
}

private data class Disruption(val number: String, val type: DisruptionType, val detail: String)

private val notices = listOf(
    Disruption("11020", DisruptionType.FULL, "The sample departure from Bhubaneswar is cancelled for the entire route."),
    Disruption("12841", DisruptionType.PARTIAL, "The sample service terminates at Bhubaneswar instead of Vijayawada."),
    Disruption("12002", DisruptionType.DIVERTED, "The sample service skips Agra Cantt on the diverted route."),
    Disruption("11019", DisruptionType.RESCHEDULED, "The sample departure from Mumbai CSMT moves from 14:00 to 16:30.")
)
private val clockDate = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH).withZone(otherRailZone)
private val clockTime = DateTimeFormatter.ofPattern("HH:mm:ss 'IST'", Locale.ENGLISH).withZone(otherRailZone)

@Composable
internal fun CancelledTicketScreen(back: () -> Unit) {
    val refresh = rememberPreviewRefresh(2 * 60_000L)
    val now by produceState(Instant.now()) {
        while (true) {
            delay(1_000)
            value = Instant.now()
        }
    }
    var query by rememberSaveable { mutableStateOf("") }
    var selectedKinds by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    var sortByNumber by rememberSaveable { mutableStateOf(false) }
    var filterMenu by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    val matches = notices.filter { notice ->
        val train = trackTrains.first { it.number == notice.number }
        val needle = query.trim()
        train.label.contains(needle, ignoreCase = true) || train.route.any {
            it.station.label.contains(needle, ignoreCase = true)
        }
    }
    val filtered = matches.filter { selectedKinds.isEmpty() || it.type.name in selectedKinds }
    val results = if (sortByNumber) filtered.sortedBy { it.number } else filtered

    OtherScreen("Cancelled Ticket", back) { insets ->
        Box(Modifier.fillMaxSize().padding(insets)) {
            DisruptionBackground()
            LazyColumn(
                Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Surface(shape = RoundedCornerShape(15.dp), color = MaterialTheme.colorScheme.surface) {
                                Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                                    FeatureGlyph(OtherFeatureIcon.CANCELLATIONS, MaterialTheme.colorScheme.error, Modifier.size(30.dp))
                                }
                            }
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(clockDate.format(now), style = MaterialTheme.typography.labelMedium)
                                Text(clockTime.format(now), style = MaterialTheme.typography.titleMedium)
                            }
                            PreviewRefreshButton(refresh)
                        }
                        Text("Service disruptions", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        SearchToolbar(query, { query = it }, "Train name, number or station") {
                            Box {
                                SearchTool("Filters", SearchGlyph.FILTER, { filterMenu = true }, selectedKinds.size)
                                DropdownMenu(filterMenu, { filterMenu = false }) {
                                    DisruptionType.entries.forEach { type ->
                                        val checked = type.name in selectedKinds
                                        DropdownMenuItem(
                                            text = { Text(type.label) },
                                            leadingIcon = { Checkbox(checked, onCheckedChange = null) },
                                            onClick = {
                                                selectedKinds = ArrayList(
                                                    if (checked) selectedKinds - type.name else selectedKinds + type.name
                                                )
                                            }
                                        )
                                    }
                                    HorizontalDivider()
                                    DropdownMenuItem({ Text("Clear filters") }, {
                                        selectedKinds = arrayListOf()
                                        filterMenu = false
                                    })
                                }
                            }
                            Box {
                                SearchTool("Sort", SearchGlyph.SORT, { sortMenu = true })
                                DropdownMenu(sortMenu, { sortMenu = false }) {
                                    listOf("Latest reports", "Train number").forEachIndexed { index, option ->
                                        val active = sortByNumber == (index == 1)
                                        DropdownMenuItem(
                                            text = { Text(option, fontWeight = if (active) FontWeight.Bold else FontWeight.Normal) },
                                            onClick = { sortByNumber = index == 1; sortMenu = false }
                                        )
                                    }
                                }
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            DisruptionCount("Total", matches.size, MaterialTheme.colorScheme.primary)
                            DisruptionType.entries.forEach { type ->
                                DisruptionCount(type.label, matches.count { it.type == type }, type.ink)
                            }
                        }
                        Text("Sample updated ${sampleTime(refresh.updatedAt)} · ${results.size} results",
                            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (results.isEmpty()) item { OtherPanel { Text("No matching sample notices.") } }
                items(results, key = Disruption::number) { notice ->
                    DisruptionCard(notice, clockDate.format(Instant.ofEpochMilli(refresh.updatedAt)))
                }
            }
        }
    }
}

@Composable
private fun DisruptionCount(label: String, count: Int, ink: Color) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surface, tonalElevation = 1.dp) {
        Row(Modifier.padding(horizontal = 9.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(Modifier.size(7.dp).background(ink, CircleShape))
            Text("$label $count", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun DisruptionCard(notice: Disruption, date: String) {
    val train = trackTrains.first { it.number == notice.number }
    val origin = train.route.first().station
    val destination = train.route.last().station
    val colors = MaterialTheme.colorScheme
    var expanded by rememberSaveable { mutableStateOf(false) }
    Card(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface)) {
        Column(Modifier.animateContentSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(3.dp).height(36.dp).background(notice.type.ink, CircleShape))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(train.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text("${notice.type.label} · ${origin.code} → ${destination.code} · $date",
                        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                Text(if (expanded) "⌃" else "⌄", style = MaterialTheme.typography.titleMedium)
            }
            if (expanded) {
                HorizontalDivider()
                listOf("From" to origin.name, "To" to destination.name, "Notice" to notice.detail).forEach { (label, value) ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                        Text(value, Modifier.weight(2f), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun DisruptionBackground() {
    val colors = MaterialTheme.colorScheme
    Canvas(Modifier.fillMaxSize()) {
        val accent = colors.primary
        drawRect(Brush.verticalGradient(listOf(accent.copy(alpha = .10f), colors.background), endY = size.height * .72f))
        val junction = Offset(size.width * .84f, size.height * .37f)
        val line = Path().apply {
            moveTo(size.width * .50f, 0f)
            quadraticTo(size.width * .97f, size.height * .15f, junction.x, junction.y)
            cubicTo(size.width * .65f, size.height * .60f, size.width * .10f, size.height * .58f, size.width * .20f, size.height)
        }
        drawPath(line, accent.copy(alpha = .19f), style = Stroke(1.dp.toPx()))
        drawCircle(accent.copy(alpha = .38f), 4.dp.toPx(), junction)
    }
}
