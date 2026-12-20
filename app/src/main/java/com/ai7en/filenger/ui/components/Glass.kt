package com.ai7en.filenger.ui.components

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import com.ai7en.filenger.data.DesignStyle
import com.ai7en.filenger.data.StatusStyle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ai7en.filenger.ui.theme.LocalGlass
import com.ai7en.filenger.ui.theme.LocalGlassTint
import com.ai7en.filenger.ui.theme.LocalSimpleGlass
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeSourceRetention
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.hazeGlass
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/** Общее состояние Haze: всё, что помечено [glassSource], размывается за карточками. */
/** Контур стеклянных элементов: на светлой теме белый блик невидим, поэтому контур там ровный. */
@Composable
fun glassEdge(): Brush {
    val glass = LocalGlass.current
    val light = MaterialTheme.colorScheme.background.luminance() > 0.5f
    return if (light && glass.design != DesignStyle.SoftClay) Brush.linearGradient(listOf(glass.stroke.copy(alpha = glass.stroke.alpha * 0.75f), glass.stroke))
    else Brush.linearGradient(listOf(glass.strokeBright, glass.stroke))
}

val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }

private val blurSupported get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** Помечает содержимое как фон, который просвечивает (размытым) сквозь стеклянные карточки. */
@Composable
fun Modifier.glassSource(): Modifier {
    val state = LocalHazeState.current ?: return this
    return this.hazeSource(state)
}

/**
 * Рисует мягкое цветное пятно радиальным градиентом сразу на весь холст.
 * Размытие слоя (Modifier.blur) здесь не нужно: градиент и так плавно уходит в прозрачность,
 * а блюр по границам слоя давал на фоне прямоугольные «ступеньки».
 */
private fun DrawScope.blob(color: Color, center: Offset, radius: Float, boost: Float = 1f) {
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0f to color.copy(alpha = (0.80f * boost).coerceAtMost(1f)),
                0.35f to color.copy(alpha = (0.45f * boost).coerceAtMost(1f)),
                0.70f to color.copy(alpha = (0.14f * boost).coerceAtMost(1f)),
                1f to Color.Transparent,
            ),
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
}

/** Mesh-фон: цветные пятна на подложке, одновременно источник размытия для стеклянных карточек. */
@Composable
fun GlassBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val glass = LocalGlass.current
    val hazeState = rememberHazeState()
    val gradients = com.ai7en.filenger.ui.theme.LocalGradients.current
    val base = MaterialTheme.colorScheme.background.let {
        if (gradients || glass.design == DesignStyle.Relief) it else androidx.compose.ui.graphics.lerp(it, glass.blobs[0], 0.10f)
    }
    CompositionLocalProvider(LocalHazeState provides hazeState) {
        Box(modifier.fillMaxSize()) {
            Box(
                Modifier.fillMaxSize()
                    .hazeSource(hazeState)
                    .background(base)
                    .drawBehind {
                        val w = size.width
                        val h = size.height
                        run {
                            // У Soft Clay пятна палитры еле заметны, но фон всё равно «окрашен» выбранной гаммой.
                            val boost = when (glass.design) {
                                DesignStyle.LiquidGlass -> 1.4f
                                DesignStyle.SoftClay -> 0.35f
                                else -> 1f
                            }
                            if (gradients) {
                                blob(glass.blobs[0], Offset(w * 0.08f, h * 0.10f), w * 0.95f, boost)
                                blob(glass.blobs[1], Offset(w * 0.98f, h * 0.45f), w * 0.85f, boost)
                                blob(glass.blobs[2], Offset(w * 0.05f, h * 0.92f), w * 0.95f, boost)
                            }
                        }
                    },
            )
            content()
        }
    }
}

/**
 * Стеклянная карточка: размытие фона (Haze, Android 12+), полупрозрачная заливка,
 * градиентная обводка и мягкая тень. [blur] = false — для элементов списка (дёшево).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    strong: Boolean = false,
    highlight: Boolean = false,
    interactionSource: MutableInteractionSource? = null,
    blur: Boolean = true,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val glass = LocalGlass.current
    val hazeState = LocalHazeState.current
    val primary = MaterialTheme.colorScheme.primary
    val background = MaterialTheme.colorScheme.background
    val design = glass.design
    val clay = design == DesignStyle.SoftClay
    val liquid = design == DesignStyle.LiquidGlass
    val fill = when {
        highlight && !clay -> androidx.compose.ui.graphics.lerp(glass.fill, primary.copy(alpha = 0.30f), 0.6f)
        strong -> glass.fillStrong
        else -> glass.fill
    }
    val simple = LocalSimpleGlass.current
    val tintAlpha = LocalGlassTint.current
    val useBlur = blur && hazeState != null && blurSupported && !clay && !simple
    if (design == DesignStyle.Relief) {
        // Рельеф: панели выпуклые и непрозрачные, выбранная строка вдавлена (плюс контур для тех, кто не различает тени).
        var r = if (highlight) Modifier.reliefInset(shape) else Modifier.reliefShadow(shape, large = blur)
        if (highlight) r = r.border(BorderStroke(1.5.dp, primary.copy(alpha = 0.55f)), shape)
        var rm = modifier.then(r)
        if (onClick != null || onLongClick != null) {
            val src = interactionSource ?: remember { MutableInteractionSource() }
            rm = rm.combinedClickable(
                interactionSource = src,
                indication = LocalIndication.current,
                onClick = { onClick?.invoke() },
                onLongClick = onLongClick,
            )
        }
        Column(rm.padding(contentPadding), content = content)
        return
    }

    // Платформенная тень просвечивает сквозь полупрозрачную заливку и рисует внутри карточки
    // прямоугольную полосу. Под блюром лежит непрозрачная подложка, и тень не видна,
    // поэтому тень оставляем только там (и у непрозрачного Soft Clay), а у обычных строк её нет.
    var m = when {
        clay -> if (highlight) modifier else modifier.shadow(9.dp, shape, ambientColor = glass.shadow, spotColor = glass.shadow)
        useBlur -> modifier.shadow(if (liquid) 14.dp else 10.dp, shape, ambientColor = glass.shadow, spotColor = glass.shadow)
        else -> modifier
    }.clip(shape)
    m = when {
        clay -> m.background(
            if (highlight) com.ai7en.filenger.ui.theme.fillBrush(androidx.compose.ui.graphics.lerp(glass.fill, Color.Black, 0.35f), glass.fill)
            else com.ai7en.filenger.ui.theme.fillBrush(glass.fillStrong, glass.fill),
        )
        // Liquid Glass на Haze 2: настоящее преломление фона, блики и хроматическая аберрация на краях.
        useBlur && hazeState != null && liquid -> m.hazeGlass(
            input = HazeInput.Sources(state = hazeState, retention = HazeSourceRetention.ClearWhenUnavailable),
            // Прозрачное стекло без размытия: фон видно сквозь панель, на краях он преломляется.
            // Лёгкая тонировка нужна только для читаемости текста поверх списка.
            style = GlassStyle.clear.then {
                // На светлой теме тонировка цветом фона делала карточку невидимой: берём белую.
                tint(
                    if (background.luminance() > 0.5f) Color.White.copy(alpha = (tintAlpha + 0.28f).coerceAtMost(0.75f))
                    else background.copy(alpha = tintAlpha),
                )
                shape(shape as? RoundedCornerShape ?: RoundedCornerShape(28.dp))
                specularIntensity(0.6f)
                chromaticAberrationStrength(0f)
            },
        )
        useBlur && hazeState != null -> m.glassBlur(hazeState, background, fill, 24.dp, 0.04f)
        else -> m.background(fill)
    }
    if (liquid && !useBlur) {
        // Зеркальный блик сверху и мягкая «линза» по диагонали.
        m = m.background(
            Brush.linearGradient(
                0f to Color.White.copy(alpha = 0.20f),
                0.5f to Color.Transparent,
                1f to Color.White.copy(alpha = 0.08f),
            ),
        )
    }
    val light = background.luminance() > 0.5f
    val borderBrush = when {
        highlight -> Brush.linearGradient(listOf(primary.copy(alpha = 0.9f), primary.copy(alpha = 0.4f)))
        // Светлая тема: белый блик на светлом фоне невидим, поэтому контур идёт одним тоном с лёгким перепадом яркости.
        light && !clay -> Brush.linearGradient(listOf(glass.stroke.copy(alpha = glass.stroke.alpha * 0.75f), glass.stroke))
        liquid -> Brush.linearGradient(listOf(glass.strokeBright, glass.stroke, glass.strokeBright.copy(alpha = 0.55f)))
        clay -> Brush.linearGradient(listOf(glass.strokeBright, Color.Transparent, glass.stroke))
        else -> Brush.linearGradient(listOf(glass.strokeBright, glass.stroke))
    }
    m = m.border(BorderStroke(if (highlight) 1.5.dp else if (liquid) 1.2.dp else 1.dp, borderBrush), shape)
    if (onClick != null || onLongClick != null) {
        val src = interactionSource ?: remember { MutableInteractionSource() }
        m = m.combinedClickable(
            interactionSource = src,
            indication = LocalIndication.current,
            onClick = { onClick?.invoke() },
            onLongClick = onLongClick,
        )
    }
    Column(m.padding(contentPadding), content = content)
}

@Composable
fun GlassPill(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val glass = LocalGlass.current
    val relief = glass.design == DesignStyle.Relief
    Box(
        modifier
            .then(if (relief && selected) Modifier.reliefInset(CircleShape) else Modifier)
            .clip(CircleShape)
            .background(if (selected && !relief) glass.fillStrong else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) { content() }
}

val LocalStatusStyle = staticCompositionLocalOf { StatusStyle.Fade }

/**
 * Слой под системной строкой состояния. Fade: размытие списка, плавно исчезающее вниз (прогрессивный блюр
 * на Android 13+, обычный на 12, на старых версиях лёгкая тонировка). Panel: одна скруглённая стеклянная
 * плашка под строкой состояния, шапкой и вкладками. [panelHeight] — высота шапки вместе со статус-баром.
 */
@Composable
fun StatusBarGlass(panelHeight: Dp, modifier: Modifier = Modifier) {
    val background = MaterialTheme.colorScheme.background
    val glass = LocalGlass.current
    val hazeState = LocalHazeState.current
    val canBlur = hazeState != null && blurSupported && !LocalSimpleGlass.current && glass.design != DesignStyle.Relief
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    when (LocalStatusStyle.current) {
        StatusStyle.Fade -> {
            val h = statusTop + 36.dp
            Box(modifier.fillMaxWidth().height(h)) {
                if (canBlur && hazeState != null && glass.design != DesignStyle.LiquidGlass) {
                    Box(
                        Modifier.matchParentSize().glassBlur(
                            hazeState, background, background.copy(alpha = 0.25f), 22.dp, 0f,
                            HazeProgressive.verticalGradient(startIntensity = 1f, endIntensity = 0f),
                        ),
                    )
                }
                Box(
                    Modifier.matchParentSize().background(
                        Brush.verticalGradient(
                            0f to background.copy(alpha = if (canBlur) 0.45f else 0.85f),
                            0.6f to background.copy(alpha = if (canBlur) 0.18f else 0.55f),
                            1f to Color.Transparent,
                        ),
                    ),
                )
            }
        }
        StatusStyle.Panel -> {
            val shape = RoundedCornerShape(bottomStart = 30.dp, bottomEnd = 30.dp)
            var m = modifier.fillMaxWidth().height(panelHeight + 6.dp).clip(shape)
            m = if (canBlur && hazeState != null) {
                m.glassBlur(hazeState, background, glass.fill, 24.dp, 0.04f)
            } else {
                m.background(background.copy(alpha = 0.9f))
            }
            Box(m.border(BorderStroke(1.dp, Brush.verticalGradient(listOf(Color.Transparent, glass.strokeBright.copy(alpha = 0.5f)))), shape))
        }
    }
}


/** Размытие содержимого, помеченного glassSource (Haze 2.x). */
private fun Modifier.glassBlur(
    state: HazeState,
    background: Color,
    tint: Color,
    radius: Dp,
    noise: Float,
    progressive: HazeProgressive? = null,
): Modifier = hazeBlur(
    input = HazeInput.Sources(state = state, retention = HazeSourceRetention.ClearWhenUnavailable),
    style = HazeBlurStyle {
        backgroundColor(background)
        colorEffects(listOf(HazeColorEffect.tint(tint)))
        blurRadius(radius)
        noiseFactor(noise)
        progressive(progressive)
    },
)

/**
 * Поверхность всплывающих панелей (меню): повторяет карточку выбранного дизайна — блюр на Soft Glass,
 * линза на Liquid Glass, матовая глина на Soft Clay. Тень скруглена по форме панели.
 */
@Composable
fun Modifier.glassPanel(shape: RoundedCornerShape): Modifier {
    val glass = LocalGlass.current
    if (glass.design == DesignStyle.Relief) {
        // Выпуклая панель с вдавленным «лотком» внутри: пункты меню лежат в нём выпуклыми плашками.
        return this.reliefShadow(shape, large = true).padding(8.dp).reliefInset(RoundedCornerShape(18.dp))
    }
    val hazeState = LocalHazeState.current
    val scheme = MaterialTheme.colorScheme
    val background = scheme.background
    val clay = glass.design == DesignStyle.SoftClay
    val liquid = glass.design == DesignStyle.LiquidGlass
    val useBlur = hazeState != null && blurSupported && !clay && !LocalSimpleGlass.current
    val light = background.luminance() > 0.5f
    val tintAlpha = LocalGlassTint.current
    val shadowColor = glass.shadow.copy(alpha = maxOf(glass.shadow.alpha, if (light) 0.30f else 0.55f))
    // Собственная скруглённая тень рисуется только снаружи панели, поэтому не просвечивает через стекло.
    var m = this.drawBehind {
        val r = shape.topStart.toPx(size, this)
        val path = androidx.compose.ui.graphics.Path().apply {
            addRoundRect(androidx.compose.ui.geometry.RoundRect(0f, 0f, size.width, size.height, r, r))
        }
        clipPath(path, androidx.compose.ui.graphics.ClipOp.Difference) {
            drawIntoCanvas { canvas ->
                val paint = androidx.compose.ui.graphics.Paint().apply {
                    asFrameworkPaint().apply {
                        isAntiAlias = true
                        color = android.graphics.Color.argb(255, 0, 0, 0)
                        setShadowLayer(14.dp.toPx(), 0f, 5.dp.toPx(), shadowColor.toArgb())
                    }
                }
                canvas.drawRoundRect(0f, 0f, size.width, size.height, r, r, paint)
            }
        }
    }.clip(shape)
    m = when {
        clay -> m.background(com.ai7en.filenger.ui.theme.fillBrush(glass.fillStrong, glass.fill))
        useBlur && hazeState != null && liquid -> m.hazeGlass(
            input = HazeInput.Sources(state = hazeState, retention = HazeSourceRetention.ClearWhenUnavailable),
            style = GlassStyle.clear.then {
                tint(
                    if (light) Color.White.copy(alpha = (tintAlpha + 0.40f).coerceAtMost(0.85f))
                    else background.copy(alpha = (tintAlpha + 0.25f).coerceAtMost(0.85f)),
                )
                shape(shape)
                specularIntensity(0.6f)
                chromaticAberrationStrength(0f)
            },
        )
        useBlur && hazeState != null -> m.glassBlur(hazeState, background, glass.fillStrong, 24.dp, 0.04f)
        else -> m.background(
            Brush.linearGradient(listOf(androidx.compose.ui.graphics.lerp(scheme.surface, scheme.primary, 0.12f), scheme.surface)),
        )
    }
    if (liquid && !useBlur) {
        m = m.background(Brush.linearGradient(0f to Color.White.copy(alpha = 0.20f), 0.5f to Color.Transparent, 1f to Color.White.copy(alpha = 0.08f)))
    }
    return m.border(BorderStroke(if (liquid) 1.2.dp else 1.dp, glassEdge()), shape)
}
