package com.re.railexpert.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.re.railexpert.Hero
import com.re.railexpert.Panel
import com.re.railexpert.Section

private enum class PreviewAppearance(val label: String, val dark: Boolean = false) {
    SYSTEM("System"), LIGHT("Light"), DARK("Dark", true), AMOLED("AMOLED", true),
    SOFT_LIGHT("Soft Light"), SOFT_DARK("Soft Dark", true),
    CONTRAST_LIGHT("High Contrast Light"), CONTRAST_DARK("High Contrast Dark", true)
}

private enum class PreviewPalette(val label: String, val color: Color) {
    OCEAN("Ocean", Color(0xFF448BC4)), FOREST("Forest", Color(0xFF458768)),
    SUNSET("Sunset", Color(0xFFD67256)), MIDNIGHT("Midnight", Color(0xFF8375C9)),
    ROSE("Rose", Color(0xFFC56C92)), LAGOON("Lagoon", Color(0xFF259C9B)),
    AMBER("Amber", Color(0xFFCC8B30)), SLATE("Slate", Color(0xFF6D879F))
}

private enum class PreviewBackground(val label: String) { SOLID("Simplified"), GRADIENT("Gradient") }

@Composable
internal fun AppThemeScreen(currentAppearance: String) {
    val initial = PreviewAppearance.entries.firstOrNull { it.label == currentAppearance } ?: PreviewAppearance.SYSTEM
    var appearance by rememberSaveable { mutableStateOf(initial) }
    var palette by rememberSaveable { mutableStateOf(PreviewPalette.OCEAN) }
    var background by rememberSaveable { mutableStateOf(PreviewBackground.SOLID) }
    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()

    Hero("App Theme", "Make it yours", "Try appearance, palette and background options in the preview.")
    Panel {
        Section("Live Preview")
        val dark = if (appearance == PreviewAppearance.SYSTEM) systemDark else appearance.dark
        val base = when (appearance) {
            PreviewAppearance.AMOLED -> Color.Black
            PreviewAppearance.SOFT_LIGHT -> Color(0xFFF3ECE1)
            PreviewAppearance.SOFT_DARK -> Color(0xFF28282D)
            PreviewAppearance.CONTRAST_LIGHT -> Color.White
            PreviewAppearance.CONTRAST_DARK -> Color(0xFF101012)
            else -> if (dark) Color(0xFF1B242D) else Color(0xFFF4F8FC)
        }
        val accent = lerp(base, palette.color, if (dark) .45f else .32f)
        val ink = if (dark) Color.White else Color(0xFF101821)
        val previewBrush = if (background == PreviewBackground.GRADIENT) Brush.linearGradient(listOf(base, accent))
            else Brush.linearGradient(listOf(base, base))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(19.dp)).background(previewBrush).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("RailExpert", color = ink, style = MaterialTheme.typography.titleLarge)
            Text("Sample journey", color = ink, style = MaterialTheme.typography.bodyMedium)
            Surface(shape = CircleShape, color = accent, contentColor = ink) {
                Text("Bhubaneswar → Khurda Road", Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelMedium)
            }
        }
        Text("Preview selections apply to this card.", style = MaterialTheme.typography.bodySmall)
    }
    Panel {
        Section("Appearance")
        FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PreviewAppearance.entries.forEach { option ->
                FilterChip(appearance == option, { appearance = option }, { Text(option.label) })
            }
        }
    }
    Panel {
        Section("Color Palette")
        FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PreviewPalette.entries.forEach { option ->
                FilterChip(palette == option, { palette = option }, { Text(option.label) },
                    leadingIcon = { Box(Modifier.size(13.dp).background(option.color, CircleShape)) })
            }
        }
    }
    Panel {
        Section("Background Style")
        FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PreviewBackground.entries.forEach { option ->
                FilterChip(background == option, { background = option }, { Text(option.label) })
            }
        }
    }
    Panel {
        Section("Current Preferences")
        Text("App appearance · $currentAppearance")
        Text("Preview · ${appearance.label} · ${palette.label} · ${background.label}",
            style = MaterialTheme.typography.bodyMedium)
        OutlinedButton(onClick = {
            appearance = PreviewAppearance.SYSTEM
            palette = PreviewPalette.OCEAN
            background = PreviewBackground.SOLID
        }, enabled = appearance != PreviewAppearance.SYSTEM ||
            palette != PreviewPalette.OCEAN || background != PreviewBackground.SOLID) { Text("Reset to Default") }
    }
}
