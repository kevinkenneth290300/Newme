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
    // 4.5:1 pairs. Each group matches role pairings in DarkColorScheme and LightColorScheme; a test keeps the lists and the schemes in step.
    val textPairs = listOf(
        // Dark: onBackground on the page, onSurface on the surface and both containers.
        0xF1EADBL to 0x101311L, 0xF1EADBL to 0x171B1AL, 0xF1EADBL to 0x1E2321L, 0xF1EADBL to 0x252B28L,
        // Dark: onSurfaceVariant on the page, the surface, both containers, the navigation bar and the highest container.
        0xA9A28FL to 0x101311L, 0xA9A28FL to 0x171B1AL, 0xA9A28FL to 0x1E2321L, 0xA9A28FL to 0x252B28L, 0xA9A28FL to 0x0B0E0DL, 0xA9A28FL to 0x2D3430L,
        // Dark: primary as text on the page, the surface, both containers and its own container; the labels drawn on primary and on its container.
        0xF98F3CL to 0x101311L, 0xF98F3CL to 0x171B1AL, 0xF98F3CL to 0x1E2321L, 0xF98F3CL to 0x252B28L, 0xF98F3CL to 0x2B1D11L,
        0x1B1007L to 0xF98F3CL, 0xFFD9B8L to 0x2B1D11L,
        // Dark: secondary as text on the same four backgrounds; the label drawn on secondary.
        0xEE6B43L to 0x101311L, 0xEE6B43L to 0x171B1AL, 0xEE6B43L to 0x1E2321L, 0xEE6B43L to 0x252B28L, 0x1B0A04L to 0xEE6B43L,
        // Dark: roles derived from the palette. Old screens use tertiary as text and as a button colour.
        0x06201DL to 0x4FC0B4L, 0x4FC0B4L to 0x101311L, 0x4FC0B4L to 0x171B1AL, 0xBDEFE7L to 0x123530L, 0xFFDAD0L to 0x3A1B12L, 0xFFDAD6L to 0x5A1D18L,
        // Light: the same pairings. The navigation bar equals the surface, so it adds no pair.
        0x1A1D1BL to 0xF4EFE4L, 0x1A1D1BL to 0xFBF8F0L, 0x1A1D1BL to 0xEFE8DAL, 0x1A1D1BL to 0xE8E0CFL,
        0x5B574BL to 0xF4EFE4L, 0x5B574BL to 0xFBF8F0L, 0x5B574BL to 0xEFE8DAL, 0x5B574BL to 0xE8E0CFL, 0x5B574BL to 0xE0D8C4L,
        0xB13B0BL to 0xF4EFE4L, 0xB13B0BL to 0xFBF8F0L, 0xB13B0BL to 0xEFE8DAL, 0xB13B0BL to 0xE8E0CFL, 0xB13B0BL to 0xFBE3D2L,
        0xFFFFFFL to 0xB13B0BL, 0x5A1E04L to 0xFBE3D2L,
        0xB3320FL to 0xF4EFE4L, 0xB3320FL to 0xFBF8F0L, 0xB3320FL to 0xEFE8DAL, 0xB3320FL to 0xE8E0CFL, 0xFFFFFFL to 0xB3320FL,
        0xFFFFFFL to 0x0B6A62L, 0x0B6A62L to 0xF4EFE4L, 0x0B6A62L to 0xFBF8F0L, 0x063D38L to 0xCDEDE8L, 0x5C1A08L to 0xF8E1D6L, 0x410002L to 0xFBE0DCL,
        // Both themes: tertiary on the highest container (the Gym "session logged" label), onError on error (the Today "minimum day" button).
        0x4FC0B4L to 0x252B28L, 0x690005L to 0xFFB4ABL, 0x0B6A62L to 0xE8E0CFL, 0xFFFFFFL to 0xBA1A1AL,
        // Both themes: error as text (NewMeCoral) on the page, the surface and both containers.
        0xFFB4ABL to 0x101311L, 0xFFB4ABL to 0x171B1AL, 0xFFB4ABL to 0x1E2321L, 0xFFB4ABL to 0x252B28L,
        0xBA1A1AL to 0xF4EFE4L, 0xBA1A1AL to 0xFBF8F0L, 0xBA1A1AL to 0xEFE8DAL, 0xBA1A1AL to 0xE8E0CFL,
        // JourneyColors warning on the note card of the Plan screen (surfaceContainer), dark and light.
        0xFFD166L to 0x1E2321L, 0x8A5900L to 0xEFE8DAL,
        // JourneyColors success on a card, dark and light.
        0x5CF2B0L to 0x171B1AL, 0x047857L to 0xFBF8F0L)

    // 3:1 pairs for lines, borders and accents that carry meaning without text.
    val nonTextPairs = listOf(
        // Dark: outline on the surfaces it borders and on the primary container; secondary on the page.
        0x7D857FL to 0x101311L, 0x7D857FL to 0x171B1AL, 0x7D857FL to 0x1E2321L, 0x7D857FL to 0x252B28L, 0x7D857FL to 0x2B1D11L, 0xEE6B43L to 0x101311L,
        // Light: the same pairings.
        0x857E6CL to 0xF4EFE4L, 0x857E6CL to 0xFBF8F0L, 0x857E6CL to 0xEFE8DAL, 0x857E6CL to 0xE8E0CFL, 0x857E6CL to 0xFBE3D2L, 0xB3320FL to 0xF4EFE4L)
}