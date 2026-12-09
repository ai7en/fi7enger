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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ai7en.filenger.ui.theme.LocalGlass
import dev.chrisbanes.haze.HazeState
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

private fun Modifier.blob(color: Color, size: Dp): Modifier =
    this.size(size)
        .then(if (blurSupported) Modifier.blur(70.dp) else Modifier)
        .background(Brush.radialGradient(listOf(color.copy(alpha = 0.75f), Color.Transparent)), CircleShape)

/** Mesh-фон: цветные пятна на подложке, одновременно источник размытия для стеклянных карточек. */
@Composable
fun GlassBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val glass = LocalGlass.current
    val hazeState = remember { HazeState() }
    CompositionLocalProvider(LocalHazeState provides hazeState) {
        Box(modifier.fillMaxSize()) {
            Box(
                Modifier.fillMaxSize()
                    .hazeSource(hazeState)
                    .background(MaterialTheme.colorScheme.background),
            ) {
                Box(Modifier.align(Alignment.TopStart).offset((-90).dp, (-50).dp).blob(glass.blobs[0], 360.dp))
                Box(Modifier.align(Alignment.CenterEnd).offset(100.dp, (-60).dp).blob(glass.blobs[1], 320.dp))
                Box(Modifier.align(Alignment.BottomStart).offset((-70).dp, 60.dp).blob(glass.blobs[2], 340.dp))
            }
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
    blur: Boolean = true,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val glass = LocalGlass.current
    val hazeState = LocalHazeState.current
    val fill = if (strong) glass.fillStrong else glass.fill
    val background = MaterialTheme.colorScheme.background

    var m = modifier
        .shadow(10.dp, shape, ambientColor = glass.shadow, spotColor = glass.shadow)
        .clip(shape)
    m = if (blur && hazeState != null && blurSupported) {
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
    m = m.border(BorderStroke(1.dp, Brush.linearGradient(listOf(glass.strokeBright, glass.stroke))), shape)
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
