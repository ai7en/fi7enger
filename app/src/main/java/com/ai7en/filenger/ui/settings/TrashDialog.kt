package com.ai7en.filenger.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.twotone.DeleteForever
import androidx.compose.material.icons.twotone.RestoreFromTrash
import com.ai7en.filenger.ui.components.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import com.ai7en.filenger.R
import com.ai7en.filenger.ui.components.GlassIconButton
import com.ai7en.filenger.ui.components.GlassTextButton
import com.ai7en.filenger.ui.components.GlassDialog

/** Содержимое корзины: восстановить, удалить навсегда или очистить всё. */
@Composable
fun TrashDialog(vm: SettingsViewModel, onDismiss: () -> Unit) {
    val items by vm.trashItems.collectAsStateWithLifecycle()
    GlassDialog(onDismiss) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.settings_trash), style = MaterialTheme.typography.titleLarge)
            if (items.isEmpty()) {
                Text(stringResource(R.string.trash_empty_list), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(items, key = { it.id }) { item ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    item.origin,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            GlassIconButton({ vm.restore(item) }, Icons.TwoTone.RestoreFromTrash, stringResource(R.string.trash_restore), tint = MaterialTheme.colorScheme.primary)
                            GlassIconButton({ vm.deleteForever(item) }, Icons.TwoTone.DeleteForever, stringResource(R.string.trash_delete_forever), tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                if (items.isNotEmpty()) GlassTextButton({ vm.emptyTrash() }) {
                    Text(stringResource(R.string.trash_clear), color = MaterialTheme.colorScheme.error)
                }
                GlassTextButton(onDismiss) { Text(stringResource(R.string.action_close)) }
            }
        }
    }
}
