package com.re.railexpert.screen.others

import com.re.railexpert.screen.common.railwayTime
import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.re.railexpert.screen.track.TrackGlyph
import com.re.railexpert.screen.track.TrackIcon
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal val otherRailZone: ZoneId = ZoneId.of("Asia/Kolkata")
private val snapshotFormat = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
@Composable
internal fun sampleTime(at: Long): String {
    val time = Instant.ofEpochMilli(at).atZone(otherRailZone)
    return "${snapshotFormat.format(time)}, ${railwayTime(time, withSeconds = true)} IST"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OtherScreen(
    title: String, back: () -> Unit, actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Scaffold(
            modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                TopAppBar(
                    title = { Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge) },
                    navigationIcon = {
                        IconButton(back, Modifier.semantics { contentDescription = "Back" }) { TrackIcon(TrackGlyph.BACK) }
                    },
                    actions = actions,
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
                )
            },
            content = content
        )
    }
}

@Composable
internal fun OtherPanel(content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp), content = content)
    }
}

@Composable
internal fun OtherResultHeader(title: String, code: String, caption: String, icon: OtherFeatureIcon) {
    val colors = MaterialTheme.colorScheme
    Surface(
        Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp),
        color = colors.primaryContainer, contentColor = colors.onPrimaryContainer
    ) {
        Row(Modifier.padding(17.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                OtherBadge(code)
                Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(caption, style = MaterialTheme.typography.bodyMedium)
            }
            FeatureGlyph(icon, colors.onPrimaryContainer.copy(alpha = .55f), Modifier.size(50.dp))
        }
    }
}

@Composable
internal fun OtherBadge(text: String, alert: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (alert) colors.errorContainer else colors.secondaryContainer,
        contentColor = if (alert) colors.onErrorContainer else colors.onSecondaryContainer
    ) {
        Text(text, Modifier.padding(horizontal = 8.dp, vertical = 5.dp), style = MaterialTheme.typography.labelMedium)
    }
}

internal data class PreviewRefresh(val updatedAt: Long, val seconds: Long, val refresh: () -> Unit)

@Composable
internal fun rememberPreviewRefresh(cooldownMillis: Long): PreviewRefresh {
    var updated by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    var readyAt by rememberSaveable { mutableLongStateOf(0L) }
    val seconds by produceState(0L, readyAt) {
        while (true) {
            val remaining = (readyAt - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
            value = (remaining + 999) / 1_000
            if (remaining == 0L) break
            delay((remaining - (value - 1) * 1_000).coerceAtLeast(1L))
        }
    }
    return PreviewRefresh(updated, seconds) {
        val now = SystemClock.elapsedRealtime()
        if (now >= readyAt) {
            updated = System.currentTimeMillis()
            readyAt = now + cooldownMillis
        }
    }
}

@Composable
internal fun PreviewRefreshButton(refresh: PreviewRefresh) {
    if (refresh.seconds > 0) Text("${refresh.seconds}s", style = MaterialTheme.typography.labelSmall)
    IconButton(refresh.refresh, enabled = refresh.seconds == 0L,
        modifier = Modifier.semantics { contentDescription = "Refresh sample results" }) { TrackIcon(TrackGlyph.REFRESH) }
}
