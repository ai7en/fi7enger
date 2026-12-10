package com.ai7en.filenger.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.ai7en.filenger.ui.theme.LocalGlass

/** Кнопка-«таблетка» с градиентом акцентных цветов темы и светлой обводкой. */
@Composable
fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val glass = LocalGlass.current
    val shape = CircleShape
    Box(
        modifier
            .sizeIn(minHeight = 48.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .shadow(8.dp, shape, ambientColor = glass.shadow, spotColor = scheme.primary.copy(alpha = 0.5f))
            .clip(shape)
            .background(Brush.linearGradient(listOf(scheme.primary, scheme.tertiary)))
            .border(BorderStroke(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.1f)))), shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides scheme.onPrimary) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge) { content() }
        }
    }
}

/** Круглая иконка-кнопка: 48 dp зона нажатия, внутри мягкий «стеклянный» кружок. */
@Composable
fun GlassIconButton(
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = Color.Unspecified,
) {
    val glass = LocalGlass.current
    Box(
        modifier
            .size(48.dp)
            .clip(CircleShape)
            .alpha(if (enabled) 1f else 0.4f)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(glass.fillStrong, glass.fill)))
                .border(BorderStroke(1.dp, Brush.linearGradient(listOf(glass.strokeBright, glass.stroke))), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription, Modifier.size(20.dp), tint = if (tint == Color.Unspecified) LocalContentColor.current else tint)
        }
    }
}

/** Иконка в цветной плитке с градиентом: так значки типов файлов и пунктов меню выглядят одной семьёй. */
@Composable
fun GlassIconTile(icon: ImageVector, tint: Color, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val shape = RoundedCornerShape(size * 0.32f)
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(Brush.linearGradient(listOf(tint.copy(alpha = 0.30f), tint.copy(alpha = 0.10f))))
            .border(BorderStroke(1.dp, Brush.linearGradient(listOf(tint.copy(alpha = 0.55f), tint.copy(alpha = 0.12f)))), shape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(size * 0.55f), tint = tint)
    }
}

/** Переключатель в стиле приложения: градиентная дорожка и пружинящий бегунок. */
@Composable
fun GlassSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val glass = LocalGlass.current
    val haptic = LocalHapticFeedback.current
    val thumbOffset by animateDpAsState(if (checked) 22.dp else 0.dp, spring(Spring.DampingRatioMediumBouncy), label = "thumb")
    Box(
        modifier
            .sizeIn(minWidth = 56.dp, minHeight = 48.dp)
            .toggleable(
                value = checked,
                role = Role.Switch,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(it)
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .width(52.dp)
                .height(30.dp)
                .clip(CircleShape)
                .background(
                    if (checked) Brush.horizontalGradient(listOf(scheme.primary, scheme.tertiary))
                    else Brush.horizontalGradient(listOf(glass.fillStrong, glass.fill)),
                )
                .border(BorderStroke(1.dp, Brush.linearGradient(listOf(glass.strokeBright, glass.stroke))), CircleShape),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                Modifier
                    .offset(x = 4.dp + thumbOffset)
                    .size(22.dp)
                    .shadow(4.dp, CircleShape)
                    .clip(CircleShape)
                    .background(if (checked) Color.White else scheme.onSurfaceVariant.copy(alpha = 0.85f)),
            )
        }
    }
}

/** Выпадающее меню: скруглённая панель с градиентной обводкой, как у диалогов. */
@Composable
fun GlassDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val glass = LocalGlass.current
    val surface = MaterialTheme.colorScheme.surface
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        offset = DpOffset(0.dp, 4.dp),
        shape = RoundedCornerShape(24.dp),
        containerColor = surface.copy(alpha = 0.96f),
        tonalElevation = 0.dp,
        shadowElevation = 16.dp,
        border = BorderStroke(1.dp, Brush.linearGradient(listOf(glass.strokeBright, glass.stroke))),
        content = content,
    )
}
