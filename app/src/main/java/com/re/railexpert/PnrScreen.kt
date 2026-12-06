package com.re.railexpert

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardActions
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
    var openPnr by rememberSaveable { mutableStateOf<String?>(null) }
    var invalid by rememberSaveable { mutableStateOf(false) }
    var saved by remember(store) { mutableStateOf(store.all()) }
    val details = saved.firstOrNull { it.pnr == openPnr }

    BackHandler(details != null) { openPnr = null }
    LaunchedEffect(openPnr) { scroll.scrollTo(0) }

    fun check(pnr: String) {
        invalid = pnr.length != 10 || pnr.any { it !in '0'..'9' }
        if (invalid) return
        val reservation = store.check(pnr)
        saved = store.all()
        entered = ""
        focus.clearFocus()
        openPnr = reservation.pnr
    }

    if (details == null) {
        Hero("Reservations", "Check your PNR", "See passenger status and find your saved sample journeys.")
        Panel {
            OutlinedTextField(
                value = entered,
                onValueChange = { value -> entered = value.filter { it in '0'..'9' }.take(10); invalid = false },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("PNR number") },
                placeholder = { Text("Enter 10 digits") },
                singleLine = true,
                isError = invalid,
                supportingText = { Text(if (invalid) "Enter all 10 digits." else "Use a sample number for this preview.") },
                shape = RoundedCornerShape(15.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { check(entered) })
            )
            Action("Check status") { check(entered) }
            TextButton({ check(SamplePnr) }) { Text("Try a sample PNR") }
        }
        Panel {
            Section("Saved journeys")
            if (saved.isEmpty()) {
                Text("Your first check will appear here.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            saved.forEachIndexed { index, reservation ->
                if (index > 0) HorizontalDivider()
                ToolRow("Konark Express · ${reservation.maskedPnr}", statusLine(reservation)) {
                    openPnr = reservation.pnr
                }
            }
        }
        return
    }

    TextButton({ openPnr = null }) { Text("←  Saved PNRs") }
    Hero("Sample reservation", "Konark Express", "Bhubaneswar to Mumbai CSMT")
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

private fun statusLine(reservation: MockReservation): String = when (reservation.revision) {
    0 -> "Initial check"
    1 -> "Refreshed once"
    else -> "Refreshed ${reservation.revision} times"
}
