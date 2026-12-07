package com.re.railexpert.ui

import android.content.SharedPreferences
import androidx.compose.ui.graphics.Color

internal enum class ThemeAppearance(val label: String, val dark: Boolean = false) {
    SYSTEM("System"), LIGHT("Light"), DARK("Dark", true), AMOLED("AMOLED", true),
    SOFT_LIGHT("Soft Light"), SOFT_DARK("Soft Dark", true),
    CONTRAST_LIGHT("High Contrast Light"), CONTRAST_DARK("High Contrast Dark", true),
    PAPER("Paper"), GLACIER("Glacier"), GRAPHITE("Graphite", true), TWILIGHT("Twilight", true),
    PORCELAIN("Porcelain"), SAND("Sand"), MEADOW("Meadow"), BLOSSOM("Blossom"),
    INK("Ink", true), ESPRESSO("Espresso", true), DEEP_SEA("Deep Sea", true), PLUM_NIGHT("Plum Night", true)
}

internal enum class ThemePalette(val label: String, val color: Color) {
    OCEAN("Ocean", Color(0xFF448BC4)), FOREST("Forest", Color(0xFF458768)),
    SUNSET("Sunset", Color(0xFFD67256)), MIDNIGHT("Midnight", Color(0xFF8375C9)),
    ROSE("Rose", Color(0xFFC56C92)), LAGOON("Lagoon", Color(0xFF259C9B)),
    AMBER("Amber", Color(0xFFCC8B30)), SLATE("Slate", Color(0xFF6D879F)),
    CORAL("Coral", Color(0xFFED6B7E)), IRIS("Iris", Color(0xFF9C6CDC)),
    JADE("Jade", Color(0xFF30B77F)), COBALT("Cobalt", Color(0xFF416CD7)),
    MARIGOLD("Marigold", Color(0xFFF5BB35)), SAPPHIRE("Sapphire", Color(0xFF3760A6)),
    PEONY("Peony", Color(0xFFE24AA2)), COPPER("Copper", Color(0xFFAD6846)),
    MOSS("Moss", Color(0xFF869643)), AQUAMARINE("Aquamarine", Color(0xFF55C7C2)),
    CRANBERRY("Cranberry", Color(0xFFA93C58)), WISTERIA("Wisteria", Color(0xFFB398E2)),
    PERSIMMON("Persimmon", Color(0xFFE77A2F)), SPRUCE("Spruce", Color(0xFF277D70)),
    CERULEAN("Cerulean", Color(0xFF28A4DB)), STONE("Stone", Color(0xFF948979))
}

internal enum class ThemeBackground(val label: String) {
    SOLID("Simplified"), GRADIENT("Gradient"), SIDE_FADE("Side Fade"), DIAGONAL("Diagonal Wash"),
    HALO("Halo"), EDGE_GLOW("Edge Glow"), DUSK("Dusk Bands"), SPLIT("Soft Split")
}

internal enum class BackgroundDesign(val label: String) {
    NONE("None"), ROUTE("Route Sweep"), WAVES("Waves"), RINGS("Orbit"), TRACKS("Parallel Rails"),
    CONTOURS("Contours"), CHEVRONS("Chevrons"), DOTS("Dot Matrix"), GRID("Station Grid"),
    HORIZON("Horizon"), RAYS("Sunburst"), DIAMONDS("Diamonds"), SIGNAL("Signal Pulse"),
    HERRINGBONE("Herringbone"), CROSSHATCH("Crosshatch"), HONEYCOMB("Honeycomb"), BRICK("Brickwork"),
    PINSTRIPE("Pinstripe"), TICKS("Timetable Marks"), CIRCUIT("Circuit Paths"), CONSTELLATION("Constellation"),
    FAN("Fan Arcs"), EDDIES("Eddies"), SCALLOPS("Scallops"), INTERCHANGE("Interchange"),
    SWITCHBACK("Switchback"), BRIDGES("Bridges"), TUNNELS("Tunnels"), STEPS("Staircase"),
    RIPPLES("Ripple Rings"), LOOPS("Loops"), BRAID("Braid"), MOSAIC("Mosaic")
}

internal enum class BackgroundMotion(val label: String) { STATIC("Static"), ANIMATED("Moving") }

internal enum class BackgroundArtwork(val label: String) {
    THEME("Theme design"), COAST("Coastal Sunrise"), HIGHLANDS("Hill Country"),
    NIGHT("Night Express"), IMPORTED("Imported image")
}

internal data class ThemePreferences(
    val appearance: ThemeAppearance = ThemeAppearance.SYSTEM,
    val palette: ThemePalette = ThemePalette.OCEAN,
    val background: ThemeBackground = ThemeBackground.SOLID,
    val design: BackgroundDesign = BackgroundDesign.NONE,
    val motion: BackgroundMotion = BackgroundMotion.STATIC,
    val artwork: BackgroundArtwork = BackgroundArtwork.THEME,
    val importedVersion: String? = null
) {
    fun save(preferences: SharedPreferences) {
        preferences.edit()
            .putString("appearance", appearance.name)
            .putString("theme_palette", palette.name)
            .putString("theme_background", background.name)
            .putString("theme_background_design", design.name)
            .putString("theme_background_motion", motion.name)
            .putString("theme_background_artwork", artwork.name)
            .putString("theme_background_import", importedVersion)
            .apply()
    }

    companion object {
        fun load(preferences: SharedPreferences) = ThemePreferences(
            ThemeAppearance.entries.find { it.name == preferences.getString("appearance", null) } ?: ThemeAppearance.SYSTEM,
            ThemePalette.entries.find { it.name == preferences.getString("theme_palette", null) } ?: ThemePalette.OCEAN,
            ThemeBackground.entries.find { it.name == preferences.getString("theme_background", null) } ?: ThemeBackground.SOLID,
            BackgroundDesign.entries.find { it.name == preferences.getString("theme_background_design", null) }
                ?: BackgroundDesign.NONE,
            BackgroundMotion.entries.find { it.name == preferences.getString("theme_background_motion", null) }
                ?: BackgroundMotion.STATIC,
            BackgroundArtwork.entries.find { it.name == preferences.getString("theme_background_artwork", null) }
                ?: BackgroundArtwork.THEME,
            preferences.getString("theme_background_import", null)
        )
    }
}
