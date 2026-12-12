package com.ai7en.filenger.ui.settings

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.unit.dp
import com.ai7en.filenger.R
import com.ai7en.filenger.data.ConnectionEntity
import com.ai7en.filenger.data.SyncJob
import com.ai7en.filenger.ui.components.GlassButton
import com.ai7en.filenger.ui.components.GlassCard
import com.ai7en.filenger.ui.components.GlassChip
import com.ai7en.filenger.ui.components.GlassDialog
import com.ai7en.filenger.ui.components.GlassSwitch
import com.ai7en.filenger.ui.components.GlassTextButton
import com.ai7en.filenger.ui.components.GlassTextField
import java.text.DateFormat
import java.util.Date
import java.util.UUID

/** Карточка «Автосинхронизация»: список заданий и диалог создания. */
@Composable
fun SyncCard(jobs: List<SyncJob>, connections: List<ConnectionEntity>, vm: SettingsViewModel) {
    var adding by remember { mutableStateOf(false) }
    GlassCard(Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.sync_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.size(4.dp))
        Text(stringResource(R.string.sync_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
        jobs.forEach { job ->
            Spacer(Modifier.size(12.dp))
            val conn = connections.firstOrNull { it.id == job.connectionId }?.name ?: "?"
            Text(job.name, style = MaterialTheme.typography.titleSmall)
            Text(
                "${job.localPath} → $conn:${job.remotePath} · " + stringResource(R.string.sync_every, job.hours),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val status = when {
                job.lastRun == 0L -> stringResource(R.string.sync_never)
                job.lastResult.startsWith("OK") ->
                    stringResource(R.string.sync_ok, job.lastResult.removePrefix("OK:").trim(), DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(job.lastRun)))
                else -> stringResource(R.string.sync_error, job.lastResult.removePrefix("ERR:").trim())
            }
            Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassTextButton({ vm.runSyncNow(job) }) { Text(stringResource(R.string.sync_run)) }
                GlassTextButton({ vm.deleteSyncJob(job.id) }) { Text(stringResource(R.string.sync_delete)) }
            }
        }
        Spacer(Modifier.size(12.dp))
        GlassButton({ adding = true }) { Text(stringResource(R.string.sync_add)) }
        Spacer(Modifier.size(6.dp))
        Text(stringResource(R.string.sync_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (adding) SyncDialog(connections, onSave = { vm.saveSyncJob(it); adding = false }, onDismiss = { adding = false })
}

@Composable
private fun SyncDialog(connections: List<ConnectionEntity>, onSave: (SyncJob) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    var local by remember { mutableStateOf("/storage/emulated/0/DCIM") }
    var remote by remember { mutableStateOf("/") }
    var connId by remember { mutableStateOf(connections.firstOrNull()?.id ?: -1L) }
    var hours by remember { mutableStateOf(24) }
    var wifi by remember { mutableStateOf(true) }
    GlassDialog(onDismiss) {
        Text(stringResource(R.string.sync_add), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.size(12.dp))
        if (connections.isEmpty()) {
            Text(stringResource(R.string.sync_no_connections))
            Spacer(Modifier.size(12.dp))
            GlassButton(onDismiss) { Text(stringResource(R.string.action_close)) }
            return@GlassDialog
        }
        GlassTextField(name, { name = it }, Modifier.fillMaxWidth(), label = stringResource(R.string.sync_name))
        Spacer(Modifier.size(8.dp))
        GlassTextField(local, { local = it }, Modifier.fillMaxWidth(), label = stringResource(R.string.sync_local))
        Spacer(Modifier.size(8.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            connections.forEach { c -> GlassChip(connId == c.id, { connId = c.id }, c.name) }
        }
        Spacer(Modifier.size(8.dp))
        GlassTextField(remote, { remote = it }, Modifier.fillMaxWidth(), label = stringResource(R.string.sync_remote))
        Spacer(Modifier.size(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1, 6, 12, 24).forEach { h -> GlassChip(hours == h, { hours = h }, stringResource(R.string.sync_every_short, h)) }
        }
        Spacer(Modifier.size(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.sync_wifi), Modifier.weight(1f))
            GlassSwitch(wifi, { wifi = it })
        }
        Spacer(Modifier.size(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassTextButton(onDismiss) { Text(stringResource(R.string.action_cancel)) }
            GlassButton(
                {
                    onSave(
                        SyncJob(
                            UUID.randomUUID().toString(),
                            name.ifBlank { local.trimEnd('/').substringAfterLast('/') },
                            local.trim(), connId, remote.trim().ifEmpty { "/" }, hours, wifi,
                        ),
                    )
                },
                enabled = local.isNotBlank(),
            ) { Text(stringResource(R.string.action_save)) }
        }
    }
}
