package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.data.model.ThemeMode
import androidx.compose.material3.Shapes
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

val LocalReducedMotion = staticCompositionLocalOf { false }

internal val NewMeShapes = Shapes(small = RoundedCornerShape(10.dp), medium = RoundedCornerShape(14.dp), large = RoundedCornerShape(18.dp))

internal val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFF98F3C), onPrimary = Color(0xFF1B1007),
    primaryContainer = Color(0xFF2B1D11), onPrimaryContainer = Color(0xFFFFD9B8),
    secondary = Color(0xFFE4572E), onSecondary = Color(0xFF1B0A04),
    secondaryContainer = Color(0xFF3A1B12), onSecondaryContainer = Color(0xFFFFDAD0),
    tertiary = Color(0xFF4FC0B4), onTertiary = Color(0xFF06201D),
    tertiaryContainer = Color(0xFF123530), onTertiaryContainer = Color(0xFFBDEFE7),
    background = Color(0xFF101311), onBackground = Color(0xFFF1EADB),
    surface = Color(0xFF171B1A), onSurface = Color(0xFFF1EADB),
    surfaceVariant = Color(0xFF1E2321), onSurfaceVariant = Color(0xFFA9A28F),
    surfaceDim = Color(0xFF101311), surfaceBright = Color(0xFF2D3430),
    // Tonal elevation lightens a surface with this colour; a neutral one keeps elevated bars charcoal instead of tinting them with the ember accent.
    surfaceTint = Color(0xFFF1EADB),
    surfaceContainerLowest = Color(0xFF0B0E0D), surfaceContainerLow = Color(0xFF171B1A),
    surfaceContainer = Color(0xFF1E2321), surfaceContainerHigh = Color(0xFF252B28),
    surfaceContainerHighest = Color(0xFF2D3430),
    outline = Color(0xFF7D857F), outlineVariant = Color(0xFF2A2F2C),
    inverseSurface = Color(0xFFF1EADB), inverseOnSurface = Color(0xFF101311), inversePrimary = Color(0xFFB83B0A),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005), errorContainer = Color(0xFF5A1D18), onErrorContainer = Color(0xFFFFDAD6)
)

internal val LightColorScheme = lightColorScheme(
    primary = Color(0xFFC2410C), onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDFCE), onPrimaryContainer = Color(0xFF602000),
    secondary = Color(0xFF0E7490), onSecondary = Color.White,
    secondaryContainer = Color(0xFFD8F3F8), onSecondaryContainer = Color(0xFF003A48),
    tertiary = Color(0xFFBE185D), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFDFEB), onTertiaryContainer = Color(0xFF66082F),
    background = Color(0xFFFFF8F0), onBackground = Color(0xFF1F1A3D),
    surface = Color.White, onSurface = Color(0xFF1F1A3D),
    surfaceVariant = Color(0xFFFFEFE0), onSurfaceVariant = Color(0xFF5A5380),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFFFF8F0),
    surfaceContainer = Color(0xFFFFEFE0), surfaceContainerHigh = Color(0xFFFFE8D7),
    surfaceContainerHighest = Color(0xFFF8E0D0),
    outline = Color(0xFF80759A), outlineVariant = Color(0xFFE8D5C0),
    error = Color(0xFFBA1A1A), onError = Color.White, errorContainer = Color(0xFFFFDAD6), onErrorContainer = Color(0xFF410002)
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    NewMeTheme(darkTheme = darkTheme, dynamicColor = dynamicColor, content = content)
}

@Composable
fun NewMeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) { ThemeMode.SYSTEM -> darkTheme; ThemeMode.LIGHT -> false; ThemeMode.DARK -> true }
    CompositionLocalProvider(LocalReducedMotion provides reducedMotion, LocalJourneyColors provides if (dark) JourneyColors.dark else JourneyColors.light) {
        MaterialTheme(colorScheme = if (dark) DarkColorScheme else LightColorScheme, typography = Typography, shapes = NewMeShapes, content = content)
    }
}

