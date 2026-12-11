package com.ai7en.filenger.ui.browser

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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ai7en.filenger.R
import com.ai7en.filenger.data.DiffKind
import com.ai7en.filenger.ui.components.GlassButton
import com.ai7en.filenger.ui.components.GlassDialog
import com.ai7en.filenger.ui.components.GlassTextButton

/** Сравнение папки текущей вкладки с папкой другой вкладки и односторонняя синхронизация «сюда → туда». */
@Composable
fun CompareDialog(vm: BrowserViewModel, onDismiss: () -> Unit) {
    val st by vm.compareState.collectAsStateWithLifecycle()
    val tabs = remember { vm.otherTabs() }
    var started by remember { mutableStateOf(false) }
    var swapped by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf<Long?>(null) }
    val close = { vm.clearCompare(); onDismiss() }

    GlassDialog(close) {
        Column(Modifier.padding(vertical = 12.dp)) {
            Text(
                stringResource(R.string.compare_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            when {
                tabs.isEmpty() -> Text(
                    stringResource(R.string.compare_no_tabs),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                )
                !started -> {
                    Text(
                        stringResource(R.string.compare_pick),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                    tabs.forEach { t ->
                        Column(
                            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                .clickable { picked = t.id; started = true; vm.runCompare(t.id, swapped) }
                                .padding(horizontal = 20.dp, vertical = 8.dp),
                        ) {
                            Text(t.label ?: stringResource(R.string.files_local), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                t.path,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                st.running -> Row(Modifier.fillMaxWidth().padding(24.dp), horizontalArrangement = Arrangement.Center) {
                    CircularProgressIndicator()
                }
                st.error != null -> Text(st.error ?: "", color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
                else -> {
                    Text(
                        if (st.entries.isEmpty()) stringResource(R.string.compare_identical)
                        else stringResource(R.string.compare_same, st.same),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                    )
                    LazyColumn(Modifier.heightIn(max = 360.dp)) {
                        items(st.entries.take(400), key = { it.rel }) { e ->
                            val (label, color) = when (e.kind) {
                                DiffKind.OnlyLeft -> R.string.compare_only_left to Color(0xFF5CD68A)
                                DiffKind.OnlyRight -> R.string.compare_only_right to Color(0xFF5CA8FF)
                                DiffKind.Different -> R.string.compare_diff to Color(0xFFFF9A5C)
                            }
                            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
                                Text(e.rel, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                                Text(stringResource(label), color = color, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    if (st.truncated) Text(
                        stringResource(R.string.compare_truncated),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                    )
                    if (st.canSync) {
                        Text(
                            stringResource(R.string.compare_sync_hint, st.rightLabel.ifEmpty { stringResource(R.string.files_local) }),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                        )
                    }
                    Spacer(Modifier.size(4.dp))
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                        GlassTextButton({
                            swapped = !swapped
                            picked?.let { vm.runCompare(it, swapped) }
                        }) { Text(stringResource(R.string.compare_swap)) }
                        if (st.canSync) {
                            Spacer(Modifier.size(8.dp))
                            GlassButton({ vm.syncCompared(); onDismiss() }) { Text(stringResource(R.string.compare_sync)) }
                        }
                    }
                }
            }
        }
    }
}
