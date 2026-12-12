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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay
import com.ai7en.filenger.data.AccentId
import com.ai7en.filenger.data.AppSettings
import com.ai7en.filenger.data.ButtonStyle
import com.ai7en.filenger.data.IconSet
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

val LocalSimpleGlass = staticCompositionLocalOf { false }
val LocalGlassTint = staticCompositionLocalOf { 0.34f }

/** Тёмная ли тема сейчас; для режима «по времени» пересчитывается раз в минуту. */
@Composable
fun resolveDark(settings: AppSettings): Boolean {
    val system = isSystemInDarkTheme()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    if (settings.themeMode == ThemeMode.Schedule) {
        LaunchedEffect(Unit) {
            while (true) {
                delay(60_000)
                now = System.currentTimeMillis()
            }
        }
    }
    return when (settings.themeMode) {
        ThemeMode.System -> system
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
        ThemeMode.Schedule -> {
            val hour = java.util.Calendar.getInstance().apply { timeInMillis = now }.get(java.util.Calendar.HOUR_OF_DAY)
            val from = settings.darkFromHour
            val to = settings.darkToHour
            if (from == to) false else if (from > to) hour >= from || hour < to else hour in from until to
        }
    }
}

val LocalFlatAccent = staticCompositionLocalOf { false }

/** Включены ли градиенты (фон-пятна, заливки карточек, значки). */
val LocalGradients = staticCompositionLocalOf { true }

/** Заливка из двух цветов: градиент или однотонная, если градиенты выключены. */
@Composable
fun fillBrush(from: Color, to: Color): androidx.compose.ui.graphics.Brush =
    if (LocalGradients.current) androidx.compose.ui.graphics.Brush.linearGradient(listOf(from, to))
    else androidx.compose.ui.graphics.SolidColor(from)
val LocalIconSet = staticCompositionLocalOf { IconSet.Duotone }
val LocalButtonStyle = staticCompositionLocalOf { ButtonStyle.Capsule }

/** Однотонные акценты: не зависят от палитры и рисуются без градиента. */
fun accentColor(id: AccentId, dark: Boolean): Color? = when (id) {
    AccentId.Palette -> null
    AccentId.Blue -> if (dark) Color(0xFF5B9BFF) else Color(0xFF1F6FEB)
    AccentId.Green -> if (dark) Color(0xFF3DDC84) else Color(0xFF1B9E5A)
    AccentId.Orange -> if (dark) Color(0xFFFF9F43) else Color(0xFFE2761B)
    AccentId.Pink -> if (dark) Color(0xFFFF6FB5) else Color(0xFFD6336C)
    AccentId.Red -> if (dark) Color(0xFFFF6B6B) else Color(0xFFD7263D)
    AccentId.Violet -> if (dark) Color(0xFFA48BFF) else Color(0xFF6C4DE6)
    AccentId.Teal -> if (dark) Color(0xFF2DD4BF) else Color(0xFF0E9F8F)
    AccentId.Yellow -> if (dark) Color(0xFFFFD166) else Color(0xFFC99A00)
    AccentId.Graphite -> if (dark) Color(0xFFB4BCCD) else Color(0xFF3C4458)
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
    val dark = resolveDark(settings)
    val context = LocalContext.current
    val useDynamic = settings.palette == PaletteId.Dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val scheme: ColorScheme
    val blobs: List<Color>
    if (useDynamic) {
        scheme = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        blobs = listOf(scheme.primary, scheme.tertiary, scheme.secondary)
    } else {
        val spec = if (settings.palette == PaletteId.Custom) {
            settings.customPalettes.firstOrNull { it.id == settings.customPaletteId }?.let { paletteFromColors(it.colors) }
                ?: Palettes.spec(PaletteId.Aurora)
        } else Palettes.spec(settings.palette)
        scheme = schemeFor(dark, spec)
        blobs = if (dark) spec.blobsDark else spec.blobsLight
    }

    val accent = accentColor(settings.accent, dark)
    val tinted = if (accent == null) scheme else scheme.copy(
        primary = accent,
        secondary = accent,
        tertiary = accent,
        onPrimary = if (accent.luminance() > 0.5f) Color(0xFF101010) else Color.White,
    )
    val finalScheme = if (settings.designStyle == DesignStyle.SoftClay) {
        if (dark) tinted.copy(background = lerp(Color(0xFF1B1D2A), tinted.primary, 0.12f), surface = lerp(Color(0xFF242738), tinted.primary, 0.14f))
        else tinted.copy(background = lerp(Color(0xFFE3E7F1), tinted.primary, 0.10f), surface = lerp(Color(0xFFEDF0F8), tinted.primary, 0.12f))
    } else tinted
    CompositionLocalProvider(
        LocalFlatAccent provides (accent != null || !settings.gradients),
        LocalGradients provides settings.gradients,
        LocalSimpleGlass provides settings.simpleGlass,
        LocalGlassTint provides settings.glassTint,
        LocalIconSet provides settings.iconSet,
        LocalButtonStyle provides settings.buttonStyle,
        LocalGlass provides tokens(dark, blobs, settings.designStyle, finalScheme.primary)) {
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
