package com.re.railexpert.screen.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.re.railexpert.BackBubble
import com.re.railexpert.LandingHeader
import com.re.railexpert.Panel
import com.re.railexpert.Section
import com.re.railexpert.screen.common.ClockFormat
import com.re.railexpert.screen.common.SearchGlyph
import com.re.railexpert.screen.common.SearchIcon
import com.re.railexpert.screen.pnr.BinRetention
import com.re.railexpert.screen.pnr.BinRetentionCard
import com.re.railexpert.screen.pnr.MockPnrStore
import com.re.railexpert.ui.ThemePreferences

internal enum class SettingsPage { HOME, THEME, SUPPORT, BIN, POLICIES, LICENSE }

@Composable
internal fun SettingsScreen(
    page: SettingsPage,
    navigate: (SettingsPage) -> Unit,
    theme: ThemePreferences,
    changeTheme: (ThemePreferences) -> Unit,
    clockFormat: ClockFormat,
    changeClock: (ClockFormat) -> Unit,
    retention: BinRetention,
    openRetention: () -> Unit,
    pnrStore: MockPnrStore,
    binRevision: Int,
    binChanged: () -> Unit
) {
    val back = {
        navigate(if (page == SettingsPage.POLICIES || page == SettingsPage.LICENSE) SettingsPage.SUPPORT
            else SettingsPage.HOME)
    }
    BackHandler(page != SettingsPage.HOME, onBack = back)
    if (page == SettingsPage.POLICIES) {
        PoliciesLegalScreen(back)
        return
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        key(page) {
            Column(
                Modifier.widthIn(max = 620.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = 22.dp, vertical = 15.dp),
                verticalArrangement = Arrangement.spacedBy(15.dp)
            ) {
                when (page) {
                    SettingsPage.HOME -> {
                        LandingHeader("Settings") { SearchIcon(SearchGlyph.SETTINGS, Modifier.size(32.dp)) }
                        SettingsRow("App Theme", "Appearance, colors and background", SettingsGlyph.THEME) {
                            navigate(SettingsPage.THEME)
                        }
                        TimeFormatCard(clockFormat, changeClock)
                        BinRetentionCard(retention, openRetention) { navigate(SettingsPage.BIN) }
                        SettingsRow("Help & Support", "Policies, issues and project information", SettingsGlyph.HELP) {
                            navigate(SettingsPage.SUPPORT)
                        }
                    }
                    SettingsPage.THEME -> {
                        BackBubble("Back", back)
                        AppThemeScreen(theme, changeTheme)
                    }
                    SettingsPage.BIN -> BinScreen(pnrStore, binRevision, binChanged, back)
                    SettingsPage.SUPPORT -> {
                        BackBubble("Back", back)
                        HelpSupportScreen(
                            openPolicies = { navigate(SettingsPage.POLICIES) },
                            openLicense = { navigate(SettingsPage.LICENSE) }
                        )
                    }
                    SettingsPage.LICENSE -> {
                        BackBubble("Back", back)
                        LicenseScreen()
                    }
                    SettingsPage.POLICIES -> Unit
                }
            }
        }
    }
}

@Composable
private fun TimeFormatCard(current: ClockFormat, changeClock: (ClockFormat) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SettingsMark(SettingsGlyph.CLOCK)
            Section("Time Format")
        }
        Row(Modifier.fillMaxWidth().selectableGroup(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            ClockFormat.entries.forEach { format ->
                val selected = current == format
                val shape = RoundedCornerShape(15.dp)
                Surface(
                    modifier = Modifier.weight(1f).clip(shape)
                        .selectable(selected, role = Role.RadioButton) { changeClock(format) },
                    shape = shape,
                    color = if (selected) colors.primaryContainer else colors.surfaceContainerLow,
                    contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
                    border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) colors.primary else colors.outlineVariant)
                ) {
                    Column(Modifier.padding(11.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(format.label, style = MaterialTheme.typography.labelMedium)
                        Text(format.sample, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

internal enum class SettingsGlyph { THEME, CLOCK, BIN, HELP, LEGAL, BUG, CODE, LICENSE }

@Composable
internal fun SettingsRow(title: String, detail: String, glyph: SettingsGlyph, open: (() -> Unit)? = null) {
    val shape = RoundedCornerShape(21.dp)
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    val content: @Composable () -> Unit = {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            SettingsMark(glyph)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (open != null) SearchIcon(SearchGlyph.NEXT)
        }
    }
    if (open == null) Surface(Modifier.fillMaxWidth(), shape = shape, border = border, content = content)
    else Surface(onClick = open, modifier = Modifier.fillMaxWidth(), shape = shape, border = border, content = content)
}

@Composable
internal fun SettingsMark(glyph: SettingsGlyph) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(13.dp), color = colors.secondaryContainer, contentColor = colors.onSecondaryContainer) {
        Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) {
            val ink = LocalContentColor.current
            Canvas(Modifier.size(22.dp)) {
                val scale = size.width / 24f
                val width = 1.7f * scale
                fun at(x: Int, y: Int) = Offset(x * scale, y * scale)
                fun line(x: Int, y: Int, endX: Int, endY: Int) =
                    drawLine(ink, at(x, y), at(endX, endY), width, StrokeCap.Round)
                fun circle(x: Int, y: Int, r: Int) = drawCircle(ink, r * scale, at(x, y), style = Stroke(width))
                when (glyph) {
                    SettingsGlyph.THEME -> { circle(12, 12, 8); line(12, 4, 12, 20); line(12, 8, 17, 8)
                        line(12, 12, 19, 12); line(12, 16, 17, 16) }
                    SettingsGlyph.CLOCK -> { circle(12, 12, 9); line(12, 7, 12, 12); line(12, 12, 16, 14) }
                    SettingsGlyph.BIN -> {
                        line(4, 7, 20, 7); line(9, 4, 15, 4)
                        line(6, 7, 7, 20); line(7, 20, 17, 20); line(17, 20, 18, 7)
                        line(10, 10, 10, 16); line(14, 10, 14, 16)
                    }
                    SettingsGlyph.HELP -> { circle(12, 12, 9); line(9, 9, 11, 7); line(11, 7, 15, 7)
                        line(15, 7, 16, 10); line(16, 10, 12, 13); circle(12, 17, 1) }
                    SettingsGlyph.LEGAL -> { line(12, 4, 12, 20); line(5, 7, 19, 7); line(7, 20, 17, 20)
                        line(6, 8, 3, 14); line(6, 8, 9, 14); line(3, 14, 9, 14)
                        line(18, 8, 15, 14); line(18, 8, 21, 14); line(15, 14, 21, 14) }
                    SettingsGlyph.BUG -> { circle(12, 13, 6); line(8, 4, 10, 7); line(16, 4, 14, 7)
                        line(3, 10, 6, 11); line(21, 10, 18, 11); line(3, 17, 6, 16); line(21, 17, 18, 16) }
                    SettingsGlyph.CODE -> { line(8, 6, 3, 12); line(3, 12, 8, 18)
                        line(16, 6, 21, 12); line(21, 12, 16, 18); line(14, 5, 10, 19) }
                    SettingsGlyph.LICENSE -> { line(6, 3, 14, 3); line(14, 3, 18, 7); line(18, 7, 18, 21)
                        line(18, 21, 6, 21); line(6, 21, 6, 3); line(9, 11, 15, 11); line(9, 15, 15, 15) }
                }
            }
        }
    }
}
