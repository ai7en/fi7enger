package com.ai7en.filenger.ui.components

import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogWindowProvider
import com.ai7en.filenger.ui.theme.LocalGlass

/**
 * Диалог в стиле приложения: скруглённая стеклянная панель с градиентной обводкой, мягкой тенью
 * и цветным свечением. На Android 12+ фон за окном дополнительно размывается.
 */
@Composable
fun GlassDialog(onDismissRequest: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val glass = LocalGlass.current
    val surface = MaterialTheme.colorScheme.surface
    val shape = RoundedCornerShape(32.dp)
    if (glass.design == com.ai7en.filenger.data.DesignStyle.Relief) {
        // Рельеф: непрозрачная выпуклая панель; поле вокруг оставлено под тени, окно диалога их не обрежет.
        Dialog(onDismissRequest = onDismissRequest) {
            Box(Modifier.padding(16.dp)) {
                Column(Modifier.reliefShadow(shape, large = true).padding(8.dp).reliefInset(RoundedCornerShape(26.dp)), content = content)
            }
        }
        return
    }
    Dialog(onDismissRequest = onDismissRequest) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            if (window != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                window.attributes = window.attributes.apply { blurBehindRadius = 28 }
            }
        }
        Column(
            Modifier
                .shadow(24.dp, shape, ambientColor = glass.shadow, spotColor = glass.shadow)
                .clip(shape)
                .background(if (com.ai7en.filenger.ui.theme.LocalGradients.current) Brush.verticalGradient(listOf(surface.copy(alpha = 0.97f), surface.copy(alpha = 0.92f))) else androidx.compose.ui.graphics.SolidColor(surface.copy(alpha = 0.97f)))
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(glass.blobs[0].copy(alpha = 0.35f), Color.Transparent),
                            center = Offset(size.width * 0.1f, 0f),
                            radius = size.width * 0.9f,
                        ),
                        radius = size.width * 0.9f,
                        center = Offset(size.width * 0.1f, 0f),
                    )
                }
                .border(BorderStroke(1.dp, glassEdge()), shape),
            content = content,
        )
    }
}

/** Замена AlertDialog с теми же основными параметрами. */
@Composable
fun GlassAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
) {
    GlassDialog(onDismissRequest) {
        Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (title != null) ProvideTextStyle(MaterialTheme.typography.headlineSmall) { title() }
            if (text != null) ProvideTextStyle(MaterialTheme.typography.bodyMedium) { Box(Modifier.fillMaxWidth()) { text() } }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                dismissButton?.invoke()
                confirmButton()
            }
        }
    }
}
