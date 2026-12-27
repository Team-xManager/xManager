package com.xc3fff0e.xmanager.core.designsystem

import androidx.compose.ui.graphics.Color
import com.xc3fff0e.xmanager.data.settings.Accent

/**
 * xManager brand palette. Emerald seed kept from the logo, graphite neutrals
 * for the dark theme, true black reserved for AMOLED mode.
 */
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

    /** Light-theme page colour: a touch darker than a card, so cards show. */
    val PaperBackground = Color(0xFFE9EFED)
    val PaperElevated = Color(0xFFFFFFFF)
    val Ink = Color(0xFF11161C)
    val InkMuted = Color(0xFF475467)
    val Error = Color(0xFFEF4444)

    /** Tag pills: recent is warm amber, older is the muted graphite grey. */
    val Amber = Color(0xFFF59E0B)
    val AmberContainerDark = Color(0xFF3A2A0C)
    val OlderContainerDark = Color(0xFF232B35)
}

/** The accent colours Settings offers. EMERALD is the brand default. */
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
        Accent.AMBER -> AccentPalette(
            primary = Color(0xFFF59E0B),
            bright = Color(0xFFFBBF24),
            dim = Color(0xFFB45309),
            containerDark = Color(0xFF3A2A0C),
            containerLight = Color(0xFFFEF3C7),
        )
        Accent.RED -> AccentPalette(
            primary = Color(0xFFEF4444),
            bright = Color(0xFFF87171),
            dim = Color(0xFFB91C1C),
            containerDark = Color(0xFF3B1414),
            containerLight = Color(0xFFFEE2E2),
        )
        Accent.CYAN -> AccentPalette(
            primary = Color(0xFF06B6D4),
            bright = Color(0xFF22D3EE),
            dim = Color(0xFF0E7490),
            containerDark = Color(0xFF0F2F38),
            containerLight = Color(0xFFCFFAFE),
        )
    }
