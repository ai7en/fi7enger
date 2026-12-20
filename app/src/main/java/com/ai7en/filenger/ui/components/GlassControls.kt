package com.ai7en.filenger.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import com.ai7en.filenger.data.ButtonStyle
import com.ai7en.filenger.data.IconSet
import com.ai7en.filenger.ui.theme.LocalButtonStyle
import com.ai7en.filenger.ui.theme.LocalIconSet
import com.ai7en.filenger.ui.theme.LocalFlatAccent
import com.ai7en.filenger.ui.theme.LocalGlass

/** Форма кнопок по выбранному набору: капсула, плитка, контур или плоская. Острых углов нет ни в одном. */
internal fun buttonShape(style: ButtonStyle): Shape = when (style) {
    ButtonStyle.Capsule, ButtonStyle.Outline -> CircleShape
    ButtonStyle.Tile -> RoundedCornerShape(16.dp)
    ButtonStyle.Flat -> RoundedCornerShape(12.dp)
}

/** Заливка акцентом: градиент в цветах гаммы или однотонная, если выбран отдельный акцент. */
@Composable
fun accentBrush(): Brush {
    val primary = MaterialTheme.colorScheme.primary
    return if (LocalFlatAccent.current) SolidColor(primary)
    else Brush.linearGradient(listOf(lerp(primary, Color.White, 0.22f), primary))
}

/** Кнопка темы «Рельеф»: выпуклая, при нажатии вдавливается. Вокруг оставлен запас под тени. */
@Composable
private fun ReliefButton(onClick: () -> Unit, modifier: Modifier, enabled: Boolean, content: @Composable () -> Unit) {
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    val shape = buttonShape(LocalButtonStyle.current)
    Box(
        modifier
            .padding(6.dp)
            .sizeIn(minHeight = 48.dp)
            .reliefButtonSurface(shape, pressed)
            .clickable(interactionSource = src, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        // Прозрачность только у содержимого: alpha на всей кнопке обрезает тени по границам элемента.
        Box(Modifier.alpha(if (enabled) 1f else 0.4f)) {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                ProvideTextStyle(MaterialTheme.typography.labelLarge) { content() }
            }
        }
    }
}

/** Основная кнопка: вид зависит от выбранного набора кнопок. */
@Composable
fun GlassButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    if (isRelief()) { ReliefButton(onClick, modifier, enabled, content); return }
    val scheme = MaterialTheme.colorScheme
    val glass = LocalGlass.current
    val style = LocalButtonStyle.current
    val accent = accentBrush()
    val shape = buttonShape(style)
    val raised = style == ButtonStyle.Capsule || style == ButtonStyle.Tile
    Box(
        modifier
            .sizeIn(minHeight = 48.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .then(if (raised) Modifier.shadow(8.dp, shape, ambientColor = glass.shadow, spotColor = scheme.primary.copy(alpha = 0.45f)) else Modifier)
            .clip(shape)
            .then(
                when (style) {
                    ButtonStyle.Outline -> Modifier.border(BorderStroke(1.5.dp, scheme.primary), shape)
                    ButtonStyle.Flat -> Modifier.background(scheme.primary)
                    else -> Modifier
                        .background(accent)
                        .border(BorderStroke(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.1f)))), shape)
                },
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides if (style == ButtonStyle.Outline) scheme.primary else scheme.onPrimary) {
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
    if (isRelief()) {
        val src = remember { MutableInteractionSource() }
        val pressed by src.collectIsPressedAsState()
        Box(
            modifier
                .size(48.dp)
                .clickable(interactionSource = src, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(38.dp).reliefButtonSurface(CircleShape, pressed), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription, Modifier.size(20.dp).alpha(if (enabled) 1f else 0.4f), tint = if (tint == Color.Unspecified) MaterialTheme.colorScheme.onSurface else tint)
            }
        }
        return
    }
    val glass = LocalGlass.current
    val inner = when (LocalButtonStyle.current) {
        ButtonStyle.Capsule, ButtonStyle.Outline -> CircleShape
        ButtonStyle.Tile -> RoundedCornerShape(14.dp)
        ButtonStyle.Flat -> RoundedCornerShape(10.dp)
    }
    val outlined = LocalButtonStyle.current == ButtonStyle.Outline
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
                .clip(inner)
                .then(if (outlined) Modifier else Modifier.background(com.ai7en.filenger.ui.theme.fillBrush(glass.fillStrong, glass.fill)))
                .border(
                    if (outlined) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.8f))
                    else BorderStroke(1.dp, glassEdge()),
                    inner,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (tint == Color.Unspecified) {
                GradientIcon(icon, contentDescription, Modifier.size(20.dp), MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary, flat = MaterialTheme.colorScheme.primary)
            } else {
                Icon(icon, contentDescription, Modifier.size(20.dp), tint = tint)
            }
        }
    }
}

/** Иконка в цветной плитке с градиентом: так значки типов файлов и пунктов меню выглядят одной семьёй. */
@Composable
fun GlassIconTile(icon: ImageVector, tint: Color, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val shape = RoundedCornerShape(size * 0.32f)
    if (isRelief()) {
        Box(modifier.size(size).reliefInset(shape), contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(size * 0.55f), tint = tint)
        }
        return
    }
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(com.ai7en.filenger.ui.theme.fillBrush(tint.copy(alpha = 0.30f), tint.copy(alpha = 0.10f)))
            .border(BorderStroke(1.dp, Brush.linearGradient(listOf(tint.copy(alpha = 0.55f), tint.copy(alpha = 0.12f)))), shape),
        contentAlignment = Alignment.Center,
    ) {
        GradientIcon(icon, null, Modifier.size(size * 0.55f), lerp(tint, Color.White, 0.35f), tint)
    }
}

/** Переключатель в стиле приложения: градиентная дорожка и пружинящий бегунок. */
@Composable
fun GlassSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val accent = accentBrush()
    val glass = LocalGlass.current
    val haptic = LocalHapticFeedback.current
    val thumbOffset by animateDpAsState(if (checked) 22.dp else 0.dp, spring(Spring.DampingRatioMediumBouncy), label = "thumb")
    val relief = isRelief()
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
        if (relief) {
            Box(Modifier.width(52.dp).height(30.dp).reliefInset(CircleShape), contentAlignment = Alignment.CenterStart) {
                Box(
                    Modifier
                        .offset(x = 4.dp + thumbOffset)
                        .size(22.dp)
                        .reliefShadow(CircleShape, large = false, fill = if (checked) scheme.primary else scheme.background),
                )
            }
        } else Box(
            Modifier
                .width(52.dp)
                .height(30.dp)
                .clip(CircleShape)
                .background(
                    if (checked) accent
                    else com.ai7en.filenger.ui.theme.fillBrush(glass.fillStrong, glass.fill),
                )
                .border(BorderStroke(1.dp, glassEdge()), CircleShape),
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

/** Иконка с диагональной градиентной заливкой (двухтоновый значок в общей палитре). */
@Composable
fun GradientIcon(icon: ImageVector, contentDescription: String?, modifier: Modifier = Modifier, from: Color, to: Color, flat: Color = to) {
    if (!com.ai7en.filenger.ui.theme.LocalGradients.current) {
        Icon(icon, contentDescription, modifier, tint = flat)
        return
    }
    Icon(
        icon,
        contentDescription,
        modifier
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                drawRect(Brush.linearGradient(listOf(from, to)), blendMode = BlendMode.SrcIn)
            },
        tint = Color.Black,
    )
}

/** Поле ввода: скруглённое, со стеклянной заливкой и акцентной обводкой при фокусе. */
@Composable
fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    singleLine: Boolean = true,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    trailingIcon: (@Composable () -> Unit)? = null,
    readOnly: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val glass = LocalGlass.current
    if (isRelief()) {
        // Outlined-вариант режет плавающую подпись, поэтому в «Рельефе» это обычный TextField в вдавленной плашке.
        val none = Color.Transparent
        Box(modifier.padding(6.dp).reliefInset(RoundedCornerShape(20.dp))) {
            androidx.compose.material3.TextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth(),
                label = label?.let { { Text(it) } },
                singleLine = singleLine,
                readOnly = readOnly,
                visualTransformation = visualTransformation,
                keyboardOptions = keyboardOptions,
                trailingIcon = trailingIcon,
                colors = androidx.compose.material3.TextFieldDefaults.colors(
                    focusedContainerColor = none, unfocusedContainerColor = none, disabledContainerColor = none, errorContainerColor = none,
                    focusedIndicatorColor = none, unfocusedIndicatorColor = none, disabledIndicatorColor = none, errorIndicatorColor = none,
                    cursorColor = scheme.onSurface,
                ),
            )
        }
        return
    }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        label = label?.let { { Text(it) } },
        singleLine = singleLine,
        readOnly = readOnly,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        trailingIcon = trailingIcon,
        shape = RoundedCornerShape(20.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = glass.fillStrong,
            unfocusedContainerColor = glass.fill,
            focusedBorderColor = scheme.primary,
            unfocusedBorderColor = glass.stroke,
            focusedLabelColor = scheme.primary,
            cursorColor = scheme.primary,
        ),
    )
}

/** Второстепенная кнопка диалога: «таблетка» со стеклянной заливкой и акцентным текстом. */
@Composable
fun GlassTextButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable () -> Unit) {
    if (isRelief()) { ReliefButton(onClick, modifier, enabled, content); return }
    val scheme = MaterialTheme.colorScheme
    val glass = LocalGlass.current
    val shape = buttonShape(LocalButtonStyle.current)
    Box(
        modifier
            .sizeIn(minHeight = 48.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(shape)
            .background(glass.fill)
            .border(BorderStroke(1.dp, glassEdge()), shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides scheme.primary) {
            ProvideTextStyle(MaterialTheme.typography.labelLarge) { content() }
        }
    }
}

/** Выбираемая «таблетка» вместо FilterChip: выбранная заливается акцентным градиентом. */
@Composable
fun GlassChip(selected: Boolean, onClick: () -> Unit, label: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val accent = accentBrush()
    val glass = LocalGlass.current
    val shape = buttonShape(LocalButtonStyle.current)
    if (isRelief()) {
        val src = remember { MutableInteractionSource() }
        val pressed by src.collectIsPressedAsState()
        Box(
            modifier
                .padding(6.dp)
                .sizeIn(minHeight = 48.dp)
                .reliefButtonSurface(shape, selected || pressed)
                .selectable(selected = selected, interactionSource = src, indication = null, role = Role.RadioButton, onClick = onClick)
                .padding(horizontal = 18.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = scheme.onSurface, fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.Bold else null)
        }
        return
    }
    val bg = if (selected) accent
    else Brush.linearGradient(listOf(glass.fillStrong, glass.fill))
    Box(
        modifier
            .sizeIn(minHeight = 48.dp)
            .padding(vertical = 4.dp)
            .clip(shape)
            .background(bg)
            .border(BorderStroke(1.dp, glassEdge()), shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) scheme.onPrimary else scheme.onSurface)
    }
}

/**
 * Выпадающее меню в стиле приложения. Собственный Popup без платформенной тени окна:
 * вокруг панели оставлено поле под скруглённую тень, поверхность — как у карточек выбранного дизайна.
 */
@Composable
fun GlassDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    if (!expanded) return
    val shape = RoundedCornerShape(24.dp)
    val density = androidx.compose.ui.platform.LocalDensity.current
    val padPx = with(density) { 24.dp.roundToPx() }
    val gapPx = with(density) { 4.dp.roundToPx() }
    val provider = remember(padPx, gapPx) {
        object : androidx.compose.ui.window.PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: androidx.compose.ui.unit.IntRect,
                windowSize: androidx.compose.ui.unit.IntSize,
                layoutDirection: androidx.compose.ui.unit.LayoutDirection,
                popupContentSize: androidx.compose.ui.unit.IntSize,
            ): androidx.compose.ui.unit.IntOffset {
                val panelW = popupContentSize.width - 2 * padPx
                var x = if (layoutDirection == androidx.compose.ui.unit.LayoutDirection.Ltr) anchorBounds.left else anchorBounds.right - panelW
                x = x.coerceIn(0, (windowSize.width - panelW).coerceAtLeast(0))
                val panelH = popupContentSize.height - 2 * padPx
                var y = anchorBounds.bottom + gapPx
                if (y + panelH > windowSize.height) {
                    val above = anchorBounds.top - gapPx - panelH
                    y = if (above >= 0) above else (windowSize.height - panelH).coerceAtLeast(0)
                }
                return androidx.compose.ui.unit.IntOffset(x - padPx, y - padPx)
            }
        }
    }
    androidx.compose.ui.window.Popup(
        popupPositionProvider = provider,
        onDismissRequest = onDismissRequest,
        properties = androidx.compose.ui.window.PopupProperties(focusable = true),
    ) {
        val view = androidx.compose.ui.platform.LocalView.current
        androidx.compose.runtime.SideEffect {
            // Платформенная тень окна рисовала прямоугольник с острыми углами вокруг меню.
            view.elevation = 0f
            (view.parent as? android.view.View)?.elevation = 0f
        }
        val appear = remember { androidx.compose.animation.core.Animatable(0f) }
        androidx.compose.runtime.LaunchedEffect(Unit) {
            appear.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow))
        }
        Box(Modifier.padding(24.dp)) {
            androidx.compose.foundation.layout.Column(
                modifier
                    .graphicsLayer {
                        val k = 0.92f + 0.08f * appear.value
                        scaleX = k; scaleY = k
                        alpha = appear.value.coerceIn(0f, 1f)
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                    }
                    .glassPanel(shape)
                    .width(androidx.compose.foundation.layout.IntrinsicSize.Max)
                    .heightIn(max = 480.dp)
                    .verticalScroll(androidx.compose.foundation.rememberScrollState()),
                content = content,
            )
        }
    }
}

/** Пункт выпадающего меню: единая высота, значок слева (или пустое место), выбранный — акцентом. */
@Composable
fun GlassMenuItem(
    text: String,
    onClick: () -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    selected: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val color = if (selected) scheme.primary else scheme.onSurface
    val relief = isRelief()
    val src = remember { MutableInteractionSource() }
    val pressed by src.collectIsPressedAsState()
    androidx.compose.foundation.layout.Row(
        (if (relief) Modifier
            .fillMaxWidth()
            .widthIn(min = 230.dp)
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .reliefButtonSurface(RoundedCornerShape(18.dp), selected || pressed)
            .heightIn(min = 48.dp)
            .clickable(interactionSource = src, indication = null, role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp)
        else Modifier
            .fillMaxWidth()
            .widthIn(min = 230.dp)
            .heightIn(min = 52.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(22.dp), tint = if (selected) scheme.primary else scheme.onSurfaceVariant)
        } else {
            Spacer(Modifier.size(22.dp))
        }
        Spacer(Modifier.size(14.dp))
        Text(text, Modifier.weight(1f), color = color, style = MaterialTheme.typography.bodyLarge)
        if (trailing != null) {
            Spacer(Modifier.size(10.dp))
            trailing()
        }
    }
}

@Composable
fun GlassMenuDivider() {
    if (isRelief()) { Spacer(Modifier.height(2.dp)); return }
    Box(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 4.dp).height(1.dp).background(LocalGlass.current.stroke))
}

/** Сегментный переключатель: общая дорожка, выбранный сегмент пружинисто «переезжает». Подписи всегда в одну строку. */
@Composable
fun GlassSegmented(options: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val accent = accentBrush()
    val glass = LocalGlass.current
    val haptic = LocalHapticFeedback.current
    val relief = isRelief()
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .then(
                if (relief) Modifier.reliefInset(CircleShape)
                else Modifier.clip(CircleShape).background(glass.fill).border(BorderStroke(1.dp, glassEdge()), CircleShape),
            )
            .padding(4.dp),
    ) {
        val segment = maxWidth / options.size
        val x by animateDpAsState(segment * selectedIndex, spring(Spring.DampingRatioLowBouncy, Spring.StiffnessMediumLow), label = "segment")
        Box(
            Modifier
                .offset(x = x)
                .width(segment)
                .height(44.dp)
                .then(
                    if (relief) Modifier.reliefShadow(CircleShape, large = false)
                    else Modifier
                        .shadow(6.dp, CircleShape, ambientColor = glass.shadow, spotColor = scheme.primary.copy(alpha = 0.45f))
                        .clip(CircleShape)
                        .background(accent)
                        .border(BorderStroke(1.dp, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.1f)))), CircleShape),
                ),
        )
        Row(Modifier.fillMaxWidth().height(44.dp)) {
            options.forEachIndexed { i, label ->
                val selected = i == selectedIndex
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .selectable(selected = selected, role = Role.RadioButton) {
                            if (!selected) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(i)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        style = if (options.size >= 4) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge,
                        color = if (selected && !relief) scheme.onPrimary else scheme.onSurface,
                        fontWeight = if (selected && relief) androidx.compose.ui.text.font.FontWeight.Bold else null,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
        }
    }
}
