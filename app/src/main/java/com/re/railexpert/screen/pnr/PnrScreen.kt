package com.re.railexpert.screen.pnr

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import kotlinx.coroutines.delay

private const val SamplePnr = "0123456789"

@Composable
internal fun PnrScreen(scroll: ScrollState) {
    val context = LocalContext.current
    val store = remember(context) { MockPnrStore(context) }
    val focus = LocalFocusManager.current
    var saved by remember(store) { mutableStateOf(store.all()) }
    var entered by rememberSaveable { mutableStateOf("") }
    var adding by rememberSaveable { mutableStateOf(false) }
    var location by rememberSaveable { mutableStateOf(PnrLocation.ACTIVE) }
    var openPnr by rememberSaveable { mutableStateOf<String?>(null) }
    var addError by rememberSaveable { mutableStateOf<String?>(null) }
    var validationError by rememberSaveable { mutableStateOf(false) }
    var pendingDelete by rememberSaveable { mutableStateOf<String?>(null) }
    var clearingBin by rememberSaveable { mutableStateOf(false) }
    val details = saved.firstOrNull { it.pnr == openPnr && it.location == PnrLocation.ACTIVE }

    LaunchedEffect(adding, openPnr, location) { scroll.scrollTo(0) }
    LaunchedEffect(store) {
        while (true) {
            store.expireBin()
            saved = store.all()
            delay(60_000)
        }
    }

    fun closeAdd() {
        adding = false
        entered = ""
        addError = null
        validationError = false
    }

    BackHandler(adding || details != null || location != PnrLocation.ACTIVE) {
        when {
            adding -> closeAdd()
            details != null -> openPnr = null
            else -> location = PnrLocation.ACTIVE
        }
    }

    fun check(pnr: String) {
        validationError = pnr.length != 10 || pnr.any { it !in '0'..'9' }
        if (validationError) return
        val result = store.check(pnr)
        if (result.location != PnrLocation.ACTIVE) {
            val place = if (result.location == PnrLocation.ARCHIVE) "Archive" else "Bin"
            addError = "This PNR is in $place. Recover it before opening details."
            return
        }
        saved = store.all()
        closeAdd()
        focus.clearFocus()
        openPnr = result.pnr
    }

    fun perform(action: PnrAction, reservation: MockReservation) {
        when (action) {
            PnrAction.ARCHIVE -> {
                store.archive(reservation.pnr)
                openPnr = null
            }
            PnrAction.RECOVER -> {
                store.recover(reservation.pnr)
                location = PnrLocation.ACTIVE
            }
            PnrAction.DELETE -> pendingDelete = reservation.pnr
            PnrAction.REFRESH -> store.refresh(reservation.pnr)
            else -> return
        }
        saved = store.all()
    }

    when {
        adding -> AddPnrScreen(
            entered = entered,
            invalid = validationError,
            error = addError,
            onEntry = { value ->
                entered = value.filter { it in '0'..'9' }.take(10)
                validationError = false
                addError = null
            },
            onSubmit = { check(entered) },
            onSample = { check(SamplePnr) },
            onBack = ::closeAdd
        )
        details != null -> PnrDetailsScreen(details, { openPnr = null }) { perform(it, details) }
        else -> SavedPnrScreen(
            saved = saved.filter { it.location == location },
            location = location,
            onAdd = { adding = true },
            onOpen = { openPnr = it },
            onNavigate = { location = it },
            onAction = ::perform,
            onClearBin = { clearingBin = true }
        )
    }

    val target = saved.firstOrNull { it.pnr == pendingDelete }
    if (target != null || clearingBin) {
        val permanent = clearingBin || target?.location == PnrLocation.BIN
        fun dismiss() {
            pendingDelete = null
            clearingBin = false
        }
        AlertDialog(
            onDismissRequest = ::dismiss,
            title = { Text(if (permanent) "Delete permanently?" else "Move PNR to Bin?") },
            text = {
                Text(when {
                    clearingBin -> "This removes every PNR in the Bin."
                    permanent -> "This removes the saved journey permanently."
                    else -> "You can recover this journey from the Bin."
                })
            },
            confirmButton = {
                TextButton({
                    if (permanent) store.purge(target?.pnr) else if (target != null) store.moveToBin(target.pnr)
                    if (openPnr == target?.pnr) openPnr = null
                    saved = store.all()
                    dismiss()
                }) { Text(if (permanent) "Delete permanently" else "Move to Bin") }
            },
            dismissButton = { TextButton(::dismiss) { Text("Cancel") } }
        )
    }
}
