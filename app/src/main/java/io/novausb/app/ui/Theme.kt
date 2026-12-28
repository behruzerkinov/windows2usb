package io.novausb.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Monochrome palette. Black, white and neutral greys only.
private val BlackPalette = darkColorScheme(
    primary = Color(0xFFFFFFFF),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF1C1C1E),
    onPrimaryContainer = Color(0xFFFFFFFF),
    secondary = Color(0xFFA1A1A6),
    secondaryContainer = Color(0xFF161618),
    onSecondaryContainer = Color(0xFFE5E5EA),
    tertiary = Color(0xFFD1D1D6),
    tertiaryContainer = Color(0xFF1A1A1C),
    onTertiaryContainer = Color(0xFFF2F2F7),
    error = Color(0xFFB0B0B5),
    errorContainer = Color(0xFF2A2A2C),
    onErrorContainer = Color(0xFFFFFFFF),
    background = Color(0xFF000000),
    surface = Color(0xFF0C0C0D),
    surfaceVariant = Color(0xFF1C1C1E),
    onSurface = Color(0xFFF5F5F7),
    onSurfaceVariant = Color(0xFF98989F),
    outline = Color(0xFF3A3A3C),
    outlineVariant = Color(0xFF232325),
)

private val DarkPalette = darkColorScheme(
    primary = Color(0xFFF5F5F7),
    onPrimary = Color(0xFF111113),
    primaryContainer = Color(0xFF242428),
    onPrimaryContainer = Color(0xFFF5F5F7),
    secondary = Color(0xFFA1A1A6),
    secondaryContainer = Color(0xFF1E1E22),
    onSecondaryContainer = Color(0xFFE5E5EA),
    tertiary = Color(0xFFD1D1D6),
    tertiaryContainer = Color(0xFF222226),
    onTertiaryContainer = Color(0xFFF2F2F7),
    error = Color(0xFFC7C7CC),
    errorContainer = Color(0xFF2E2E32),
    onErrorContainer = Color(0xFFFFFFFF),
    background = Color(0xFF0E0E10),
    surface = Color(0xFF17171A),
    surfaceVariant = Color(0xFF222226),
    onSurface = Color(0xFFF5F5F7),
    onSurfaceVariant = Color(0xFF9A9AA1),
    outline = Color(0xFF3A3A3E),
    outlineVariant = Color(0xFF2A2A2F),
)

private val LightPalette = lightColorScheme(
    primary = Color(0xFF0A0A0B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEDEDF0),
    onPrimaryContainer = Color(0xFF0A0A0B),
    secondary = Color(0xFF6E6E73),
    secondaryContainer = Color(0xFFF2F2F5),
    onSecondaryContainer = Color(0xFF1C1C1E),
    tertiary = Color(0xFF48484A),
    tertiaryContainer = Color(0xFFEAEAED),
    onTertiaryContainer = Color(0xFF1C1C1E),
    error = Color(0xFF48484A),
    errorContainer = Color(0xFFEDEDF0),
    onErrorContainer = Color(0xFF0A0A0B),
    background = Color(0xFFFAFAFB),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFF0F0F3),
    onSurface = Color(0xFF0A0A0B),
    onSurfaceVariant = Color(0xFF6E6E73),
    outline = Color(0xFFC7C7CC),
    outlineVariant = Color(0xFFE5E5EA),
)

private val NovaShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

private val NovaType = Typography(
    headlineLarge = TextStyle(fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp),
    headlineMedium = TextStyle(fontSize = 24.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    titleLarge = TextStyle(fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
)

@Composable
fun NovaUsbTheme(mode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val colors = when (mode) {
        ThemeMode.SYSTEM -> if (isSystemInDarkTheme()) DarkPalette else LightPalette
        ThemeMode.LIGHT -> LightPalette
        ThemeMode.DARK -> DarkPalette
        ThemeMode.BLACK -> BlackPalette
    }
    MaterialTheme(colorScheme = colors, shapes = NovaShapes, typography = NovaType, content = content)
}
