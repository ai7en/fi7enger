package com.ai7en.filenger.ui.browser

import android.os.Environment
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.twotone.Description
import androidx.compose.material.icons.twotone.Folder
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ai7en.filenger.R
import com.ai7en.filenger.core.patch.RomPatcher
import com.ai7en.filenger.ui.components.GlassButton
import com.ai7en.filenger.ui.components.GlassDialog
import com.ai7en.filenger.ui.components.GlassTextButton
import com.ai7en.filenger.ui.components.GlassTextField
import com.ai7en.filenger.ui.components.Icon
import java.io.File

/** Выбор образа игры, к которому применяется патч. Патчи в списке не показываются. */
@Composable
fun RomPickerDialog(start: File, onPick: (File) -> Unit, onDismiss: () -> Unit) {
    val root = Environment.getExternalStorageDirectory()
    var dir by remember { mutableStateOf(start) }
    GlassDialog(onDismiss) {
        Column(Modifier.padding(20.dp)) {
            Text(stringResource(R.string.patch_pick_title), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.size(4.dp))
            Text(
                dir.absolutePath,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            val entries = remember(dir) {
                dir.listFiles { f -> !f.name.startsWith(".") && (f.isDirectory || !RomPatcher.isPatch(f.name)) }
                    ?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))
                    ?: emptyList()
            }
            LazyColumn(Modifier.heightIn(max = 380.dp).padding(vertical = 8.dp)) {
                if (dir != root && dir.parentFile != null) item {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { dir = dir.parentFile!! }.padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) { Text("..", style = MaterialTheme.typography.bodyLarge) }
                }
                items(entries, key = { it.path }) { f ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .clickable { if (f.isDirectory) dir = f else onPick(f) }
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            if (f.isDirectory) Icons.TwoTone.Folder else Icons.TwoTone.Description,
                            null,
                            Modifier.size(22.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.size(10.dp))
                        Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            GlassTextButton(onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    }
}

/** Имя нового файла. По умолчанию старое имя и [patched] в квадратных скобках перед расширением. */
@Composable
fun PatchNameDialog(rom: File, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember {
        val ext = rom.extension
        mutableStateOf(rom.nameWithoutExtension + " [patched]" + if (ext.isNotEmpty()) ".$ext" else "")
    }
    val invalid = name.isBlank() || '/' in name
    val exists = !invalid && File(rom.parentFile, name).exists()
    GlassDialog(onDismiss) {
        Column(Modifier.padding(20.dp)) {
            Text(stringResource(R.string.patch_name_title), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.size(4.dp))
            Text(rom.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.size(12.dp))
            GlassTextField(name, { name = it }, Modifier.fillMaxWidth(), label = stringResource(R.string.patch_name_label), singleLine = false)
            if (exists) {
                Spacer(Modifier.size(6.dp))
                Text(stringResource(R.string.patch_exists), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.size(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassTextButton(onDismiss) { Text(stringResource(R.string.action_cancel)) }
                GlassButton({ onConfirm(name.trim()) }, enabled = !invalid && !exists) { Text(stringResource(R.string.patch_apply)) }
            }
        }
    }
}
