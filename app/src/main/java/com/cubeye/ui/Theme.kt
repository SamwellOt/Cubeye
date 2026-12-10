package com.cubeye.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Typography

val CubeBackground = Color(0xFF0B1020)
val CubeSurface = Color(0xFF131A2E)
val CubeSurfaceVariant = Color(0xFF1C2542)
val CubeGreen = Color(0xFF4ADE80)
val CubeBlue = Color(0xFF38BDF8)
val CubePink = Color(0xFFF472B6)
val CubeAmber = Color(0xFFFBBF24)
val CubeText = Color(0xFFE8EEF9)
val CubeMuted = Color(0xFF94A3B8)
val CubeOutline = Color(0xFF2C3654)

private val scheme = darkColorScheme(
    primary = CubeGreen,
    onPrimary = Color(0xFF052E16),
    primaryContainer = Color(0xFF14351F),
    onPrimaryContainer = CubeGreen,
    secondary = CubeBlue,
    onSecondary = Color(0xFF04263A),
    secondaryContainer = Color(0xFF102B3D),
    onSecondaryContainer = CubeBlue,
    tertiary = CubePink,
    onTertiary = Color(0xFF3B0A24),
    background = CubeBackground,
    onBackground = CubeText,
    surface = CubeSurface,
    onSurface = CubeText,
    surfaceVariant = CubeSurfaceVariant,
    onSurfaceVariant = CubeMuted,
    outline = CubeOutline,
    error = Color(0xFFFB7185),
)

private val typography = Typography().let { t ->
    t.copy(
        displaySmall = t.displaySmall.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = t.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
}

val Mono = FontFamily.Monospace

@Composable
fun CubeEyeTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = typography, content = content)
}

/** Standard cube colours used by the 3D view and the net. */
val FaceColors: List<Color> = listOf(
    Color(0xFFF4F7FB), // U branco
    Color(0xFFEF4444), // R vermelho
    Color(0xFF22C55E), // F verde
    Color(0xFFFACC15), // D amarelo
    Color(0xFFF97316), // L laranja
    Color(0xFF3B82F6), // B azul
)

val FaceColorNames = listOf("Branco", "Vermelho", "Verde", "Amarelo", "Laranja", "Azul")
