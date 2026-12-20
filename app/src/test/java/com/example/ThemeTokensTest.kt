package com.example

import androidx.compose.ui.text.font.FontListFontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.ResourceFont
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.ui.theme.Eyebrow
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
