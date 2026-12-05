package org.forescoop.ventus.ui.theme

import androidx.compose.material3.ExperimentalMaterial3Api
import android.content.pm.PackageManager
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.RippleConfiguration
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

@Immutable
data class VentusColors(
    val accent: Color,
    val background: Color,
    val card: Color,
    val secondaryCard: Color,
    val primaryText: Color,
    val secondaryText: Color,
    val separator: Color,
    val bannerTint: Color,
    val isDark: Boolean
)

val LocalVentusColors = staticCompositionLocalOf {
    ventusColors(VentusPalette.System, dark = false)
}

fun ventusColors(palette: VentusPalette, dark: Boolean): VentusColors {
    val accent = palette.accent(dark)
    return VentusColors(
        accent = accent,
        background = palette.background(dark),
        card = if (dark) CardBackgroundDark else CardBackgroundLight,
        secondaryCard = if (dark) SecondaryCardDark else SecondaryCardLight,
        primaryText = palette.primaryText(dark),
        secondaryText = if (dark) SecondaryLabelDark else SecondaryLabelLight,
        separator = if (dark) SeparatorDark else SeparatorLight,
        bannerTint = accent.copy(alpha = if (dark) 0.22f else 0.12f),
        isDark = dark
    )
}

private fun fontFamily(palette: VentusPalette): FontFamily = when (palette) {
    VentusPalette.Forest, VentusPalette.Lavender -> FontFamily.Serif
    VentusPalette.Sunset -> FontFamily.Monospace
    else -> FontFamily.Default
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun VentusTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    palette: VentusPalette = VentusPalette.System,
    content: @Composable () -> Unit
) {
    val colors = ventusColors(palette, darkTheme)
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = colors.accent,
            onPrimary = Color.White,
            primaryContainer = colors.bannerTint,
            onPrimaryContainer = colors.primaryText,
            secondary = colors.secondaryText,
            tertiary = SystemCyan,
            background = colors.background,
            onBackground = colors.primaryText,
            surface = colors.card,
            onSurface = colors.primaryText,
            surfaceVariant = colors.secondaryCard,
            onSurfaceVariant = colors.secondaryText,
            outline = colors.separator,
            outlineVariant = colors.separator,
            error = SystemRed,
            surfaceContainerLowest = colors.card,
            surfaceContainerLow = colors.card,
            surfaceContainer = colors.card,
            surfaceContainerHigh = colors.card,
            surfaceContainerHighest = colors.secondaryCard,
            surfaceBright = colors.card,
            surfaceDim = colors.background
        )
    } else {
        lightColorScheme(
            primary = colors.accent,
            onPrimary = Color.White,
            primaryContainer = colors.bannerTint,
            onPrimaryContainer = colors.primaryText,
            secondary = colors.secondaryText,
            tertiary = SystemCyan,
            background = colors.background,
            onBackground = colors.primaryText,
            surface = colors.card,
            onSurface = colors.primaryText,
            surfaceVariant = colors.secondaryCard,
            onSurfaceVariant = colors.secondaryText,
            outline = colors.separator,
            outlineVariant = colors.separator,
            error = SystemRed,
            surfaceContainerLowest = colors.card,
            surfaceContainerLow = colors.card,
            surfaceContainer = colors.card,
            surfaceContainerHigh = colors.card,
            surfaceContainerHighest = colors.secondaryCard,
            surfaceBright = colors.card,
            surfaceDim = colors.background
        )
    }
    val context = LocalContext.current
    val isTelevision = remember(context) { context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK) }
    CompositionLocalProvider(LocalVentusColors provides colors) {
        MaterialTheme(
            colorScheme = scheme,
            typography = ventusTypography(fontFamily(palette)),
            shapes = Shapes(
                extraSmall = RoundedCornerShape(6.dp),
                small = RoundedCornerShape(10.dp),
                medium = RoundedCornerShape(16.dp),
                large = RoundedCornerShape(20.dp),
                extraLarge = RoundedCornerShape(28.dp)
            ),
            content = {
                if (isTelevision) {
                    CompositionLocalProvider(
                        LocalRippleConfiguration provides RippleConfiguration(
                            color = colors.accent,
                            rippleAlpha = RippleAlpha(
                                draggedAlpha = 0.16f,
                                focusedAlpha = 0.45f,
                                hoveredAlpha = 0.12f,
                                pressedAlpha = 0.3f
                            )
                        ),
                        content = content
                    )
                } else {
                    content()
                }
            }
        )
    }
}
