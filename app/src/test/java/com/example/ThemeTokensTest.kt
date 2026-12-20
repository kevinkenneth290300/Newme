package com.example

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontListFontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.ResourceFont
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.ui.screens.gym.sessionButtonColors
import com.example.ui.theme.DarkColorScheme
import com.example.ui.theme.Eyebrow
import com.example.ui.theme.JourneyColors
import com.example.ui.theme.JourneyContrast
import com.example.ui.theme.LightColorScheme
import com.example.ui.theme.NewMeShapes
import com.example.ui.theme.Numeral
import com.example.ui.theme.QuestTitle
import com.example.ui.theme.Typography
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTokensTest {
    private fun resId(style: androidx.compose.ui.text.TextStyle) =
        (style.fontFamily as FontListFontFamily).fonts.map { (it as ResourceFont).resId }

    private fun assertRoles(theme: String, roles: List<Triple<String, Color, String>>) {
        for ((name, color, hex) in roles) {
            assertEquals("$name must be opaque", 0xFF, color.toArgb() ushr 24)
            assertEquals("$theme $name", hex, "%06X".format(color.toArgb() and 0xFFFFFF))
        }
    }

    @Test
    fun `dark scheme is the approved palette`() {
        val s = DarkColorScheme
        val approved = listOf(
            Triple("background", s.background, "101311"), Triple("surface", s.surface, "171B1A"), Triple("surfaceContainerLowest", s.surfaceContainerLowest, "0B0E0D"),
            Triple("surfaceContainer", s.surfaceContainer, "1E2321"), Triple("surfaceContainerHigh", s.surfaceContainerHigh, "252B28"),
            Triple("outlineVariant", s.outlineVariant, "2A2F2C"), Triple("outline", s.outline, "7D857F"),
            Triple("onBackground", s.onBackground, "F1EADB"), Triple("onSurface", s.onSurface, "F1EADB"), Triple("onSurfaceVariant", s.onSurfaceVariant, "A9A28F"),
            Triple("primary", s.primary, "F98F3C"), Triple("onPrimary", s.onPrimary, "1B1007"), Triple("primaryContainer", s.primaryContainer, "2B1D11"),
            Triple("onPrimaryContainer", s.onPrimaryContainer, "FFD9B8"), Triple("secondary", s.secondary, "EE6B43"), Triple("onSecondary", s.onSecondary, "1B0A04"),
            Triple("error", s.error, "FFB4AB"), Triple("onError", s.onError, "690005"))
        val derived = listOf(
            Triple("surfaceContainerLow", s.surfaceContainerLow, "171B1A"), Triple("surfaceContainerHighest", s.surfaceContainerHighest, "2D3430"),
            Triple("surfaceVariant", s.surfaceVariant, "1E2321"), Triple("surfaceDim", s.surfaceDim, "101311"), Triple("surfaceBright", s.surfaceBright, "2D3430"),
            Triple("surfaceTint", s.surfaceTint, "F1EADB"),
            Triple("secondaryContainer", s.secondaryContainer, "3A1B12"), Triple("onSecondaryContainer", s.onSecondaryContainer, "FFDAD0"),
            Triple("tertiary", s.tertiary, "4FC0B4"), Triple("onTertiary", s.onTertiary, "06201D"), Triple("tertiaryContainer", s.tertiaryContainer, "123530"),
            Triple("onTertiaryContainer", s.onTertiaryContainer, "BDEFE7"), Triple("errorContainer", s.errorContainer, "5A1D18"), Triple("onErrorContainer", s.onErrorContainer, "FFDAD6"),
            Triple("inverseSurface", s.inverseSurface, "F1EADB"), Triple("inverseOnSurface", s.inverseOnSurface, "101311"), Triple("inversePrimary", s.inversePrimary, "B83B0A"))
        assertRoles("Dark", approved + derived)
        assertEquals(Color.Black, s.scrim)
    }

    @Test
    fun `light scheme is the approved palette`() {
        val s = LightColorScheme
        val approved = listOf(
            Triple("background", s.background, "F4EFE4"), Triple("surface", s.surface, "FBF8F0"), Triple("surfaceContainerLowest", s.surfaceContainerLowest, "FBF8F0"),
            Triple("surfaceContainer", s.surfaceContainer, "EFE8DA"), Triple("surfaceContainerHigh", s.surfaceContainerHigh, "E8E0CF"),
            Triple("outlineVariant", s.outlineVariant, "D8D0BE"), Triple("outline", s.outline, "857E6C"),
            Triple("onBackground", s.onBackground, "1A1D1B"), Triple("onSurface", s.onSurface, "1A1D1B"), Triple("onSurfaceVariant", s.onSurfaceVariant, "5B574B"),
            Triple("primary", s.primary, "B13B0B"), Triple("onPrimary", s.onPrimary, "FFFFFF"), Triple("primaryContainer", s.primaryContainer, "FBE3D2"),
            Triple("onPrimaryContainer", s.onPrimaryContainer, "5A1E04"), Triple("secondary", s.secondary, "B3320F"), Triple("onSecondary", s.onSecondary, "FFFFFF"),
            Triple("error", s.error, "BA1A1A"), Triple("onError", s.onError, "FFFFFF"))
        val derived = listOf(
            Triple("surfaceContainerLow", s.surfaceContainerLow, "F8F4EA"), Triple("surfaceContainerHighest", s.surfaceContainerHighest, "E0D8C4"),
            Triple("surfaceVariant", s.surfaceVariant, "EFE8DA"), Triple("surfaceDim", s.surfaceDim, "E4DCCB"), Triple("surfaceBright", s.surfaceBright, "FBF8F0"),
            Triple("surfaceTint", s.surfaceTint, "1A1D1B"),
            Triple("secondaryContainer", s.secondaryContainer, "F8E1D6"), Triple("onSecondaryContainer", s.onSecondaryContainer, "5C1A08"),
            Triple("tertiary", s.tertiary, "0B6A62"), Triple("onTertiary", s.onTertiary, "FFFFFF"), Triple("tertiaryContainer", s.tertiaryContainer, "CDEDE8"),
            Triple("onTertiaryContainer", s.onTertiaryContainer, "063D38"), Triple("errorContainer", s.errorContainer, "FBE0DC"), Triple("onErrorContainer", s.onErrorContainer, "410002"),
            Triple("inverseSurface", s.inverseSurface, "2A2D2B"), Triple("inverseOnSurface", s.inverseOnSurface, "F1EADB"), Triple("inversePrimary", s.inversePrimary, "F98F3C"))
        assertRoles("Light", approved + derived)
        assertEquals(Color.Black, s.scrim)
    }

    @Test
    fun `shapes are 10 14 and 18 dp`() {
        assertEquals(RoundedCornerShape(10.dp), NewMeShapes.small)
        assertEquals(RoundedCornerShape(14.dp), NewMeShapes.medium)
        assertEquals(RoundedCornerShape(18.dp), NewMeShapes.large)
    }

    @Test
    fun `contrast pair lists are exactly the scheme role pairings`() {
        fun rgb(color: Color) = color.toArgb().toLong() and 0xFFFFFFL
        fun pairs(vararg pair: Pair<Color, Color>) = pair.map { rgb(it.first) to rgb(it.second) }
        fun text(s: ColorScheme, journey: JourneyColors) = pairs(
            s.onBackground to s.background, s.onSurface to s.surface, s.onSurface to s.surfaceContainer, s.onSurface to s.surfaceContainerHigh,
            s.onSurfaceVariant to s.background, s.onSurfaceVariant to s.surface, s.onSurfaceVariant to s.surfaceContainer, s.onSurfaceVariant to s.surfaceContainerHigh,
            s.onSurfaceVariant to s.surfaceContainerLowest, s.onSurfaceVariant to s.surfaceContainerHighest,
            s.primary to s.background, s.primary to s.surface, s.primary to s.surfaceContainer, s.primary to s.surfaceContainerHigh, s.primary to s.primaryContainer,
            s.onPrimary to s.primary, s.onPrimaryContainer to s.primaryContainer,
            s.secondary to s.background, s.secondary to s.surface, s.secondary to s.surfaceContainer, s.secondary to s.surfaceContainerHigh, s.onSecondary to s.secondary,
            s.tertiary to s.background, s.tertiary to s.surface, s.tertiary to s.surfaceContainerHigh, s.onTertiary to s.tertiary, s.onTertiaryContainer to s.tertiaryContainer,
            s.onSecondaryContainer to s.secondaryContainer, s.onErrorContainer to s.errorContainer, s.onError to s.error,
            s.error to s.background, s.error to s.surface, s.error to s.surfaceContainer, s.error to s.surfaceContainerHigh,
            journey.success to s.surface, journey.warning to s.surfaceContainer)
        fun nonText(s: ColorScheme) = pairs(
            s.outline to s.background, s.outline to s.surface, s.outline to s.surfaceContainer, s.outline to s.surfaceContainerHigh, s.outline to s.primaryContainer,
            s.secondary to s.background)
        assertEquals((text(DarkColorScheme, JourneyColors.dark) + text(LightColorScheme, JourneyColors.light)).toSet(), JourneyContrast.textPairs.toSet())
        assertEquals((nonText(DarkColorScheme) + nonText(LightColorScheme)).toSet(), JourneyContrast.nonTextPairs.toSet())
    }

    @Test
    fun `gym session button text is readable in both states and both themes`() {
        fun rgb(color: Color) = color.toArgb().toLong() and 0xFFFFFFL
        for ((theme, scheme) in listOf("Dark" to DarkColorScheme, "Light" to LightColorScheme)) {
            val (openContainer, openLabel) = sessionButtonColors(scheme, completed = false)
            assertEquals("$theme not completed: filled with tertiary", scheme.tertiary, openContainer)
            assertEquals("$theme not completed: label is onTertiary", scheme.onTertiary, openLabel)
            val (doneContainer, doneLabel) = sessionButtonColors(scheme, completed = true)
            assertEquals("$theme completed: sits on the highest container", scheme.surfaceContainerHigh, doneContainer)
            assertEquals("$theme completed: label is tertiary", scheme.tertiary, doneLabel)
            for ((state, label, container) in listOf(Triple("not completed", openLabel, openContainer), Triple("completed", doneLabel, doneContainer))) {
                val ratio = JourneyContrast.ratio(rgb(label), rgb(container))
                assertTrue("$theme $state label is %.2f:1, below 4.5:1".format(ratio), ratio >= 4.5)
            }
        }
    }

    @Test
    fun `title roles use Archivo Black at normal weight and the rest stays Barlow`() {
        val heavy = listOf(Typography.displayLarge, Typography.displayMedium, Typography.displaySmall, Typography.headlineLarge,
            Typography.headlineMedium, Typography.headlineSmall, Typography.titleLarge)
        for (style in heavy) {
            assertEquals(listOf(R.font.archivo_black), resId(style))
            assertEquals(FontWeight.Normal, style.fontWeight)
            assertEquals((-0.015).em, style.letterSpacing)
            assertEquals(FontWeight.Normal, (style.fontFamily as FontListFontFamily).fonts.single().weight)
        }
        val barlow = listOf(Typography.titleMedium, Typography.titleSmall, Typography.bodyLarge, Typography.bodyMedium, Typography.bodySmall,
            Typography.labelLarge, Typography.labelMedium, Typography.labelSmall)
        for (style in barlow) assertEquals(listOf(R.font.barlow_regular, R.font.barlow_semibold), resId(style))
        assertEquals(FontWeight.SemiBold, Typography.titleMedium.fontWeight)
        assertEquals(FontWeight.Normal, Typography.bodyLarge.fontWeight)
    }

    @Test
    fun `named styles follow the design sizes`() {
        assertEquals(listOf(R.font.archivo_black), resId(QuestTitle))
        assertEquals(15.sp, QuestTitle.fontSize)
        assertEquals(20.sp, QuestTitle.lineHeight)
        assertEquals(FontWeight.Normal, QuestTitle.fontWeight)

        assertEquals(listOf(R.font.barlow_regular, R.font.barlow_semibold), resId(Eyebrow))
        assertEquals(11.sp, Eyebrow.fontSize)
        assertEquals(FontWeight.SemiBold, Eyebrow.fontWeight)
        assertEquals(0.16.em, Eyebrow.letterSpacing)

        assertEquals(listOf(54.sp, 22.sp, 17.sp), listOf(Numeral.Year.fontSize, Numeral.Count.fontSize, Numeral.Small.fontSize))
        for (style in listOf(Numeral.Year, Numeral.Count, Numeral.Small)) {
            assertEquals(listOf(R.font.archivo_black), resId(style))
            assertEquals(FontWeight.Normal, style.fontWeight)
            assertTrue("Line height must not be tighter than the font size", style.lineHeight.value >= style.fontSize.value)
        }
        assertNotEquals(Typography.titleLarge.fontFamily, Typography.titleMedium.fontFamily)
    }
}
