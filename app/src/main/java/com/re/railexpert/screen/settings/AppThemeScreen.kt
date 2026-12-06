package com.re.railexpert.screen.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.re.railexpert.Hero
import com.re.railexpert.Panel
import com.re.railexpert.Section
import com.re.railexpert.screen.common.OptionDropdown
import com.re.railexpert.screen.common.SearchGlyph
import com.re.railexpert.screen.common.SearchIcon
import com.re.railexpert.ui.BackgroundDesign
import com.re.railexpert.ui.BackgroundMotion
import com.re.railexpert.ui.LocalBackgroundDrift
import com.re.railexpert.ui.ThemeAppearance
import com.re.railexpert.ui.ThemeBackground
import com.re.railexpert.ui.ThemePalette
import com.re.railexpert.ui.ThemePreferences
import com.re.railexpert.ui.appBackground

@Composable
internal fun AppThemeScreen(preferences: ThemePreferences, changeTheme: (ThemePreferences) -> Unit) {
    var showReset by rememberSaveable { mutableStateOf(false) }
    var showBatteryWarning by rememberSaveable { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val defaults = ThemePreferences()

    Hero("App Theme", "Make it yours", "Choose your appearance, palette and background.")
    Panel {
        Section("Live Preview")
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(19.dp))
                .appBackground(preferences.background, colors, preferences.design, drift = LocalBackgroundDrift.current)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("RailExpert", color = colors.onBackground, style = MaterialTheme.typography.titleLarge)
            Text("Sample journey", color = colors.onBackground, style = MaterialTheme.typography.bodyMedium)
            Surface(shape = CircleShape, color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
                Text("Bhubaneswar → Khurda Road", Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium)
            }
        }
    }
    Panel {
        OptionDropdown(
            label = "Appearance",
            options = ThemeAppearance.entries,
            current = preferences.appearance,
            labelFor = ThemeAppearance::label,
            select = { changeTheme(preferences.copy(appearance = it)) },
            leadingIcon = { SearchIcon(SearchGlyph.APPEARANCE) }
        )
        OptionDropdown(
            label = "Color Palette",
            options = ThemePalette.entries,
            current = preferences.palette,
            labelFor = ThemePalette::label,
            select = { changeTheme(preferences.copy(palette = it)) },
            leadingIcon = { PaletteSwatch(it.color) }
        )
    }
    Panel {
        OptionDropdown(
            label = "Background Style",
            options = ThemeBackground.entries,
            current = preferences.background,
            labelFor = ThemeBackground::label,
            select = { changeTheme(preferences.copy(background = it)) },
            leadingIcon = { style -> BackgroundThumbnail(style, BackgroundDesign.NONE) }
        )
        OptionDropdown(
            label = "Background Design",
            options = BackgroundDesign.entries,
            current = preferences.design,
            labelFor = BackgroundDesign::label,
            select = { changeTheme(preferences.copy(design = it)) },
            leadingIcon = { design -> BackgroundThumbnail(preferences.background, design) }
        )
        OptionDropdown(
            label = "Background Motion",
            options = BackgroundMotion.entries,
            current = preferences.motion,
            labelFor = BackgroundMotion::label,
            select = { motion ->
                when {
                    motion == BackgroundMotion.STATIC -> changeTheme(preferences.copy(motion = motion))
                    motion != preferences.motion -> showBatteryWarning = true
                }
            },
            leadingIcon = { motion ->
                if (motion == BackgroundMotion.ANIMATED) SearchIcon(SearchGlyph.WARNING)
                else SearchIcon(SearchGlyph.APPEARANCE)
            }
        )
        if (preferences.motion == BackgroundMotion.ANIMATED && preferences.design == BackgroundDesign.NONE) {
            Text("Choose a background design to see motion.", style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant)
        }
    }
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        OutlinedButton(
            onClick = { showReset = true },
            colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.errorContainer, contentColor = colors.onErrorContainer),
            border = BorderStroke(1.dp, colors.error)
        ) {
            SearchIcon(SearchGlyph.RESET)
            Spacer(Modifier.width(7.dp))
            Text("Reset to Default")
        }
    }

    if (showBatteryWarning) {
        AlertDialog(
            onDismissRequest = { showBatteryWarning = false },
            icon = { SearchIcon(SearchGlyph.WARNING) },
            title = { Text("Enable animated backgrounds?") },
            text = { Text("Continuous background motion may use more battery. You can switch back to Static anytime.") },
            confirmButton = {
                TextButton(onClick = {
                    changeTheme(preferences.copy(motion = BackgroundMotion.ANIMATED))
                    showBatteryWarning = false
                }) { Text("Enable animation") }
            },
            dismissButton = { TextButton(onClick = { showBatteryWarning = false }) { Text("Cancel") } }
        )
    }

    if (showReset) {
        AlertDialog(
            onDismissRequest = { showReset = false },
            title = { Text("Reset app theme?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Appearance · ${defaults.appearance.label}")
                    Text("Color palette · ${defaults.palette.label}")
                    Text("Background style · ${defaults.background.label}")
                    Text("Background design · ${defaults.design.label}")
                    Text("Background motion · ${defaults.motion.label}")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        changeTheme(defaults)
                        showReset = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = colors.error)
                ) { Text("Reset theme") }
            },
            dismissButton = { TextButton(onClick = { showReset = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun PaletteSwatch(color: Color) {
    Surface(Modifier.size(18.dp), shape = CircleShape, color = color,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)) {}
}


@Composable
private fun BackgroundThumbnail(style: ThemeBackground, design: BackgroundDesign) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.size(46.dp, 30.dp),
        shape = RoundedCornerShape(7.dp),
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Box(Modifier.fillMaxSize().appBackground(style, colors, design, preview = true))
    }
}
