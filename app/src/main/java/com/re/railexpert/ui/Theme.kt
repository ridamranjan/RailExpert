package com.re.railexpert.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

private val LightColors = lightColorScheme(
    primary = Color(0xFF195C47),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD9EEE2),
    onPrimaryContainer = Color(0xFF154634),
    secondaryContainer = Color(0xFFD9EEE2),
    onSecondaryContainer = Color(0xFF154634),
    background = Color(0xFFF3F4ED),
    onBackground = Color(0xFF152A22),
    surface = Color(0xFFFFFEFA),
    onSurface = Color(0xFF152A22),
    surfaceVariant = Color(0xFFE6EBE3),
    onSurfaceVariant = Color(0xFF42574B),
    outline = Color(0xFF718376),
    outlineVariant = Color(0xFFD9E1D7)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF9DD6B9),
    onPrimary = Color(0xFF103D2D),
    primaryContainer = Color(0xFF294F40),
    onPrimaryContainer = Color(0xFFD6F3E1),
    secondaryContainer = Color(0xFF294F40),
    onSecondaryContainer = Color(0xFFD6F3E1),
    background = Color(0xFF121C17),
    onBackground = Color(0xFFE5EEE7),
    surface = Color(0xFF1C2A23),
    onSurface = Color(0xFFE5EEE7),
    surfaceVariant = Color(0xFF24362D),
    onSurfaceVariant = Color(0xFFB7C9BC),
    outline = Color(0xFF899E90),
    outlineVariant = Color(0xFF405448)
)

@Composable
internal fun RailExpertTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    preferences: ThemePreferences = ThemePreferences(),
    content: @Composable () -> Unit
) {
    val scheme = remember(darkTheme, preferences.appearance, preferences.palette) {
        railColorScheme(darkTheme, preferences.appearance, preferences.palette)
    }
    MaterialTheme(colorScheme = scheme, typography = Typography, content = content)
}

private fun railColorScheme(darkTheme: Boolean, appearance: ThemeAppearance, palette: ThemePalette): ColorScheme {
    val base = if (darkTheme) DarkColors else LightColors
    val colors = when (appearance) {
        ThemeAppearance.AMOLED -> base.copy(background = Color.Black, surface = Color(0xFF101411))
        ThemeAppearance.SOFT_LIGHT -> base.copy(background = Color(0xFFF3ECE1), surface = Color(0xFFFFFAF2))
        ThemeAppearance.SOFT_DARK -> base.copy(background = Color(0xFF28282D), surface = Color(0xFF323238))
        ThemeAppearance.CONTRAST_LIGHT -> base.copy(
            background = Color.White, surface = Color.White, onBackground = Color.Black,
            onSurface = Color.Black, onSurfaceVariant = Color.Black, outline = Color.Black, outlineVariant = Color(0xFF707070)
        )
        ThemeAppearance.CONTRAST_DARK -> base.copy(
            background = Color(0xFF101012), surface = Color(0xFF18181A), onBackground = Color.White,
            onSurface = Color.White, onSurfaceVariant = Color.White, outline = Color.White, outlineVariant = Color(0xFF909090)
        )
        ThemeAppearance.PAPER -> base.copy(
            background = Color(0xFFF7F0E4), surface = Color(0xFFFFFBF4),
            onBackground = Color(0xFF32261B), onSurface = Color(0xFF32261B),
            surfaceVariant = Color(0xFFECE0CF), onSurfaceVariant = Color(0xFF5F4D3C),
            outline = Color(0xFF88715D), outlineVariant = Color(0xFFD8C7B4)
        )
        ThemeAppearance.GLACIER -> base.copy(
            background = Color(0xFFE7F3FC), surface = Color(0xFFF6FBFF),
            onBackground = Color(0xFF142D43), onSurface = Color(0xFF142D43),
            surfaceVariant = Color(0xFFD5E7F5), onSurfaceVariant = Color(0xFF36556D),
            outline = Color(0xFF627E94), outlineVariant = Color(0xFFB9CFE0)
        )
        ThemeAppearance.GRAPHITE -> base.copy(
            background = Color(0xFF1B1D20), surface = Color(0xFF272A2E),
            onBackground = Color(0xFFF0F1F3), onSurface = Color(0xFFF0F1F3),
            surfaceVariant = Color(0xFF32363C), onSurfaceVariant = Color(0xFFC6CAD1),
            outline = Color(0xFF9BA2AB), outlineVariant = Color(0xFF4D535C)
        )
        ThemeAppearance.TWILIGHT -> base.copy(
            background = Color(0xFF17162B), surface = Color(0xFF24233D),
            onBackground = Color(0xFFF2ECFF), onSurface = Color(0xFFF2ECFF),
            surfaceVariant = Color(0xFF312E4D), onSurfaceVariant = Color(0xFFD3C9EE),
            outline = Color(0xFFA69BC4), outlineVariant = Color(0xFF51496C)
        )
        ThemeAppearance.PORCELAIN -> base.copy(
            background = Color(0xFFEDF0F3), surface = Color(0xFFFFFFFF),
            onBackground = Color(0xFF202B38), onSurface = Color(0xFF202B38),
            surfaceVariant = Color(0xFFDFE5EB), onSurfaceVariant = Color(0xFF485768),
            outline = Color(0xFF748291), outlineVariant = Color(0xFFCDD7E1)
        )
        ThemeAppearance.SAND -> base.copy(
            background = Color(0xFFF5E6CC), surface = Color(0xFFFFF6E7),
            onBackground = Color(0xFF38291C), onSurface = Color(0xFF38291C),
            surfaceVariant = Color(0xFFEAD7BA), onSurfaceVariant = Color(0xFF66533B),
            outline = Color(0xFF8C7356), outlineVariant = Color(0xFFD5C0A4)
        )
        ThemeAppearance.MEADOW -> base.copy(
            background = Color(0xFFE9F4E5), surface = Color(0xFFF6FCF3),
            onBackground = Color(0xFF203822), onSurface = Color(0xFF203822),
            surfaceVariant = Color(0xFFDCEBD7), onSurfaceVariant = Color(0xFF48624B),
            outline = Color(0xFF67816B), outlineVariant = Color(0xFFBDD1BB)
        )
        ThemeAppearance.BLOSSOM -> base.copy(
            background = Color(0xFFF8E9F1), surface = Color(0xFFFFF7FB),
            onBackground = Color(0xFF432437), onSurface = Color(0xFF432437),
            surfaceVariant = Color(0xFFF1DCE8), onSurfaceVariant = Color(0xFF6D465E),
            outline = Color(0xFF966F86), outlineVariant = Color(0xFFDDC2D0)
        )
        ThemeAppearance.INK -> base.copy(
            background = Color(0xFF0C1220), surface = Color(0xFF151F33),
            onBackground = Color(0xFFE1EAFE), onSurface = Color(0xFFE1EAFE),
            surfaceVariant = Color(0xFF202C43), onSurfaceVariant = Color(0xFFB9C8E5),
            outline = Color(0xFF899AB8), outlineVariant = Color(0xFF3F4E66)
        )
        ThemeAppearance.ESPRESSO -> base.copy(
            background = Color(0xFF251B17), surface = Color(0xFF352722),
            onBackground = Color(0xFFFAE9DC), onSurface = Color(0xFFFAE9DC),
            surfaceVariant = Color(0xFF44342C), onSurfaceVariant = Color(0xFFD8BFB1),
            outline = Color(0xFFAE8A79), outlineVariant = Color(0xFF614840)
        )
        ThemeAppearance.DEEP_SEA -> base.copy(
            background = Color(0xFF0E292E), surface = Color(0xFF17383D),
            onBackground = Color(0xFFDDF5F4), onSurface = Color(0xFFDDF5F4),
            surfaceVariant = Color(0xFF23484E), onSurfaceVariant = Color(0xFFACCFD0),
            outline = Color(0xFF80AEB1), outlineVariant = Color(0xFF41696D)
        )
        ThemeAppearance.PLUM_NIGHT -> base.copy(
            background = Color(0xFF2B192B), surface = Color(0xFF3D2740),
            onBackground = Color(0xFFFCEBFA), onSurface = Color(0xFFFCEBFA),
            surfaceVariant = Color(0xFF4A3450), onSurfaceVariant = Color(0xFFDAC1DA),
            outline = Color(0xFFA987AC), outlineVariant = Color(0xFF64486A)
        )
        else -> base
    }
    val forest = palette == ThemePalette.FOREST
    val primary = when {
        forest -> colors.primary
        darkTheme -> lerp(palette.color, Color.White, .55f)
        else -> lerp(palette.color, Color.Black, .48f)
    }
    val onPrimary = when {
        forest -> colors.onPrimary
        darkTheme -> Color.Black
        else -> Color.White
    }
    val container = if (forest) colors.primaryContainer
        else lerp(colors.background, palette.color, if (darkTheme) .32f else .19f)
    val onContainer = if (forest) colors.onPrimaryContainer else colors.onBackground
    val surfaceTint = lerp(colors.surface, primary, if (darkTheme) .45f else .32f)
    return colors.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = container,
        onPrimaryContainer = onContainer,
        secondary = primary,
        onSecondary = onPrimary,
        secondaryContainer = container,
        onSecondaryContainer = onContainer,
        surfaceTint = primary,
        surfaceVariant = lerp(colors.surfaceVariant, surfaceTint, .54f),
        surfaceContainerLowest = colors.background,
        surfaceContainerLow = lerp(colors.surface, surfaceTint, .18f),
        surfaceContainer = lerp(colors.surface, surfaceTint, .32f),
        surfaceContainerHigh = lerp(colors.surface, surfaceTint, .46f),
        surfaceContainerHighest = lerp(colors.surface, surfaceTint, .62f)
    )
}

internal fun Modifier.appBackground(
    style: ThemeBackground,
    colors: ColorScheme,
    design: BackgroundDesign = BackgroundDesign.NONE,
    preview: Boolean = false,
    drift: (() -> Offset)? = null
): Modifier {
    val background = colors.background
    val tint = lerp(background, colors.primary, .18f)
    val fill = when (style) {
        ThemeBackground.SOLID -> background(background)
        ThemeBackground.GRADIENT -> background(Brush.verticalGradient(listOf(background, tint)))
        ThemeBackground.SIDE_FADE -> background(Brush.horizontalGradient(listOf(tint, background)))
        ThemeBackground.DIAGONAL -> background(Brush.linearGradient(listOf(background, tint)))
        ThemeBackground.DUSK -> background(Brush.verticalGradient(
            0f to tint, .29f to background, .62f to background, 1f to tint
        ))
        ThemeBackground.SPLIT -> background(Brush.horizontalGradient(
            0f to background, .47f to background, .53f to tint, 1f to tint
        ))
        ThemeBackground.HALO, ThemeBackground.EDGE_GLOW -> drawWithCache {
            val centered = style == ThemeBackground.HALO
            val brush = Brush.radialGradient(
                listOf(tint, background),
                center = if (centered) Offset(size.width / 2, size.height / 2) else Offset(size.width, size.height * .18f),
                radius = (maxOf(size.width, size.height) * if (centered) .62f else .73f).coerceAtLeast(1f)
            )
            onDrawBehind { drawRect(brush) }
        }
    }
    return fill.backgroundDesign(design, colors.primary, preview, drift)
}
