package com.xc3fff0e.xmanager.core.designsystem

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.xc3fff0e.xmanager.data.settings.Accent
import com.xc3fff0e.xmanager.data.settings.ThemeMode

/** Dark graphite scheme, accented by [palette]. Cards sit one step above the page. */
private fun darkScheme(palette: AccentPalette): ColorScheme = darkColorScheme(
    primary = palette.primary,
    onPrimary = XManagerColors.Graphite950,
    primaryContainer = palette.containerDark,
    onPrimaryContainer = palette.bright,
    secondary = palette.bright,
    onSecondary = XManagerColors.Graphite950,
    // The nav-bar pill reads secondaryContainer.
    secondaryContainer = palette.containerDark,
    onSecondaryContainer = palette.bright,
    tertiary = palette.bright,
    onTertiary = XManagerColors.Graphite950,
    tertiaryContainer = palette.containerDark,
    onTertiaryContainer = palette.bright,
    background = XManagerColors.Graphite950,
    onBackground = XManagerColors.Graphite200,
    surface = XManagerColors.Graphite900,
    onSurface = XManagerColors.Graphite200,
    surfaceVariant = XManagerColors.Graphite800,
    onSurfaceVariant = XManagerColors.Graphite500,
    surfaceContainerLowest = XManagerColors.Graphite950,
    surfaceContainerLow = XManagerColors.Graphite950,
    surfaceContainer = XManagerColors.Graphite900,
    surfaceContainerHigh = XManagerColors.Graphite800,
    surfaceContainerHighest = XManagerColors.Graphite700,
    surfaceDim = XManagerColors.Graphite950,
    surfaceBright = XManagerColors.Graphite800,
    surfaceTint = palette.primary,
    inverseSurface = XManagerColors.Graphite200,
    inverseOnSurface = XManagerColors.Graphite950,
    inversePrimary = palette.dim,
    outline = XManagerColors.Graphite700,
    outlineVariant = XManagerColors.Graphite800,
    error = XManagerColors.Error,
    onError = XManagerColors.PaperElevated,
)

/** Light scheme: cards are pure white over a slightly darker paper page. */
private fun lightScheme(palette: AccentPalette): ColorScheme = lightColorScheme(
    primary = palette.dim,
    onPrimary = XManagerColors.PaperElevated,
    primaryContainer = palette.containerLight,
    onPrimaryContainer = palette.dim,
    secondary = palette.dim,
    onSecondary = XManagerColors.PaperElevated,
    secondaryContainer = palette.containerLight,
    onSecondaryContainer = palette.dim,
    tertiary = palette.dim,
    onTertiary = XManagerColors.PaperElevated,
    tertiaryContainer = palette.containerLight,
    onTertiaryContainer = palette.dim,
    background = XManagerColors.PaperBackground,
    onBackground = XManagerColors.Ink,
    surface = XManagerColors.PaperElevated,
    onSurface = XManagerColors.Ink,
    surfaceVariant = XManagerColors.Paper,
    onSurfaceVariant = XManagerColors.InkMuted,
    surfaceContainerLowest = XManagerColors.PaperElevated,
    surfaceContainerLow = XManagerColors.Paper,
    surfaceContainer = XManagerColors.PaperElevated,
    surfaceContainerHigh = XManagerColors.PaperElevated,
    surfaceContainerHighest = XManagerColors.Paper,
    surfaceDim = XManagerColors.PaperBackground,
    surfaceBright = XManagerColors.PaperElevated,
    surfaceTint = palette.dim,
    inverseSurface = XManagerColors.Ink,
    inverseOnSurface = XManagerColors.Paper,
    inversePrimary = palette.bright,
    outline = XManagerColors.InkMuted,
    outlineVariant = XManagerColors.Paper,
    error = XManagerColors.Error,
    onError = XManagerColors.PaperElevated,
)

/**
 * AMOLED keeps the page true black but lifts cards to graphite, so they stay
 * visible instead of melting into the background.
 */
private fun amoledScheme(palette: AccentPalette): ColorScheme = darkScheme(palette).copy(
    background = XManagerColors.Amoled,
    surface = XManagerColors.Graphite900,
    surfaceVariant = XManagerColors.Graphite800,
    surfaceContainerLowest = XManagerColors.Amoled,
    surfaceContainerLow = XManagerColors.Graphite900,
    surfaceContainer = XManagerColors.Graphite900,
    surfaceContainerHigh = XManagerColors.Graphite800,
    surfaceContainerHighest = XManagerColors.Graphite700,
    surfaceDim = XManagerColors.Amoled,
    surfaceBright = XManagerColors.Graphite800,
)

/**
 * @param themeMode System / Light / Dark / AMOLED.
 * @param accent the accent colour picked in Settings.
 * @param dynamicColor Android 12+ Material You. Only honoured while the accent
 *   is the default Emerald, and only its accent roles are borrowed so our
 *   graphite surfaces survive.
 */
@Composable
fun XManagerTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    accent: Accent = Accent.EMERALD,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
    val palette = accent.palette
    val base = when {
        themeMode == ThemeMode.AMOLED -> amoledScheme(palette)
        darkTheme -> darkScheme(palette)
        else -> lightScheme(palette)
    }
    val useDynamic = dynamicColor &&
        accent == Accent.EMERALD &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val colorScheme = if (useDynamic) {
        val dynamic = if (darkTheme) {
            dynamicDarkColorScheme(context)
        } else {
            dynamicLightColorScheme(context)
        }
        base.copy(
            primary = dynamic.primary,
            onPrimary = dynamic.onPrimary,
            primaryContainer = dynamic.primaryContainer,
            onPrimaryContainer = dynamic.onPrimaryContainer,
            secondary = dynamic.secondary,
            onSecondary = dynamic.onSecondary,
            secondaryContainer = dynamic.secondaryContainer,
            onSecondaryContainer = dynamic.onSecondaryContainer,
            tertiary = dynamic.tertiary,
            onTertiary = dynamic.onTertiary,
            tertiaryContainer = dynamic.tertiaryContainer,
            onTertiaryContainer = dynamic.onTertiaryContainer,
            surfaceTint = dynamic.primary,
            inversePrimary = dynamic.inversePrimary,
        )
    } else {
        base
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = XManagerTypography,
        content = content,
    )
}
