package com.ai7en.filenger.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ai7en.filenger.data.AppSettings
import com.ai7en.filenger.data.DesignStyle
import com.ai7en.filenger.data.PaletteId
import com.ai7en.filenger.data.ThemeMode

/** Токены стиля Soft Glass. */
data class GlassTokens(
    val fill: Color,
    val fillStrong: Color,
    val stroke: Color,
    val strokeBright: Color,
    val shadow: Color,
    val blobs: List<Color>,
    val design: DesignStyle = DesignStyle.SoftGlass,
)

private fun tokens(dark: Boolean, blobs: List<Color>, design: DesignStyle = DesignStyle.SoftGlass, tint: Color = Color.Unspecified) = when (design) {
    DesignStyle.SoftGlass -> if (dark) {
        GlassTokens(Color(0x26FFFFFF), Color(0x3DFFFFFF), Color(0x26FFFFFF), Color(0x66FFFFFF), Color(0x99000000), blobs, design)
    } else {
        GlassTokens(Color(0x80FFFFFF), Color(0xB3FFFFFF), Color(0x33FFFFFF), Color(0xFFFFFFFF), Color(0x552A3A7A), blobs, design)
    }
    // Liquid Glass: почти прозрачные поверхности, яркие блики по краю.
    DesignStyle.LiquidGlass -> if (dark) {
        GlassTokens(Color(0x14FFFFFF), Color(0x2EFFFFFF), Color(0x38FFFFFF), Color(0xE6FFFFFF), Color(0x55000000), blobs, design)
    } else {
        GlassTokens(Color(0x4DFFFFFF), Color(0x8CFFFFFF), Color(0x80FFFFFF), Color(0xFFFFFFFF), Color(0x302A3A7A), blobs, design)
    }
    // Soft Clay: матовые непрозрачные «выпуклые» поверхности, подкрашенные цветом выбранной палитры.
    DesignStyle.SoftClay -> {
        val base = if (dark) Color(0xFF242738) else Color(0xFFEDF0F8)
        val strong = if (dark) Color(0xFF2F3347) else Color.White
        GlassTokens(
            lerp(base, tint, if (dark) 0.14f else 0.12f),
            lerp(strong, tint, if (dark) 0.22f else 0.08f),
            if (dark) Color(0x14FFFFFF) else Color(0x14000000),
            if (dark) Color(0x33FFFFFF) else Color(0xFFFFFFFF),
            if (dark) Color(0xD9000000) else Color(0x666A7A9A),
            blobs,
            design,
        )
    }
}

val LocalGlass = staticCompositionLocalOf { tokens(true, Palettes.preview(PaletteId.Aurora, true)) }

private val FilengerShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

private fun schemeFor(dark: Boolean, spec: PaletteSpec): ColorScheme = if (dark) {
    darkColorScheme(
        primary = spec.primaryDark,
        onPrimary = Color(0xFF101010),
        secondary = spec.secondaryDark,
        background = spec.bgDark,
        surface = lerp(spec.bgDark, Color.White, 0.08f),
        onBackground = Color(0xFFEAF0FF),
        onSurface = Color(0xFFEAF0FF),
        onSurfaceVariant = Color(0xFFB4BEDD),
        error = Color(0xFFFF8A9B),
    )
} else {
    lightColorScheme(
        primary = spec.primaryLight,
        onPrimary = Color.White,
        secondary = spec.secondaryLight,
        background = spec.bgLight,
        surface = Color.White,
        onBackground = Color(0xFF0E1630),
        onSurface = Color(0xFF0E1630),
        onSurfaceVariant = Color(0xFF4A557A),
        error = Color(0xFFD7263D),
    )
}

@Composable
fun FilengerTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val dark = when (settings.themeMode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    val context = LocalContext.current
    val useDynamic = settings.palette == PaletteId.Dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val scheme: ColorScheme
    val blobs: List<Color>
    if (useDynamic) {
        scheme = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        blobs = listOf(scheme.primary, scheme.tertiary, scheme.secondary)
    } else {
        val spec = Palettes.spec(settings.palette)
        scheme = schemeFor(dark, spec)
        blobs = if (dark) spec.blobsDark else spec.blobsLight
    }

    val finalScheme = if (settings.designStyle == DesignStyle.SoftClay) {
        if (dark) scheme.copy(background = lerp(Color(0xFF1B1D2A), scheme.primary, 0.12f), surface = lerp(Color(0xFF242738), scheme.primary, 0.14f))
        else scheme.copy(background = lerp(Color(0xFFE3E7F1), scheme.primary, 0.10f), surface = lerp(Color(0xFFEDF0F8), scheme.primary, 0.12f))
    } else scheme
    CompositionLocalProvider(LocalGlass provides tokens(dark, blobs, settings.designStyle, scheme.primary)) {
        MaterialTheme(
            colorScheme = finalScheme,
            typography = Typography(),
            shapes = FilengerShapes,
        ) {
            // Без Surface цвет контента по умолчанию чёрный: на тёмном фоне текст и значки не читались.
            CompositionLocalProvider(LocalContentColor provides finalScheme.onBackground, content = content)
        }
    }
}
