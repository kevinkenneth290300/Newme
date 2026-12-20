package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.R

private val Barlow = FontFamily(Font(R.font.barlow_regular), Font(R.font.barlow_semibold, FontWeight.SemiBold))
// Archivo Black is already the black weight. Register and request FontWeight.Normal only: a bolder request makes Android fake-bold it.
private val ArchivoBlack = FontFamily(Font(R.font.archivo_black, FontWeight.Normal))
private fun textStyle(size: Int, lineHeight: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = Barlow, fontWeight = weight, fontSize = size.sp, lineHeight = lineHeight.sp, letterSpacing = 0.sp)
private fun heavy(size: Int, lineHeight: Int, tracking: Double = -0.015) =
    TextStyle(fontFamily = ArchivoBlack, fontWeight = FontWeight.Normal, fontSize = size.sp, lineHeight = lineHeight.sp, letterSpacing = tracking.em)

val Typography = Typography(
    displayLarge = heavy(40, 48), displayMedium = heavy(34, 42), displaySmall = heavy(30, 36),
    headlineLarge = heavy(28, 34), headlineMedium = heavy(24, 30), headlineSmall = heavy(22, 28),
    titleLarge = heavy(20, 26), titleMedium = textStyle(16, 22, FontWeight.SemiBold), titleSmall = textStyle(14, 20, FontWeight.SemiBold),
    bodyLarge = textStyle(16, 24), bodyMedium = textStyle(14, 20), bodySmall = textStyle(12, 18),
    labelLarge = textStyle(14, 20, FontWeight.SemiBold), labelMedium = textStyle(12, 18, FontWeight.SemiBold), labelSmall = textStyle(11, 16, FontWeight.SemiBold)
)

val QuestTitle = heavy(15, 20, tracking = 0.0)

// Callers pass upper-case text; the 14 x 2 dp dash before it is drawn by the component, not the style.
val Eyebrow = TextStyle(fontFamily = Barlow, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 0.16.em)

object Numeral {
    val Year = heavy(54, 60)
    val Count = heavy(22, 28)
    val Small = heavy(17, 22)
}
