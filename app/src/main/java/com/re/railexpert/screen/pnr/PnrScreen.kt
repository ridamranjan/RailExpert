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
import com.re.railexpert.backend.BackendConfig
import com.re.railexpert.backend.api.PnrCheckFailure
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val SamplePnr = "0123456789"

@Composable
internal fun PnrScreen(
    scroll: ScrollState,
    adding: Boolean,
    setAdding: (Boolean) -> Unit,
    openPnr: String?,
    setOpenPnr: (String?) -> Unit,
    binRevision: Int,
    binChanged: () -> Unit
) {
    val context = LocalContext.current
    val store = remember(context) { MockPnrStore(context) }
    val focus = LocalFocusManager.current
    val scope = rememberCoroutineScope()
    val api = BackendConfig.pnr
    val addOpen by rememberUpdatedState(adding)
    var busy by remember { mutableStateOf(false) }
    var addGeneration by remember { mutableIntStateOf(0) }
    var refreshError by remember { mutableStateOf<String?>(null) }
    var saved by remember(store) { mutableStateOf(store.all()) }
    var entered by rememberSaveable { mutableStateOf("") }
    var addError by rememberSaveable { mutableStateOf<String?>(null) }
    var validationError by rememberSaveable { mutableStateOf(false) }
    var pendingDelete by rememberSaveable { mutableStateOf<String?>(null) }
    val details = saved.firstOrNull { it.pnr == openPnr && it.location == PnrLocation.ACTIVE }

    LaunchedEffect(adding, openPnr) { scroll.scrollTo(0) }
    LaunchedEffect(store, binRevision) { saved = store.all() }

    fun closeAdd() {
        addGeneration++
        setAdding(false)
        entered = ""
        addError = null
        validationError = false
    }

    BackHandler(adding || details != null) {
        if (adding) closeAdd() else setOpenPnr(null)
    }

    fun check(pnr: String) {
        if (busy) return
        validationError = pnr.length != 10 || pnr.any { it !in '0'..'9' }
        if (validationError) return
        busy = true
        val draft = entered
        val generation = addGeneration
        scope.launch {
            try {
                val existing = store.existing(pnr)
                val snapshot = if (existing == null && pnr != SamplePnr) api?.check(pnr) else null
                if (generation != addGeneration || !addOpen || entered != draft) return@launch
                val result = existing ?: store.check(pnr, snapshot)
                saved = store.all()
                if (result.location != PnrLocation.ACTIVE) {
                    addError = "This PNR is in the Bin. Recover it before opening details."
                    return@launch
                }
                closeAdd()
                focus.clearFocus()
                setOpenPnr(result.pnr)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                if (generation == addGeneration && addOpen && entered == draft) {
                    addError = (failure as? PnrCheckFailure)?.message ?: "Unable to check this PNR. Try again."
                }
            } finally {
                busy = false
            }
        }
    }

    fun perform(action: PnrAction, reservation: MockReservation) {
        when (action) {
            PnrAction.DELETE -> pendingDelete = reservation.pnr
            PnrAction.REFRESH -> {
                if (busy) return
                busy = true
                scope.launch {
                    try {
                        val snapshot = if (reservation.pnr == SamplePnr) null else api?.check(reservation.pnr)
                        if (reservation.snapshot != null && snapshot == null) {
                            throw PnrCheckFailure("Connect to the PNR backend to refresh this reservation.")
                        }
                        store.refresh(reservation.pnr, snapshot)
                        saved = store.all()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (failure: Exception) {
                        refreshError = (failure as? PnrCheckFailure)?.message ?: "Unable to refresh this PNR. Try again."
                    } finally {
                        busy = false
                    }
                }
            }
            else -> return
        }
        saved = store.all()
    }

    when {
        adding -> AddPnrScreen(
            entered = entered,
            invalid = validationError,
            error = addError,
            checking = busy,
            live = api != null,
            onEntry = { value ->
                entered = value.filter { it in '0'..'9' }.take(10)
                validationError = false
                addError = null
            },
            onSubmit = { check(entered) },
            onSample = { check(SamplePnr) },
            onBack = ::closeAdd
        )
        details != null -> PnrDetailsScreen(details, { setOpenPnr(null) }) { perform(it, details) }
        else -> SavedPnrScreen(
            saved = saved.filter { it.location == PnrLocation.ACTIVE },
            onAdd = { setAdding(true) },
            onOpen = setOpenPnr,
            onAction = ::perform
        )
    }

    refreshError?.let { message ->
        AlertDialog(
            onDismissRequest = { refreshError = null },
            title = { Text("PNR refresh") },
            text = { Text(message) },
            confirmButton = { TextButton({ refreshError = null }) { Text("OK") } }
        )
    }

    val target = saved.firstOrNull { it.pnr == pendingDelete }
    if (target != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Move PNR to Bin?") },
            text = { Text("You can recover this journey from the Bin.") },
            confirmButton = {
                TextButton({
                    store.moveToBin(target.pnr)
                    binChanged()
                    if (openPnr == target.pnr) setOpenPnr(null)
                    saved = store.all()
                    pendingDelete = null
                }) { Text("Move to Bin") }
            },
            dismissButton = { TextButton({ pendingDelete = null }) { Text("Cancel") } }
        )
    }
}
