package com.example.ui.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import kotlin.math.pow

data class JourneyColors(val success: Color, val warning: Color, val bronze: Color, val silver: Color, val gold: Color, val nova: Color, val glow: Color) {
    companion object {
        val dark = JourneyColors(Color(0xFF5CF2B0), Color(0xFFFFD166), Color(0xFFE4A66B), Color(0xFFC8D5E8), Color(0xFFFFD166), Color(0xFFFF7EB6), Color(0xFFFF8A3D))
        val light = JourneyColors(Color(0xFF047857), Color(0xFF8A5900), Color(0xFF854619), Color(0xFF526076), Color(0xFF806100), Color(0xFF9B277A), Color(0xFFC2410C))
    }
}

val LocalJourneyColors = staticCompositionLocalOf { JourneyColors.light }

object JourneyContrast {
    fun ratio(foreground: Long, background: Long): Double {
        fun luminance(color: Long): Double {
            fun channel(shift: Int): Double {
                val value = ((color shr shift) and 255).toDouble() / 255
                return if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
            }
            return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
        }
        val first = luminance(foreground); val second = luminance(background)
        return (maxOf(first, second) + 0.05) / (minOf(first, second) + 0.05)
    }
    // 4.5:1 pairs. Each group matches a role pairing in DarkColorScheme or LightColorScheme; a test keeps the lists and the schemes in step.
    val textPairs = listOf(
        // Dark: onBackground on background, onSurface and onSurfaceVariant on the four main surfaces.
        0xF1EADBL to 0x101311L, 0xF1EADBL to 0x171B1AL, 0xF1EADBL to 0x1E2321L, 0xF1EADBL to 0x252B28L,
        0xA9A28FL to 0x101311L, 0xA9A28FL to 0x171B1AL, 0xA9A28FL to 0x1E2321L, 0xA9A28FL to 0x252B28L,
        // Dark: onSurfaceVariant also sits on the navigation bar and on the highest container.
        0xA9A28FL to 0x0B0E0DL, 0xA9A28FL to 0x2D3430L,
        // Dark: primary and secondary roles.
        0x1B1007L to 0xF98F3CL, 0xF98F3CL to 0x101311L, 0xF98F3CL to 0x171B1AL, 0xFFD9B8L to 0x2B1D11L, 0x1B0A04L to 0xE4572EL,
        // Dark: roles derived from the palette. Old screens use tertiary as text and as a button colour.
        0x06201DL to 0x4FC0B4L, 0x4FC0B4L to 0x101311L, 0x4FC0B4L to 0x171B1AL, 0xBDEFE7L to 0x123530L, 0xFFDAD0L to 0x3A1B12L, 0xFFDAD6L to 0x5A1D18L,
        // Light (changes in V2).
        0x1F1A3DL to 0xFFF8F0L, 0x1F1A3DL to 0xFFFFFFL, 0x5A5380L to 0xFFEFE0L,
        0xFFFFFFL to 0xC2410CL, 0xFFFFFFL to 0x0E7490L, 0xFFFFFFL to 0xBE185DL,
        // JourneyColors success on a card, dark and light.
        0x5CF2B0L to 0x171B1AL, 0x047857L to 0xFFFFFFL)

    // 3:1 pairs for lines, borders and accents that carry meaning without text.
    val nonTextPairs = listOf(
        // Dark: outline on the surfaces it borders, secondary on the page.
        0x7D857FL to 0x101311L, 0x7D857FL to 0x171B1AL, 0x7D857FL to 0x1E2321L, 0x7D857FL to 0x252B28L, 0xE4572EL to 0x101311L,
        // Light (changes in V2).
        0x80759AL to 0xFFF8F0L, 0x80759AL to 0xFFFFFFL, 0x0E7490L to 0xFFF8F0L)
}