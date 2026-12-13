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
import androidx.compose.material.icons.twotone.Folder
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import com.ai7en.filenger.ui.components.GlassButton
import com.ai7en.filenger.ui.components.GlassDialog
import com.ai7en.filenger.ui.components.GlassSwitch
import com.ai7en.filenger.ui.components.GlassTextButton
import com.ai7en.filenger.ui.components.Icon
import java.io.File

enum class ExtractMode { Separate, Common, Chosen }

/** Как распаковывать несколько архивов: по отдельным папкам, в общую или в выбранную; удалять ли архивы после. */
@Composable
fun ExtractDialog(
    count: Int,
    onConfirm: (ExtractMode, File?, Boolean) -> Unit,
    onDismiss: () -> Unit,
    start: File,
) {
    var mode by remember { mutableStateOf(ExtractMode.Separate) }
    var chosen by remember { mutableStateOf<File?>(null) }
    var deleteAfter by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    if (picking) {
        FolderPickerDialog(start = chosen ?: start, onPick = { chosen = it; mode = ExtractMode.Chosen; picking = false }, onDismiss = { picking = false })
        return
    }
    GlassDialog(onDismiss) {
        Column(Modifier.padding(20.dp)) {
            Text(stringResource(R.string.extract_title, count), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.size(8.dp))
            ModeRow(mode == ExtractMode.Separate, stringResource(R.string.extract_separate), stringResource(R.string.extract_separate_hint)) { mode = ExtractMode.Separate }
            ModeRow(mode == ExtractMode.Common, stringResource(R.string.extract_common), stringResource(R.string.extract_common_hint)) { mode = ExtractMode.Common }
            ModeRow(
                mode == ExtractMode.Chosen,
                stringResource(R.string.extract_chosen),
                chosen?.absolutePath ?: stringResource(R.string.extract_chosen_hint),
            ) {
                if (chosen == null) picking = true else mode = ExtractMode.Chosen
            }
            if (mode == ExtractMode.Chosen) {
                GlassTextButton({ picking = true }) { Text(stringResource(R.string.extract_pick_folder)) }
            }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable { deleteAfter = !deleteAfter },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.extract_delete_after), style = MaterialTheme.typography.bodyLarge)
                    Text(stringResource(R.string.extract_delete_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                GlassSwitch(deleteAfter, { deleteAfter = it })
            }
            Spacer(Modifier.size(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                GlassTextButton(onDismiss) { Text(stringResource(R.string.action_cancel)) }
                GlassButton(
                    { onConfirm(mode, chosen, deleteAfter) },
                    enabled = mode != ExtractMode.Chosen || chosen != null,
                ) { Text(stringResource(R.string.action_extract)) }
            }
        }
    }
}

@Composable
private fun ModeRow(selected: Boolean, title: String, hint: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected, onClick = null, modifier = Modifier.padding(end = 12.dp))
        Column {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Выбор папки на локальной памяти: заходим внутрь и жмём «Выбрать эту папку». */
@Composable
fun FolderPickerDialog(start: File, onPick: (File) -> Unit, onDismiss: () -> Unit) {
    val root = Environment.getExternalStorageDirectory()
    var dir by remember { mutableStateOf(start) }
    GlassDialog(onDismiss) {
        Column(Modifier.padding(20.dp)) {
            Text(stringResource(R.string.extract_pick_folder), style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.size(4.dp))
            Text(dir.absolutePath, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            val entries = remember(dir) {
                dir.listFiles { f -> f.isDirectory && !f.name.startsWith(".") }?.sortedBy { it.name.lowercase() } ?: emptyList()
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
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable { dir = f }.padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.TwoTone.Folder, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.size(10.dp))
                        Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                GlassTextButton(onDismiss) { Text(stringResource(R.string.action_cancel)) }
                GlassButton({ onPick(dir) }) { Text(stringResource(R.string.extract_pick_here)) }
            }
        }
    }
}
