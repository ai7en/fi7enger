package com.ai7en.filenger.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.hilt.navigation.compose.hiltViewModel
import com.ai7en.filenger.R
import com.ai7en.filenger.data.ConflictChoice
import com.ai7en.filenger.data.ConflictCoordinator
import com.ai7en.filenger.data.ConflictInfo
import com.ai7en.filenger.ui.browser.formatSize
import com.ai7en.filenger.ui.components.GlassButton
import com.ai7en.filenger.ui.components.GlassDialog
import com.ai7en.filenger.ui.components.GlassSwitch
import com.ai7en.filenger.ui.components.GlassTextButton
import dagger.hilt.android.lifecycle.HiltViewModel
import java.text.DateFormat
import java.util.Date
import javax.inject.Inject

@HiltViewModel
class ConflictViewModel @Inject constructor(private val coordinator: ConflictCoordinator) : ViewModel() {
    val pending = coordinator.pending
    fun answer(choice: ConflictChoice, all: Boolean) = coordinator.answer(choice, all)
}

/** Окно «Файл уже существует»: показывает оба файла и просит выбрать, что делать. Живёт в корне, чтобы работать на любой вкладке. */
@Composable
fun ConflictHost(vm: ConflictViewModel = hiltViewModel()) {
    val req by vm.pending.collectAsStateWithLifecycle()
    val r = req ?: return
    key(r) { ConflictDialog(r.info, onAnswer = vm::answer) }
}

@Composable
private fun ConflictDialog(info: ConflictInfo, onAnswer: (ConflictChoice, Boolean) -> Unit) {
    var all by remember { mutableStateOf(false) }
    val known = info.oldModified > 0 && info.newModified > 0
    val newer = known && info.newModified > info.oldModified
    val older = known && info.newModified < info.oldModified
    val sameFile = !info.isDir && info.oldSize == info.newSize && (!known || info.oldModified / 1000 == info.newModified / 1000)
    GlassDialog({ onAnswer(ChoiceCancel, false) }) {
        Column(Modifier.heightIn(max = 620.dp).verticalScroll(rememberScrollState()).padding(20.dp)) {
            Text(
                stringResource(if (info.isDir) R.string.conflict_title_dir else R.string.conflict_title_file),
                style = MaterialTheme.typography.titleLarge,
            )
            Spacer(Modifier.size(4.dp))
            Text(info.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (!info.isDir) {
                Spacer(Modifier.size(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Side(
                        Modifier.weight(1f), stringResource(R.string.conflict_old), info.oldSize, info.oldModified,
                        dateTag = if (older) stringResource(R.string.conflict_newer) else null,
                        sizeTag = if (info.oldSize > info.newSize) stringResource(R.string.conflict_bigger) else null,
                    )
                    Side(
                        Modifier.weight(1f), stringResource(R.string.conflict_new), info.newSize, info.newModified,
                        dateTag = if (newer) stringResource(R.string.conflict_newer) else null,
                        sizeTag = if (info.newSize > info.oldSize) stringResource(R.string.conflict_bigger) else null,
                    )
                }
                if (sameFile) {
                    Spacer(Modifier.size(8.dp))
                    Text(stringResource(R.string.conflict_same), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(Modifier.size(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassButton({ onAnswer(ChoiceReplace, all) }, Modifier.fillMaxWidth()) {
                    Text(stringResource(if (info.isDir) R.string.conflict_merge else R.string.conflict_replace))
                }
                GlassButton({ onAnswer(ChoiceBoth, all) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.conflict_keep_both)) }
                GlassButton({ onAnswer(ChoiceSkip, all) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.conflict_skip)) }
                if (!info.isDir) {
                    GlassButton({ onAnswer(ChoiceNewer, all) }, Modifier.fillMaxWidth()) { Text(stringResource(R.string.conflict_if_newer)) }
                }
            }
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.conflict_apply_all), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                GlassSwitch(all, { all = it })
            }
            GlassTextButton({ onAnswer(ChoiceCancel, false) }) { Text(stringResource(R.string.action_cancel)) }
        }
    }
}

private val ChoiceReplace = ConflictChoice.Replace
private val ChoiceBoth = ConflictChoice.KeepBoth
private val ChoiceSkip = ConflictChoice.Skip
private val ChoiceNewer = ConflictChoice.IfNewer
private val ChoiceCancel = ConflictChoice.Cancel

@Composable
private fun Side(modifier: Modifier, title: String, size: Long, modified: Long, dateTag: String?, sizeTag: String?) {
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            if (size >= 0) formatSize(size) else "—",
            style = MaterialTheme.typography.bodyMedium,
        )
        if (sizeTag != null) Text(sizeTag, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        Text(
            if (modified > 0) DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(modified)) else "—",
            style = MaterialTheme.typography.bodySmall,
        )
        if (dateTag != null) Text(dateTag, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
    }
}
