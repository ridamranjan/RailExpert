package com.re.railexpert.screen.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.re.railexpert.Hero
import com.re.railexpert.Panel
import com.re.railexpert.Section
import com.re.railexpert.screen.common.OptionDropdown
import com.re.railexpert.screen.common.SearchGlyph
import com.re.railexpert.screen.common.SearchIcon
import com.re.railexpert.ui.BackgroundArtwork
import com.re.railexpert.ui.BackgroundDesign
import com.re.railexpert.ui.BackgroundFrame
import com.re.railexpert.ui.BackgroundMotion
import com.re.railexpert.ui.ThemeAppearance
import com.re.railexpert.ui.ThemeBackground
import com.re.railexpert.ui.ThemePalette
import com.re.railexpert.ui.ThemePreferences
import com.re.railexpert.ui.appBackground
import com.re.railexpert.ui.hasImportedBackground
import com.re.railexpert.ui.RailExpertTheme
import com.re.railexpert.ui.applyStagedBackground
import com.re.railexpert.ui.stageBackground
import com.re.railexpert.ui.stagedBackgroundFile
import java.io.File
import java.io.IOException
import kotlinx.coroutines.launch

@Composable
internal fun AppThemeScreen(preferences: ThemePreferences, changeTheme: (ThemePreferences) -> Unit) {
    var showReset by rememberSaveable { mutableStateOf(false) }
    var showBatteryWarning by rememberSaveable { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    var importError by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingName by rememberSaveable { mutableStateOf<String?>(null) }
    var recommendedAppearance by rememberSaveable { mutableStateOf(ThemeAppearance.SYSTEM) }
    var recommendedPalette by rememberSaveable { mutableStateOf(ThemePalette.OCEAN) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentPreferences by rememberUpdatedState(preferences)
    val applyTheme by rememberUpdatedState(changeTheme)
    val importImage = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null || importing || pendingName != null) return@rememberLauncherForActivityResult
        importing = true
        importError = null
        scope.launch {
            try {
                val staged = stageBackground(context, uri)
                recommendedAppearance = staged.appearance
                recommendedPalette = staged.palette
                pendingName = staged.file.name
            } catch (failure: IOException) {
                importError = failure.message ?: "Could not import that image."
            } catch (_: SecurityException) {
                importError = "Could not read that image."
            } finally {
                importing = false
            }
        }
    }
    pendingName?.let { name ->
        val file = remember(name, context) { stagedBackgroundFile(context, name) }
        if (file == null) {
            LaunchedEffect(name) {
                pendingName = null
                importError = "The preview has expired. Import the image again."
            }
        } else {
            key(name) {
                ImportThemeDialog(
                    file, currentPreferences, recommendedAppearance, recommendedPalette,
                    cancel = {
                        file.delete()
                        pendingName = null
                    },
                    apply = { appearance, palette ->
                        try {
                            val version = applyStagedBackground(context, file)
                            applyTheme(currentPreferences.copy(
                                appearance = appearance, palette = palette,
                                artwork = BackgroundArtwork.IMPORTED, importedVersion = version
                            ))
                            pendingName = null
                        } catch (failure: IOException) {
                            importError = failure.message ?: "Could not apply that background."
                            file.delete()
                            pendingName = null
                        }
                    }
                )
            }
        }
    }
    val colors = MaterialTheme.colorScheme
    val defaults = ThemePreferences()

    Hero("App Theme", "Make it yours", "Choose your appearance, palette and background.")
    Panel {
        Section("Live Preview")
        BackgroundFrame(preferences, Modifier.fillMaxWidth().clip(RoundedCornerShape(19.dp)), preview = true) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("RailExpert", color = colors.onBackground, style = MaterialTheme.typography.titleLarge)
                Text("Sample journey", color = colors.onBackground, style = MaterialTheme.typography.bodyMedium)
                Surface(shape = CircleShape, color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
                    Text("Bhubaneswar → Khurda Road", Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium)
                }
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
        val hasImport = remember(context, preferences.importedVersion) { hasImportedBackground(context) }
        val activeArtwork = preferences.artwork.takeUnless { it == BackgroundArtwork.IMPORTED && !hasImport }
            ?: BackgroundArtwork.THEME
        OptionDropdown(
            label = "Background Image",
            options = BackgroundArtwork.entries.filter { it != BackgroundArtwork.IMPORTED || hasImport },
            current = activeArtwork,
            labelFor = BackgroundArtwork::label,
            select = { changeTheme(preferences.copy(artwork = it)) }
        )
        if (activeArtwork == BackgroundArtwork.THEME) {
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
        }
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
        if (preferences.motion == BackgroundMotion.ANIMATED && preferences.design == BackgroundDesign.NONE &&
            activeArtwork == BackgroundArtwork.THEME) {
            Text("Choose a background design to see motion.", style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant)
        }
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("JPEG, PNG, GIF or WebP · Up to 20 MB", style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant)
        importError?.let { Text(it, color = colors.error, style = MaterialTheme.typography.bodySmall) }
        Column(Modifier.width(IntrinsicSize.Max), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val actionSize = Modifier.fillMaxWidth().heightIn(min = 48.dp)
            Button(
                onClick = { importImage.launch(arrayOf("image/jpeg", "image/png", "image/gif", "image/webp")) },
                modifier = actionSize,
                enabled = !importing,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1859AA), contentColor = Color.White)
            ) {
                SearchIcon(SearchGlyph.IMPORT)
                Spacer(Modifier.width(7.dp))
                Text(if (importing) "Importing background…" else "Import background")
            }
            OutlinedButton(
                onClick = { showReset = true },
                modifier = actionSize,
                contentPadding = ButtonDefaults.ContentPadding,
                colors = ButtonDefaults.outlinedButtonColors(containerColor = colors.errorContainer, contentColor = colors.onErrorContainer),
                border = BorderStroke(1.dp, colors.error)
            ) {
                SearchIcon(SearchGlyph.RESET)
                Spacer(Modifier.width(7.dp))
                Text("Reset to Default")
            }
        }
    }

    if (showBatteryWarning) {
        AlertDialog(
            onDismissRequest = { showBatteryWarning = false },
            icon = { SearchIcon(SearchGlyph.WARNING) },
            title = { Text("Enable moving backgrounds?") },
            text = { Text("Continuous background motion may use more battery. You can switch back to Static anytime.") },
            confirmButton = {
                TextButton(onClick = {
                    changeTheme(preferences.copy(motion = BackgroundMotion.ANIMATED))
                    showBatteryWarning = false
                }) { Text("Enable motion") }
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
                    Text("Background image · ${defaults.artwork.label}")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        changeTheme(defaults.copy(importedVersion = preferences.importedVersion))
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
private fun ImportThemeDialog(
    file: File,
    current: ThemePreferences,
    recommendedAppearance: ThemeAppearance,
    recommendedPalette: ThemePalette,
    cancel: () -> Unit,
    apply: (ThemeAppearance, ThemePalette) -> Unit
) {
    var appearance by rememberSaveable { mutableStateOf(recommendedAppearance) }
    var palette by rememberSaveable { mutableStateOf(recommendedPalette) }
    val preview = current.copy(appearance = appearance, palette = palette, artwork = BackgroundArtwork.IMPORTED)
    AlertDialog(
        onDismissRequest = cancel,
        title = { Text("Import background") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Recommended · ${recommendedAppearance.label} · ${recommendedPalette.label}")
                RailExpertTheme(
                    darkTheme = if (appearance == ThemeAppearance.SYSTEM) isSystemInDarkTheme() else appearance.dark,
                    preferences = preview
                ) {
                    val colors = MaterialTheme.colorScheme
                    BackgroundFrame(preview, Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)),
                        preview = true, stagedFile = file) {
                        Column(Modifier.fillMaxWidth().heightIn(min = 116.dp).padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("RailExpert", color = colors.onBackground, style = MaterialTheme.typography.titleLarge)
                            Surface(shape = CircleShape, color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
                                Text("Sample journey", Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                            }
                        }
                    }
                }
                OptionDropdown("Appearance", ThemeAppearance.entries, appearance, ThemeAppearance::label,
                    select = { appearance = it })
                OptionDropdown("Color Palette", ThemePalette.entries, palette, ThemePalette::label,
                    select = { palette = it }, leadingIcon = { PaletteSwatch(it.color) })
                Button({ apply(recommendedAppearance, recommendedPalette) }, Modifier.fillMaxWidth()) {
                    Text("Import with recommended theme")
                }
                OutlinedButton({ apply(appearance, palette) }, Modifier.fillMaxWidth()) {
                    Text("Import with custom theme")
                }
            }
        },
        confirmButton = { TextButton(cancel) { Text("Cancel import") } }
    )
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
