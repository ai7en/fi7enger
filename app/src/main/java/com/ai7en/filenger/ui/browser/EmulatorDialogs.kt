package com.ai7en.filenger.ui.browser

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.ai7en.filenger.R
import com.ai7en.filenger.data.RomConsole
import com.ai7en.filenger.ui.components.GlassDialog
import com.ai7en.filenger.ui.components.GlassSwitch
import com.ai7en.filenger.ui.components.GlassTextButton
import com.ai7en.filenger.ui.openInPackage
import com.ai7en.filenger.ui.viewers
import java.io.File

/** Выбор приложения-эмулятора для консоли; выбор можно запомнить, тогда «Запустить в эмуляторе» откроет его сразу. */
@Composable
fun EmulatorPickerDialog(
    file: File,
    console: RomConsole,
    onPicked: (pkg: String, remember: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    val apps = remember(file) { viewers(ctx, file) }
    var saveChoice by remember { mutableStateOf(true) }
    GlassDialog(onDismiss) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.emu_pick_title, console.label), style = MaterialTheme.typography.titleLarge)
            if (apps.isEmpty()) {
                Text(stringResource(R.string.emu_none), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                items(apps, key = { it.activityInfo.packageName }) { app ->
                    val pm = ctx.packageManager
                    val icon = remember(app) { runCatching { app.loadIcon(pm).toBitmap(96, 96).asImageBitmap() }.getOrNull() }
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(RoundedCornerShape(16.dp))
                            .clickable { onPicked(app.activityInfo.packageName, saveChoice) }.padding(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (icon != null) Image(icon, null, Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)))
                        Spacer(Modifier.size(12.dp))
                        Text(app.loadLabel(pm).toString(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.emu_remember, console.label), Modifier.weight(1f))
                GlassSwitch(saveChoice, { saveChoice = it })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                GlassTextButton(onDismiss) { Text(stringResource(R.string.action_cancel)) }
            }
        }
    }
}

/** Запуск образа в сохранённом эмуляторе; false, если эмулятор не задан или удалён. */
fun launchInEmulator(ctx: android.content.Context, file: File, pkg: String?): Boolean =
    pkg != null && openInPackage(ctx, file, pkg)
