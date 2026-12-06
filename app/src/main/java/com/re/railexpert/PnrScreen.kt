package com.re.railexpert

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.PersistableBundle
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private const val SamplePnr = "0123456789"
private val checkedTimeFormat = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm:ss", Locale.ENGLISH)
    .withZone(ZoneId.of("Asia/Kolkata"))

private data class MockReservation(val pnr: String, val checkedAt: Long, val revision: Int) {
    val maskedPnr get() = "PNR ••••••" + pnr.takeLast(4)
    val confirmed get() = revision > 0
}

/** Saves the check metadata used to reconstruct the same deterministic mock snapshot. */
private class MockPnrStore(context: Context) {
    private val preferences = context.getSharedPreferences("mock_pnr", Context.MODE_PRIVATE)

    fun all(): List<MockReservation> = preferences.all.keys.mapNotNull(::find)
        .sortedWith(compareByDescending<MockReservation> { it.checkedAt }.thenBy { it.pnr })

    fun find(pnr: String): MockReservation? {
        val saved = preferences.getString(pnr, null) ?: return null
        val checkedAt = saved.substringBefore('/').toLongOrNull() ?: return null
        val revision = saved.substringAfter('/').toIntOrNull() ?: return null
        return MockReservation(pnr, checkedAt, revision)
    }

    fun check(pnr: String): MockReservation = find(pnr) ?: save(MockReservation(pnr, System.currentTimeMillis(), 0))

    fun refresh(pnr: String): MockReservation? = find(pnr)?.let { existing ->
        save(existing.copy(checkedAt = System.currentTimeMillis(), revision = existing.revision + 1))
    }

    private fun save(reservation: MockReservation): MockReservation {
        preferences.edit().putString(reservation.pnr, "${reservation.checkedAt}/${reservation.revision}").apply()
        return reservation
    }
}

@Composable
internal fun PnrScreen(scroll: ScrollState) {
    val context = LocalContext.current
    val store = remember(context) { MockPnrStore(context) }
    val focus = LocalFocusManager.current
    var entered by rememberSaveable { mutableStateOf("") }
    var adding by rememberSaveable { mutableStateOf(false) }
    var openPnr by rememberSaveable { mutableStateOf<String?>(null) }
    var invalid by rememberSaveable { mutableStateOf(false) }
    var saved by remember(store) { mutableStateOf(store.all()) }
    val details = saved.firstOrNull { it.pnr == openPnr }

    fun closeAdd() {
        adding = false
        invalid = false
        entered = ""
    }

    BackHandler(adding || details != null) {
        if (adding) closeAdd() else openPnr = null
    }
    LaunchedEffect(adding, openPnr) { scroll.scrollTo(0) }

    fun check(pnr: String) {
        invalid = pnr.length != 10 || pnr.any { it !in '0'..'9' }
        if (invalid) return
        val reservation = store.check(pnr)
        saved = store.all()
        closeAdd()
        focus.clearFocus()
        openPnr = reservation.pnr
    }

    if (adding) {
        AddPnrPage(
            entered = entered,
            invalid = invalid,
            onEntry = { value -> entered = value.filter { it in '0'..'9' }.take(10); invalid = false },
            onSubmit = { check(entered) },
            onSample = { check(SamplePnr) },
            onBack = ::closeAdd
        )
        return
    }
    if (details == null) {
        SavedPnrPage(saved, onAdd = { adding = true }, onOpen = { openPnr = it })
        return
    }
    TextButton({ openPnr = null }) { Text("←  Saved PNRs") }
    PnrHeader("Konark Express", "11020 · Sample reservation")
    Panel {
        InfoRow(details.maskedPnr, "11020 · 3A · General", "Saved")
        Text("Last checked ${checkedTimeFormat.format(Instant.ofEpochMilli(details.checkedAt))} IST",
            style = MaterialTheme.typography.bodySmall)
        Text(statusLine(details), style = MaterialTheme.typography.bodyMedium)
        Action("Refresh status") {
            if (store.refresh(details.pnr) != null) saved = store.all()
        }
    }
    Panel {
        Section("Passenger status")
        InfoRow("Passenger 1", "Booked: CNF · B2, berth 34", "Confirmed")
        HorizontalDivider()
        InfoRow(
            "Passenger 2",
            if (details.confirmed) "Booked: RAC 2 · Now B2, berth 35" else "Booked: RAC 2 · Now RAC 2",
            if (details.confirmed) "Confirmed" else "RAC"
        )
        HorizontalDivider()
        InfoRow("Chart status", if (details.confirmed) "Chart prepared" else "Chart not prepared")
    }
}

@Composable
private fun PnrHeader(title: String, subtitle: String, onAdd: (() -> Unit)? = null) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall)
            }
            if (onAdd != null) {
                FilledIconButton(
                    onClick = onAdd,
                    modifier = Modifier.semantics { contentDescription = "Add PNR" }
                ) {
                    val tint = LocalContentColor.current
                    Canvas(Modifier.size(20.dp)) {
                        val inset = size.width * .2f
                        drawLine(tint, Offset(inset, center.y), Offset(size.width - inset, center.y), 2.dp.toPx(), StrokeCap.Round)
                        drawLine(tint, Offset(center.x, inset), Offset(center.x, size.height - inset), 2.dp.toPx(), StrokeCap.Round)
                    }
                }
            }
        }
    }
}

private val railwayZone = ZoneId.of("Asia/Kolkata")
private val sampleDeparture = java.time.ZonedDateTime.of(2026, 12, 19, 15, 20, 0, 0, railwayZone)
private val sampleArrival = sampleDeparture.plusDays(2).withHour(4).withMinute(0)
private val journeyTimeFormat = DateTimeFormatter.ofPattern("dd MMM · HH:mm", Locale.ENGLISH)

@Composable
private fun SavedPnrPage(saved: List<MockReservation>, onAdd: () -> Unit, onOpen: (String) -> Unit) {
    PnrHeader("PNR Expert", "Your journeys, saved", onAdd)
    if (saved.isEmpty()) {
        Spacer(Modifier.height(22.dp))
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Your journeys start here", style = MaterialTheme.typography.headlineSmall,
                textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
            Text("Add a PNR to save your journey and check its reservation status.", textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onAdd, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Text("Add your first PNR") }
        }
        return
    }

    val now = java.time.ZonedDateTime.now(railwayZone)
    val section = when {
        now < sampleDeparture -> "Upcoming journeys"
        now < sampleArrival -> "Ongoing journeys"
        else -> "Past journeys"
    }
    var expanded by rememberSaveable(section) { mutableStateOf(true) }
    OutlinedButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
        Text(section, modifier = Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
        Text("${saved.size}  ${if (expanded) "▴" else "▾"}")
    }
    if (expanded) saved.forEach { reservation ->
        SavedJourneyCard(reservation) { onOpen(reservation.pnr) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavedJourneyCard(reservation: MockReservation, onOpen: () -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("11020 · Konark Express", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold)
                IconButton(
                    onClick = {
                        val clip = ClipData.newPlainText("PNR", reservation.pnr)
                        clip.description.extras = PersistableBundle().apply {
                            putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
                        }
                        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
                    },
                    modifier = Modifier.semantics { contentDescription = "Copy PNR ending in ${reservation.pnr.takeLast(4)}" }
                ) {
                    val tint = LocalContentColor.current
                    Canvas(Modifier.size(20.dp)) {
                        val line = Stroke(1.5.dp.toPx())
                        val sheet = Size(size.width * .56f, size.height * .65f)
                        drawRect(tint, Offset(size.width * .14f, size.height * .11f), sheet, style = line)
                        drawRect(colors.surface, Offset(size.width * .3f, size.height * .24f), sheet)
                        drawRect(tint, Offset(size.width * .3f, size.height * .24f), sheet, style = line)
                    }
                }
            }
            Text("Bhubaneswar → Mumbai CSMT", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(sampleDeparture.format(journeyTimeFormat), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                Text(sampleArrival.format(journeyTimeFormat), Modifier.weight(1f), style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.End)
            }
            HorizontalDivider()
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PnrPill(reservation.maskedPnr)
                    Text("Checked ${checkedTimeFormat.format(Instant.ofEpochMilli(reservation.checkedAt))} IST",
                        style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                }
                PnrPill(if (reservation.confirmed) "CNF" else "Mixed")
            }
        }
    }
}

@Composable
private fun PnrPill(label: String) {
    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = CircleShape) {
        Text(label, Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

@Composable
private fun AddPnrPage(
    entered: String,
    invalid: Boolean,
    onEntry: (String) -> Unit,
    onSubmit: () -> Unit,
    onSample: () -> Unit,
    onBack: () -> Unit
) {
    TextButton(onBack) { Text("←  Add PNR") }
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(13.dp)) {
        Surface(shape = CircleShape, color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
            Box(Modifier.sizeIn(minWidth = 80.dp, minHeight = 80.dp).padding(12.dp),
                contentAlignment = Alignment.Center) {
                Text("10", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            }
        }
        Text("Track a new journey", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center)
        Text("Enter your 10-digit PNR to check its sample reservation status.",
            style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = entered,
                onValueChange = onEntry,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("PNR number") },
                placeholder = { Text("Enter 10 digits") },
                singleLine = true,
                isError = invalid,
                supportingText = {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(if (invalid) "Enter all 10 digits." else "10 digits", Modifier.weight(1f))
                        Text("${entered.length}/10")
                    }
                },
                shape = RoundedCornerShape(15.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmit() })
            )
            Action("Check PNR status", onSubmit)
            TextButton(onSample) { Text("Try a sample PNR") }
        }
    }
    Surface(shape = RoundedCornerShape(20.dp), color = colors.secondaryContainer,
        contentColor = colors.onSecondaryContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text("Your journey, saved", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text("Successful checks save automatically. Open a saved journey any time and refresh when you choose.",
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

private fun statusLine(reservation: MockReservation): String = when (reservation.revision) {
    0 -> "Initial check"
    1 -> "Refreshed once"
    else -> "Refreshed ${reservation.revision} times"
}
