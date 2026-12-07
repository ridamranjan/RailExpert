package com.re.railexpert.screen.others

import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.re.railexpert.backend.api.RailwayReport
import com.re.railexpert.screen.track.TrackGlyph
import com.re.railexpert.screen.track.TrackIcon
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal data class OtherReport(
    val report: RailwayReport?,
    val error: String?,
    val loading: Boolean,
    val refresh: PreviewRefresh
)

@Composable
internal fun rememberOtherReport(
    key: String, enabled: Boolean, cooldown: Long, poll: Long? = null, load: suspend (Boolean) -> RailwayReport
): OtherReport {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val source by rememberUpdatedState(load)
    val scope = rememberCoroutineScope()
    val gate = rememberPreviewRefresh(cooldown)
    var snapshot by remember(key) { mutableStateOf<RailwayReport?>(null) }
    var error by remember(key) { mutableStateOf<String?>(null) }
    var loading by remember(key) { mutableStateOf(false) }
    suspend fun fetch(force: Boolean) {
        if (loading) return
        loading = true
        try {
            snapshot = source(force)
            error = null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            error = (failure as? java.io.IOException)?.message ?: "Could not read the railway response."
        } finally {
            loading = false
        }
    }
    LaunchedEffect(enabled, key, lifecycle, poll) {
        if (!enabled) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            fetch(force = false)
            if (poll != null) while (true) {
                delay(poll)
                fetch(force = true)
            }
        }
    }
    return OtherReport(snapshot, error, loading, gate.copy(refresh = {
        if (!loading && gate.seconds == 0L) {
            gate.refresh()
            if (enabled) scope.launch { fetch(force = true) }
        }
    }))
}

@Composable
internal fun OtherReportRefreshButton(state: OtherReport, live: Boolean, label: String) {
    if (!live) {
        PreviewRefreshButton(state.refresh)
        return
    }
    if (state.refresh.seconds > 0) Text("${state.refresh.seconds}s", style = MaterialTheme.typography.labelSmall)
    IconButton(state.refresh.refresh, enabled = !state.loading && state.refresh.seconds == 0L,
        modifier = Modifier.semantics { contentDescription = label }) { TrackIcon(TrackGlyph.REFRESH) }
}
