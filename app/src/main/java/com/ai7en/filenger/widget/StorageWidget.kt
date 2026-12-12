package com.ai7en.filenger.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.ai7en.filenger.MainActivity
import com.ai7en.filenger.R
import com.ai7en.filenger.data.AppSettings
import com.ai7en.filenger.data.DesignStyle
import com.ai7en.filenger.data.PaletteId
import com.ai7en.filenger.data.ThemeMode
import com.ai7en.filenger.di.AppEntryPoint
import com.ai7en.filenger.ui.browser.formatSize
import com.ai7en.filenger.ui.theme.Palettes
import com.ai7en.filenger.ui.theme.accentColor
import com.ai7en.filenger.ui.theme.paletteFromColors
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.flow.first
import kotlin.math.max

/**
 * Виджет рабочего стола в стиле приложения: свободное место и закреплённые папки.
 * Размер меняется свободно: от маленького квадрата (только место) до крупного (папки в две колонки).
 * Размытие обоев за виджетом Android приложениям не даёт, поэтому стекло нарисовано картинкой:
 * фон из цветов выбранной палитры, полупрозрачная заливка и контур.
 */
class StorageWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val stat = runCatching { StatFs(Environment.getExternalStorageDirectory().path) }.getOrNull()
        val total = stat?.let { it.blockSizeLong * it.blockCountLong } ?: 0L
        val free = stat?.let { it.blockSizeLong * it.availableBlocksLong } ?: 0L
        val settings = runCatching {
            EntryPointAccessors.fromApplication(context, AppEntryPoint::class.java).settings().settings.first()
        }.getOrDefault(AppSettings())
        val pinned = settings.pinned.sorted()
        val look = WidgetLook.of(context, settings)

        provideContent {
            val size = LocalSize.current
            val w = size.width.value
            val h = size.height.value
            val bg = ImageProvider(look.background(context, w, h))
            val rowBg = ImageProvider(if (look.dark) R.drawable.widget_row_dark else R.drawable.widget_row_light)
            val primary = ColorProvider(look.textPrimary)
            val secondary = ColorProvider(look.textSecondary)

            val compact = h < 120f
            val showBar = !compact && total > 0
            val headerH = if (compact) 0f else if (showBar) 84f else 52f
            val cols = if (w >= 250f) 2 else 1
            val rowH = 38f
            val rowsFit = ((h - 28f - headerH) / rowH).toInt().coerceIn(0, 6)
            val shown = if (compact) emptyList() else pinned.take(rowsFit * cols)

            Box(
                GlanceModifier.fillMaxSize().background(bg).cornerRadius(28.dp),
            ) {
                Column(GlanceModifier.fillMaxSize().padding(14.dp)) {
                    Column(GlanceModifier.fillMaxWidth().clickable(actionStartActivity<MainActivity>())) {
                        if (compact) {
                            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    context.getString(R.string.files_local),
                                    style = TextStyle(color = primary, fontSize = 15.sp, fontWeight = FontWeight.Medium),
                                )
                            }
                            if (total > 0) Text(
                                context.getString(R.string.storage_free, formatSize(free), formatSize(total)),
                                maxLines = 2,
                                style = TextStyle(color = secondary, fontSize = 12.sp),
                            )
                        } else {
                            Text(
                                context.getString(R.string.files_local),
                                style = TextStyle(color = primary, fontSize = 16.sp, fontWeight = FontWeight.Medium),
                            )
                            if (total > 0) {
                                Spacer(GlanceModifier.height(4.dp))
                                Text(
                                    context.getString(R.string.storage_free, formatSize(free), formatSize(total)),
                                    maxLines = 1,
                                    style = TextStyle(color = secondary, fontSize = 13.sp),
                                )
                            }
                            if (showBar) {
                                Spacer(GlanceModifier.height(10.dp))
                                LinearProgressIndicator(
                                    progress = 1f - free.toFloat() / total,
                                    modifier = GlanceModifier.fillMaxWidth(),
                                    color = ColorProvider(look.accent),
                                    backgroundColor = ColorProvider(look.track),
                                )
                            }
                        }
                    }
                    if (shown.isNotEmpty()) {
                        Spacer(GlanceModifier.height(10.dp))
                        shown.chunked(cols).forEach { line ->
                            Row(GlanceModifier.fillMaxWidth().padding(vertical = 3.dp)) {
                                line.forEachIndexed { i, path ->
                                    if (i > 0) Spacer(GlanceModifier.width(6.dp))
                                    Box(
                                        GlanceModifier
                                            .defaultWeight()
                                            .background(rowBg)
                                            .padding(horizontal = 12.dp, vertical = 8.dp)
                                            .clickable(actionStartActivity<MainActivity>(actionParametersOf(OpenPathKey to path))),
                                    ) {
                                        Text(
                                            path.trimEnd('/').substringAfterLast('/').ifEmpty { path },
                                            maxLines = 1,
                                            style = TextStyle(color = primary, fontSize = 13.sp),
                                        )
                                    }
                                }
                                if (line.size < cols) {
                                    Spacer(GlanceModifier.width(6.dp))
                                    Spacer(GlanceModifier.defaultWeight())
                                }
                            }
                        }
                    } else if (!compact && pinned.isEmpty() && h >= 170f) {
                        Spacer(GlanceModifier.height(10.dp))
                        Text(
                            context.getString(R.string.widget_hint),
                            maxLines = 3,
                            style = TextStyle(color = secondary, fontSize = 12.sp),
                        )
                    }
                }
            }
        }
    }
}

/** Цвета и фон виджета, посчитанные из тех же настроек, что и тема приложения. */
private class WidgetLook(
    val dark: Boolean,
    val design: DesignStyle,
    val blobs: List<Color>,
    val accent: Color,
) {
    val textPrimary = if (dark) Color(0xFFF2F3F8) else Color(0xFF14182A)
    val textSecondary = if (dark) Color(0xFFB4BCCD) else Color(0xFF4A557A)
    val track = if (dark) Color(0x33FFFFFF) else Color(0x332A3A7A)

    fun background(context: Context, wDp: Float, hDp: Float): Bitmap {
        val density = context.resources.displayMetrics.density
        // Картинка для RemoteViews ограничена по памяти: держим длинную сторону не больше ~720 px.
        val f = minOf(1f, 720f / (max(wDp, hDp) * density))
        val s = density * f
        val w = (wDp * s).toInt().coerceAtLeast(2)
        val h = (hDp * s).toInt().coerceAtLeast(2)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val radius = 28f * s
        val shape = RectF(0f, 0f, w.toFloat(), h.toFloat())
        val clip = android.graphics.Path().apply { addRoundRect(shape, radius, radius, android.graphics.Path.Direction.CW) }
        c.clipPath(clip)

        val base = if (dark) Color(0xFF151722) else Color(0xFFF3F0F7)
        val baseAlpha = when (design) {
            DesignStyle.LiquidGlass -> 0.68f
            DesignStyle.SoftClay -> 1f
            else -> 0.92f
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = base.copy(alpha = baseAlpha).toArgb()
        c.drawRect(shape, paint)

        val long = max(w, h).toFloat()
        val blobAlpha = (if (dark) 0.50f else 0.60f) * (if (design == DesignStyle.LiquidGlass) 0.8f else 1f)
        val spots = listOf(0.12f to 0.10f, 0.95f to 0.40f, 0.40f to 1.05f)
        blobs.take(3).forEachIndexed { i, col ->
            val (px, py) = spots[i]
            paint.shader = RadialGradient(
                px * w, py * h, long * 0.75f,
                intArrayOf(col.copy(alpha = blobAlpha).toArgb(), col.copy(alpha = 0f).toArgb()),
                null, Shader.TileMode.CLAMP,
            )
            c.drawRect(shape, paint)
        }

        // Стеклянная заливка: светлее сверху, мягкий блик по диагонали у Liquid Glass.
        paint.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(),
            if (dark) Color.White.copy(alpha = 0.12f).toArgb() else Color.White.copy(alpha = 0.55f).toArgb(),
            if (dark) Color.White.copy(alpha = 0.03f).toArgb() else Color.White.copy(alpha = 0.25f).toArgb(),
            Shader.TileMode.CLAMP,
        )
        c.drawRect(shape, paint)
        if (design == DesignStyle.LiquidGlass) {
            paint.shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(Color.White.copy(alpha = 0.22f).toArgb(), Color.Transparent.toArgb(), Color.White.copy(alpha = 0.10f).toArgb()),
                floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP,
            )
            c.drawRect(shape, paint)
        }

        // Контур: на светлой теме белый блик не виден, поэтому там линия цвета теней.
        paint.shader = null
        paint.style = Paint.Style.STROKE
        val stroke = 1.4f * s
        paint.strokeWidth = stroke
        paint.color = (if (dark) Color(0x40FFFFFF) else Color(0x332A3A7A)).toArgb()
        val inset = stroke / 2f
        c.drawRoundRect(RectF(inset, inset, w - inset, h - inset), radius - inset, radius - inset, paint)
        return bmp
    }

    companion object {
        fun of(context: Context, settings: AppSettings): WidgetLook {
            val dark = when (settings.themeMode) {
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
                ThemeMode.System -> (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
                ThemeMode.Schedule -> {
                    val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
                    val from = settings.darkFromHour
                    val to = settings.darkToHour
                    if (from == to) false else if (from > to) hour >= from || hour < to else hour in from until to
                }
            }
            val useDynamic = settings.palette == PaletteId.Dynamic && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            val blobs: List<Color> = if (useDynamic) {
                val s = if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                listOf(s.primary, s.tertiary, s.secondary)
            } else {
                val spec = if (settings.palette == PaletteId.Custom) {
                    settings.customPalettes.firstOrNull { it.id == settings.customPaletteId }?.let { paletteFromColors(it.colors) }
                        ?: Palettes.spec(PaletteId.Aurora)
                } else Palettes.spec(settings.palette)
                if (dark) spec.blobsDark else spec.blobsLight
            }
            val accent = accentColor(settings.accent, dark) ?: blobs.first()
            return WidgetLook(dark, settings.designStyle, blobs, accent)
        }
    }
}

class StorageWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StorageWidget()
}

private val OpenPathKey = ActionParameters.Key<String>("open_path")
