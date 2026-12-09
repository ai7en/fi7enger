package com.ai7en.filenger.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Токены стиля Soft Glass. */
data class GlassTokens(
    val fill: Color,
    val fillStrong: Color,
    val stroke: Color,
    val strokeBright: Color,
    val shadow: Color,
    val blobs: List<Color>,
)

private val DarkGlass = GlassTokens(
    fill = Color(0x1FFFFFFF),
    fillStrong = Color(0x33FFFFFF),
    stroke = Color(0x26FFFFFF),
    strokeBright = Color(0x66FFFFFF),
    shadow = Color(0x99000000),
    blobs = listOf(Color(0xFF4C6FFF), Color(0xFF9A6BFF), Color(0xFF22D3C5)),
)

private val LightGlass = GlassTokens(
    fill = Color(0x99FFFFFF),
    fillStrong = Color(0xCCFFFFFF),
    stroke = Color(0x33FFFFFF),
    strokeBright = Color(0xFFFFFFFF),
    shadow = Color(0x552A3A7A),
    blobs = listOf(Color(0xFF7FA2FF), Color(0xFFC4A8FF), Color(0xFF8FE8DD)),
)

val LocalGlass = staticCompositionLocalOf { DarkGlass }

private val FilengerShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFF8AB4FF),
    onPrimary = Color(0xFF00214D),
    secondary = Color(0xFFB9A7FF),
    background = Color(0xFF0B1020),
    surface = Color(0xFF141B3A),
    onBackground = Color(0xFFEAF0FF),
    onSurface = Color(0xFFEAF0FF),
    onSurfaceVariant = Color(0xFFB4BEDD),
    error = Color(0xFFFF8A9B),
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF2F6BFF),
    onPrimary = Color.White,
    secondary = Color(0xFF7A5BFF),
    background = Color(0xFFEAF1FF),
    surface = Color.White,
    onBackground = Color(0xFF0E1630),
    onSurface = Color(0xFF0E1630),
    onSurfaceVariant = Color(0xFF4A557A),
    error = Color(0xFFD7263D),
)

@Composable
fun FilengerTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalGlass provides if (dark) DarkGlass else LightGlass) {
        MaterialTheme(
            colorScheme = if (dark) DarkScheme else LightScheme,
            typography = Typography(),
            shapes = FilengerShapes,
            content = content,
        )
    }
}
