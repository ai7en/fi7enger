package com.ai7en.filenger.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.layout
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ai7en.filenger.data.DesignStyle
import com.ai7en.filenger.ui.theme.LocalGlass

/** Палитра неоморфной темы «Рельеф»: фон и поверхности одного цвета, форму задают две тени. */
object ReliefPalette {
    val bgLight = Color(0xFFE9EAEE)
    val bgDark = Color(0xFF23262C)
    val textLight = Color(0xFF1B1B1F)
    val textDark = Color(0xFFE6E8EE)
    val shadowLight = Color(0xFFB4B9C6)
    val highlightLight = Color(0xFFFFFFFF)
    val shadowDark = Color(0xFF15171B)
    val highlightDark = Color(0xFF30343C)
}

/** Включена ли сейчас тема «Рельеф» (светлая Relief или тёмная ReliefNight). */
@Composable
fun isRelief(): Boolean = LocalGlass.current.design == DesignStyle.Relief

@Composable
private fun reliefIsDark(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

private fun Outline.toPath(): Path = when (this) {
    is Outline.Rectangle -> Path().apply { addRect(rect) }
    is Outline.Rounded -> Path().apply { addRoundRect(roundRect) }
    is Outline.Generic -> path
}

private fun DrawScope.shapePath(shape: Shape): Path = shape.createOutline(size, layoutDirection, this).toPath()

private fun reliefPaint(fill: Color, radiusPx: Float, dx: Float, dy: Float, shadow: Color): Paint = Paint().apply {
    asFrameworkPaint().apply {
        isAntiAlias = true
        color = fill.toArgb()
        setShadowLayer(radiusPx, dx, dy, shadow.toArgb())
    }
}

/**
 * Выпуклая поверхность: тёмная тень справа-снизу и светлая слева-сверху, форма залита цветом фона.
 * Работает с API 28+, ниже тени не рисуются (поверхность остаётся плоской).
 * Вокруг элемента нужен запас не меньше radius + shift; родитель с clip эту тень обрежет.
 */
@Composable
fun Modifier.reliefShadow(shape: Shape, large: Boolean = true, fill: Color? = null): Modifier {
    val bg = MaterialTheme.colorScheme.background
    val dark = reliefIsDark()
    val dk = if (dark) ReliefPalette.shadowDark else ReliefPalette.shadowLight
    val lt = if (dark) ReliefPalette.highlightDark else ReliefPalette.highlightLight
    return reliefShadowColors(shape, fill ?: bg, dk, lt, if (large) 12.dp else 6.dp, if (large) 6.dp else 3.dp)
}

fun Modifier.reliefShadowColors(shape: Shape, bg: Color, dark: Color, light: Color, radius: Dp, shift: Dp): Modifier =
    this.drawBehind {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return@drawBehind
        val path = shapePath(shape)
        val r = radius.toPx()
        val s = shift.toPx()
        drawIntoCanvas { canvas ->
            canvas.drawPath(path, reliefPaint(bg, r, s, s, dark))
            canvas.drawPath(path, reliefPaint(bg, r, -s, -s, light))
        }
    }.clip(shape).background(bg)

/**
 * Вдавленная поверхность (нажатая кнопка, выбранный элемент, поля ввода, дорожки): внутренняя тень.
 * Кольцо «большой прямоугольник минус форма» заливается цветом фона, а не чёрным,
 * иначе по сглаженному краю клипа появляется тёмная обводка.
 */
@Composable
fun Modifier.reliefInset(shape: Shape, radius: Dp = 5.dp, shift: Dp = 3.dp): Modifier {
    val bg = MaterialTheme.colorScheme.background
    val dark = reliefIsDark()
    val dk = if (dark) ReliefPalette.shadowDark else ReliefPalette.shadowLight
    val lt = if (dark) ReliefPalette.highlightDark else ReliefPalette.highlightLight
    return this.clip(shape).background(bg).drawWithContent {
        drawContent()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return@drawWithContent
        val inner = shapePath(shape)
        val ext = 64.dp.toPx()
        val ring = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(-ext, -ext, size.width + ext, size.height + ext))
            addPath(inner)
        }
        val r = radius.toPx()
        val s = shift.toPx()
        clipPath(inner) {
            drawIntoCanvas { canvas ->
                canvas.drawPath(ring, reliefPaint(bg, r, s, s, dk))
                canvas.drawPath(ring, reliefPaint(bg, r, -s, -s, lt))
            }
        }
    }
}

/** Выпуклая поверхность, которая при нажатии становится вдавленной. */
@Composable
fun Modifier.reliefButtonSurface(shape: Shape, pressed: Boolean, large: Boolean = false): Modifier =
    if (pressed) this.reliefInset(shape) else this.reliefShadow(shape, large)

/** Слайдер приложения: в «Рельефе» вдавленная дорожка и выпуклый бегунок, иначе обычный Material. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun GlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    if (!isRelief()) {
        androidx.compose.material3.Slider(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier,
            valueRange = valueRange,
            onValueChangeFinished = onValueChangeFinished,
            colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = scheme.primary, activeTrackColor = scheme.primary),
        )
        return
    }
    androidx.compose.material3.Slider(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.padding(vertical = 8.dp),
        valueRange = valueRange,
        onValueChangeFinished = onValueChangeFinished,
        thumb = { Box(Modifier.size(28.dp).reliefShadow(CircleShape, large = false)) },
        track = { st: SliderState ->
            val fraction = ((st.value - st.valueRange.start) / (st.valueRange.endInclusive - st.valueRange.start)).coerceIn(0f, 1f)
            Box(Modifier.fillMaxWidth().height(12.dp).reliefInset(CircleShape)) {
                Box(Modifier.align(Alignment.CenterStart).padding(horizontal = 3.dp).fillMaxWidth(fraction).height(6.dp).clip(CircleShape).background(scheme.primary))
            }
        },
    )
}

/**
 * Прокручиваемые ряды обрезают содержимое по своим границам и режут тени. Модификатор расширяет область
 * на [h]/[v] во все стороны, а размер для родителя оставляет прежним: внутри ряда нужен такой же padding.
 */
fun Modifier.reliefBleed(h: Dp, v: Dp): Modifier = this.layout { measurable, c ->
    val hp = h.roundToPx()
    val vp = v.roundToPx()
    val w = if (c.hasBoundedWidth) c.maxWidth + 2 * hp else c.minWidth
    val p = measurable.measure(androidx.compose.ui.unit.Constraints(minWidth = w, maxWidth = w, minHeight = 0, maxHeight = androidx.compose.ui.unit.Constraints.Infinity))
    layout(if (c.hasBoundedWidth) c.maxWidth else p.width, (p.height - 2 * vp).coerceAtLeast(0)) { p.place(-hp, -vp) }
}
