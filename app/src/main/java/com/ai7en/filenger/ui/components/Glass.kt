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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ai7en.filenger.ui.theme.LocalGlass
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.hazeGlass
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/** Общее состояние Haze: всё, что помечено [glassSource], размывается за карточками. */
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
    val base = MaterialTheme.colorScheme.background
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
                            blob(glass.blobs[0], Offset(w * 0.08f, h * 0.10f), w * 0.95f, boost)
                            blob(glass.blobs[1], Offset(w * 0.98f, h * 0.45f), w * 0.85f, boost)
                            blob(glass.blobs[2], Offset(w * 0.05f, h * 0.92f), w * 0.95f, boost)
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
    val useBlur = blur && hazeState != null && blurSupported && !clay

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
            if (highlight) Brush.linearGradient(listOf(androidx.compose.ui.graphics.lerp(glass.fill, Color.Black, 0.35f), glass.fill))
            else Brush.linearGradient(listOf(glass.fillStrong, glass.fill)),
        )
        // Liquid Glass на Haze 2: настоящее преломление фона, блики и хроматическая аберрация на краях.
        useBlur && hazeState != null && liquid -> m.hazeGlass(
            input = HazeInput.Sources(state = hazeState),
            style = GlassStyle {
                backgroundColor(background)
                tint(fill)
                shape(shape as? RoundedCornerShape ?: RoundedCornerShape(28.dp))
                specularIntensity(0.6f)
                chromaticAberrationStrength(0.2f)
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
    val borderBrush = when {
        highlight -> Brush.linearGradient(listOf(primary.copy(alpha = 0.9f), primary.copy(alpha = 0.4f)))
        liquid -> Brush.linearGradient(listOf(glass.strokeBright, glass.stroke, glass.strokeBright.copy(alpha = 0.55f)))
        clay -> Brush.linearGradient(listOf(glass.strokeBright, Color.Transparent, glass.stroke))
        else -> Brush.linearGradient(listOf(glass.strokeBright, glass.stroke))
    }
    m = m.border(BorderStroke(if (highlight) 1.5.dp else if (liquid) 1.2.dp else 1.dp, borderBrush), shape)
    if (liquid && !useBlur) m = m.liquidRim(shape)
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
    Box(
        modifier
            .clip(CircleShape)
            .background(if (selected) glass.fillStrong else Color.Transparent)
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
    val canBlur = hazeState != null && blurSupported
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    when (LocalStatusStyle.current) {
        StatusStyle.Fade -> {
            val h = statusTop + 36.dp
            Box(modifier.fillMaxWidth().height(h)) {
                if (canBlur && hazeState != null) {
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

/**
 * Имитация преломления на краю «жидкого стекла»: цветная кайма (хроматическая аберрация), широкий внутренний
 * блик-мениск и тонкая светлая кромка. Настоящее искажение фона на Android без своего шейдера недоступно.
 */
private fun Modifier.liquidRim(shape: Shape): Modifier = drawWithContent {
    drawContent()
    val outline = shape.createOutline(size, layoutDirection, this)
    val path = Path().apply {
        when (outline) {
            is Outline.Rectangle -> addRect(outline.rect)
            is Outline.Rounded -> addRoundRect(outline.roundRect)
            is Outline.Generic -> addPath(outline.path)
        }
    }
    val px = 1.dp.toPx()
    translate(-1.3f * px, -1.3f * px) { drawPath(path, Color(0x6630E0FF), style = Stroke(1.4f * px)) }
    translate(1.3f * px, 1.3f * px) { drawPath(path, Color(0x66FF55C8), style = Stroke(1.4f * px)) }
    drawPath(
        path,
        Brush.linearGradient(
            0f to Color.White.copy(alpha = 0.38f),
            0.35f to Color.White.copy(alpha = 0.03f),
            0.65f to Color.White.copy(alpha = 0.03f),
            1f to Color.White.copy(alpha = 0.24f),
        ),
        style = Stroke(9f * px),
    )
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
    input = HazeInput.Sources(state = state),
    style = HazeBlurStyle {
        backgroundColor(background)
        colorEffects(listOf(HazeColorEffect.tint(tint)))
        blurRadius(radius)
        noiseFactor(noise)
        progressive(progressive)
    },
)
