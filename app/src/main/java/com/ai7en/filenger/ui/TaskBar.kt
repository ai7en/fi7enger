package com.ai7en.filenger.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.twotone.Close
import com.ai7en.filenger.ui.components.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ai7en.filenger.R
import com.ai7en.filenger.ui.components.GlassIconButton
import com.ai7en.filenger.data.TaskManager
import com.ai7en.filenger.ui.components.GlassCard
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import javax.inject.Inject

@HiltViewModel
class TasksViewModel @Inject constructor(private val tasks: TaskManager) : ViewModel() {
    val state = tasks.state
    fun cancel() = tasks.cancelCurrent()
    fun dismiss() = tasks.dismissResult()
}

/** Панель фоновой задачи: прогресс с кнопкой отмены, затем итог (ошибка висит, пока её не закроют). */
@Composable
fun TaskBar(modifier: Modifier = Modifier, vm: TasksViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()

    LaunchedEffect(s.finishedSeq, s.resultIsError) {
        if (s.result != null && !s.resultIsError) {
            delay(5000)
            vm.dismiss()
        }
    }

    if (!s.running && s.result == null) return
    GlassCard(modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), strong = true, contentPadding = 0.dp) {
        if (s.running) {
            Row(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        buildString {
                            append(s.title)
                            if (s.queued > 0) append("  ·  " + stringResourceQueued(s.queued))
                        },
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (s.detail.isNotEmpty()) Text(
                        s.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val bar = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape)
                    if (s.progress >= 0f) LinearProgressIndicator(progress = { s.progress }, modifier = bar, gapSize = 0.dp, drawStopIndicator = {})
                    else LinearProgressIndicator(modifier = bar)
                }
                GlassIconButton(vm::cancel, Icons.TwoTone.Close, stringResource(R.string.action_cancel))
            }
        } else {
            Row(Modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    s.result.orEmpty(),
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (s.resultIsError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                GlassIconButton(vm::dismiss, Icons.TwoTone.Close, stringResource(R.string.action_close))
            }
        }
    }
}

@Composable
private fun stringResourceQueued(n: Int): String = stringResource(R.string.task_queued, n)
