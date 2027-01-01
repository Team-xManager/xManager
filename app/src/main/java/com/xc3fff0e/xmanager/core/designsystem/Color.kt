package com.xc3fff0e.xmanager.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.xc3fff0e.xmanager.data.settings.Accent
import kotlin.math.max
import kotlin.math.min

object XManagerColors {
    val Emerald = Color(0xFF10B981)
    val EmeraldBright = Color(0xFF34D399)
    val EmeraldDim = Color(0xFF047857)
    val EmeraldContainerDark = Color(0xFF123A2C)
    val EmeraldContainerLight = Color(0xFFD1FAE5)

    val Graphite950 = Color(0xFF0E1116)
    val Graphite900 = Color(0xFF151A21)
    val Graphite800 = Color(0xFF1E252E)
    val Graphite700 = Color(0xFF2A323D)
    val Graphite500 = Color(0xFF5A6675)
    val Graphite200 = Color(0xFFCBD5E1)

    val Amoled = Color(0xFF000000)
    val Paper = Color(0xFFF7FAF9)

    val PaperBackground = Color(0xFFE9EFED)
    val PaperElevated = Color(0xFFFFFFFF)
    val Ink = Color(0xFF11161C)
    val InkMuted = Color(0xFF475467)
    val Error = Color(0xFFEF4444)

    val Amber = Color(0xFFF59E0B)
    val AmberContainerDark = Color(0xFF3A2A0C)
    val OlderContainerDark = Color(0xFF232B35)
}

class AccentPalette(
    val primary: Color,
    val bright: Color,
    val dim: Color,
    val containerDark: Color,
    val containerLight: Color,
)

val Accent.palette: AccentPalette
    get() = when (this) {
        Accent.EMERALD -> AccentPalette(
            primary = Color(0xFF10B981),
            bright = Color(0xFF34D399),
            dim = Color(0xFF047857),
            containerDark = Color(0xFF123A2C),
            containerLight = Color(0xFFD1FAE5),
        )
        Accent.BLUE -> AccentPalette(
            primary = Color(0xFF3B82F6),
            bright = Color(0xFF60A5FA),
            dim = Color(0xFF1D4ED8),
            containerDark = Color(0xFF14294A),
            containerLight = Color(0xFFDBEAFE),
        )
        Accent.VIOLET -> AccentPalette(
            primary = Color(0xFF8B5CF6),
            bright = Color(0xFFA78BFA),
            dim = Color(0xFF6D28D9),
            containerDark = Color(0xFF241A45),
            containerLight = Color(0xFFEDE9FE),
        )
        Accent.PINK -> AccentPalette(
            primary = Color(0xFFEC4899),
            bright = Color(0xFFF472B6),
            dim = Color(0xFFBE185D),
            containerDark = Color(0xFF3D1529),
            containerLight = Color(0xFFFCE7F3),
        )
        Accent.ORANGE -> AccentPalette(
            primary = Color(0xFFF97316),
            bright = Color(0xFFFB923C),
            dim = Color(0xFFC2410C),
            containerDark = Color(0xFF3A2110),
            containerLight = Color(0xFFFFEDD5),
        )
        Accent.CUSTOM -> Accent.EMERALD.palette
    }

fun accentPalette(accent: Accent, custom: Color): AccentPalette =
    if (accent == Accent.CUSTOM) customPalette(custom) else accent.palette

fun customPalette(base: Color): AccentPalette {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(base.toArgb(), hsv)
    val hue = hsv[0]
    val sat = hsv[1]
    val value = hsv[2]
    val primary = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value)))
    val bright = Color(
        android.graphics.Color.HSVToColor(
            floatArrayOf(hue, sat * 0.85f, min(1f, value + 0.12f)),
        ),
    )
    val dim = Color(
        android.graphics.Color.HSVToColor(
            floatArrayOf(hue, min(1f, sat * 1.05f), max(0.2f, value * 0.74f)),
        ),
    )
    return AccentPalette(
        primary = primary,
        bright = bright,
        dim = dim,
        containerDark = blend(primary, XManagerColors.Graphite950, 0.22f),
        containerLight = blend(primary, XManagerColors.PaperElevated, 0.16f),
    )
}

private fun blend(over: Color, under: Color, amount: Float): Color = Color(
    red = under.red + (over.red - under.red) * amount,
    green = under.green + (over.green - under.green) * amount,
    blue = under.blue + (over.blue - under.blue) * amount,
)
