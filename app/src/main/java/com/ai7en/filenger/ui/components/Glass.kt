package com.ai7en.filenger.ui.components

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import com.ai7en.filenger.data.StatusStyle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource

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
private fun DrawScope.blob(color: Color, center: Offset, radius: Float) {
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0f to color.copy(alpha = 0.80f),
                0.35f to color.copy(alpha = 0.45f),
                0.70f to color.copy(alpha = 0.14f),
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
    val hazeState = remember { HazeState() }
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
                        blob(glass.blobs[0], Offset(w * 0.08f, h * 0.10f), w * 0.95f)
                        blob(glass.blobs[1], Offset(w * 0.98f, h * 0.45f), w * 0.85f)
                        blob(glass.blobs[2], Offset(w * 0.05f, h * 0.92f), w * 0.95f)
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
    blur: Boolean = true,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val glass = LocalGlass.current
    val hazeState = LocalHazeState.current
    val primary = MaterialTheme.colorScheme.primary
    val fill = when {
        highlight -> androidx.compose.ui.graphics.lerp(glass.fill, primary.copy(alpha = 0.30f), 0.6f)
        strong -> glass.fillStrong
        else -> glass.fill
    }
    val background = MaterialTheme.colorScheme.background

    val useBlur = blur && hazeState != null && blurSupported

    // Платформенная тень просвечивает сквозь полупрозрачную заливку и рисует внутри карточки
    // прямоугольную полосу. Под блюром лежит непрозрачная подложка, и тень не видна,
    // поэтому тень оставляем только там, а у обычных строк её нет.
    var m = if (useBlur) {
        modifier.shadow(10.dp, shape, ambientColor = glass.shadow, spotColor = glass.shadow)
    } else {
        modifier
    }.clip(shape)
    m = if (useBlur && hazeState != null) {
        m.hazeEffect(
            state = hazeState,
            style = HazeStyle(
                backgroundColor = background,
                tint = HazeTint(fill),
                blurRadius = 24.dp,
                noiseFactor = 0.04f,
            ),
        )
    } else {
        m.background(fill)
    }
    m = m.border(
        BorderStroke(if (highlight) 1.5.dp else 1.dp, if (highlight) Brush.linearGradient(listOf(primary.copy(alpha = 0.9f), primary.copy(alpha = 0.4f))) else Brush.linearGradient(listOf(glass.strokeBright, glass.stroke))),
        shape,
    )
    if (onClick != null || onLongClick != null) {
        m = m.combinedClickable(onClick = { onClick?.invoke() }, onLongClick = onLongClick)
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
                        Modifier.matchParentSize().hazeEffect(
                            state = hazeState,
                            style = HazeStyle(backgroundColor = background, tint = HazeTint(background.copy(alpha = 0.25f)), blurRadius = 22.dp, noiseFactor = 0f),
                        ) {
                            progressive = HazeProgressive.verticalGradient(startIntensity = 1f, endIntensity = 0f)
                        },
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
                m.hazeEffect(
                    state = hazeState,
                    style = HazeStyle(backgroundColor = background, tint = HazeTint(glass.fill), blurRadius = 24.dp, noiseFactor = 0.04f),
                )
            } else {
                m.background(background.copy(alpha = 0.9f))
            }
            Box(m.border(BorderStroke(1.dp, Brush.verticalGradient(listOf(Color.Transparent, glass.strokeBright.copy(alpha = 0.5f)))), shape))
        }
    }
}
