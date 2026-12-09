package com.ai7en.filenger.ui.browser

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Autorenew
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ai7en.filenger.R
import com.ai7en.filenger.core.fs.FileKind
import com.ai7en.filenger.core.fs.VFile
import com.ai7en.filenger.core.fs.kind
import com.ai7en.filenger.ui.components.GlassCard
import java.text.DateFormat
import java.util.Date

private fun hasStorageAccess(ctx: android.content.Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Environment.isExternalStorageManager()
    else ctx.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == android.content.pm.PackageManager.PERMISSION_GRANTED

private fun formatSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val units = arrayOf("KB", "MB", "GB", "TB")
    var v = bytes.toDouble()
    var i = -1
    while (v >= 1024 && i < units.lastIndex) { v /= 1024; i++ }
    return String.format("%.1f %s", v, units[i])
}

private fun iconFor(kind: FileKind): ImageVector = when (kind) {
    FileKind.Folder -> Icons.Rounded.Folder
    FileKind.Text -> Icons.Rounded.Description
    FileKind.Audio -> Icons.Rounded.Audiotrack
    FileKind.Video -> Icons.Rounded.Movie
    FileKind.Image -> Icons.Rounded.Image
    FileKind.Archive -> Icons.Rounded.FolderZip
    FileKind.Disc -> Icons.Rounded.Storage
    FileKind.Other -> Icons.AutoMirrored.Rounded.InsertDriveFile
}

@Composable
fun BrowserScreen(
    onOpenEditor: (String) -> Unit,
    onOpenMedia: (String) -> Unit,
    onConvert: (String) -> Unit,
    vm: BrowserViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var hasAccess by remember { mutableStateOf(hasStorageAccess(ctx)) }
    var showNewFolder by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<VFile?>(null) }
    var showDelete by remember { mutableStateOf(false) }
    var extractTarget by remember { mutableStateOf<VFile?>(null) }

    val legacyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        hasAccess = hasStorageAccess(ctx)
        if (hasAccess) vm.refresh()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val now = hasStorageAccess(ctx)
        if (now && !hasAccess) vm.refresh()
        hasAccess = now
    }

    BackHandler(enabled = state.selected.isNotEmpty() || !state.atRoot) { vm.back() }

    val needsPermission = state.isLocal && !hasAccess

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 16.dp)) {
            Spacer(Modifier.size(8.dp))
            HeaderCard(state, vm::up, vm::refresh)
            Spacer(Modifier.size(12.dp))

            when {
                needsPermission -> PermissionCard {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        ctx.startActivity(
                            Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${ctx.packageName}")),
                        )
                    } else {
                        legacyPermission.launch(
                            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE),
                        )
                    }
                }
                state.error != null -> GlassCard(Modifier.fillMaxWidth()) {
                    Text(state.error ?: "", color = MaterialTheme.colorScheme.error)
                }
                state.items.isEmpty() && !state.loading -> GlassCard(Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.files_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                else -> LazyColumn(
                    Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 180.dp),
                ) {
                    items(state.items, key = { it.path }) { file ->
                        FileRow(
                            file = file,
                            selected = file.path in state.selected,
                            onClick = {
                                if (state.selected.isNotEmpty()) vm.toggleSelect(file)
                                else when (file.kind()) {
                                    FileKind.Folder -> vm.open(file)
                                    FileKind.Text -> onOpenEditor(file.path)
                                    FileKind.Audio, FileKind.Video -> onOpenMedia(file.path)
                                    FileKind.Archive -> extractTarget = file
                                    FileKind.Disc -> onConvert(file.path)
                                    else -> vm.toggleSelect(file)
                                }
                            },
                            onLongClick = { vm.toggleSelect(file) },
                        )
                    }
                }
            }
        }

        if (!needsPermission) {
            Column(
                Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 110.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (state.selected.isNotEmpty()) {
                    SelectionBar(
                        count = state.selected.size,
                        single = vm.singleSelected(),
                        onDelete = { showDelete = true },
                        onRename = { renameTarget = vm.singleSelected() },
                        onArchive = vm::archiveSelected,
                        onExtract = { vm.singleSelected()?.let { extractTarget = it } },
                        onConvert = { vm.singleSelected()?.let { onConvert(it.path) } },
                    )
                } else {
                    GlassCard(
                        shape = CircleShape,
                        strong = true,
                        onClick = { showNewFolder = true },
                        contentPadding = 14.dp,
                    ) { Icon(Icons.Rounded.CreateNewFolder, stringResource(R.string.action_new_folder)) }
                }
            }
        }

        if (state.loading) CircularProgressIndicator(Modifier.align(Alignment.Center))
    }

    if (showNewFolder) NameDialog(
        title = stringResource(R.string.action_new_folder),
        initial = "",
        onDismiss = { showNewFolder = false },
        onConfirm = { vm.mkdir(it); showNewFolder = false },
    )
    renameTarget?.let { f ->
        NameDialog(
            title = stringResource(R.string.action_rename),
            initial = f.name,
            onDismiss = { renameTarget = null },
            onConfirm = { vm.rename(f, it); renameTarget = null },
        )
    }
    if (showDelete) AlertDialog(
        onDismissRequest = { showDelete = false },
        text = { Text(stringResource(R.string.files_delete_confirm, state.selected.size)) },
        confirmButton = {
            TextButton({ vm.deleteSelected(); showDelete = false }) { Text(stringResource(R.string.action_delete)) }
        },
        dismissButton = { TextButton({ showDelete = false }) { Text(stringResource(R.string.action_cancel)) } },
    )
    extractTarget?.let { f ->
        AlertDialog(
            onDismissRequest = { extractTarget = null },
            title = { Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            confirmButton = {
                TextButton({ vm.extract(f); extractTarget = null }) { Text(stringResource(R.string.action_extract)) }
            },
            dismissButton = { TextButton({ extractTarget = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    state.message?.let {
        AlertDialog(
            onDismissRequest = vm::clearMessage,
            text = { Text(stringResource(it)) },
            confirmButton = { TextButton(vm::clearMessage) { Text(stringResource(R.string.action_ok)) } },
        )
    }
}

@Composable
private fun HeaderCard(state: BrowserState, onUp: () -> Unit, onRefresh: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth(), contentPadding = 8.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onUp, enabled = !state.atRoot) {
                Icon(Icons.Rounded.ArrowUpward, stringResource(R.string.action_up))
            }
            Column(Modifier.weight(1f)) {
                val title = if (state.selected.isNotEmpty()) stringResource(R.string.files_selected, state.selected.size)
                else state.label ?: stringResource(R.string.files_local)
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(
                    state.path,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onRefresh) { Icon(Icons.Rounded.Refresh, stringResource(R.string.action_refresh)) }
        }
    }
}

@Composable
private fun FileRow(file: VFile, selected: Boolean, onClick: () -> Unit, onLongClick: () -> Unit) {
    GlassCard(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        strong = selected,
        onClick = onClick,
        onLongClick = onLongClick,
        contentPadding = 12.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (selected) Icons.Rounded.Check else iconFor(file.kind()),
                null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
            )
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(file.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val meta = buildString {
                    if (!file.isDir) append(formatSize(file.size)).append(" · ")
                    if (file.modified > 0) append(DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(file.modified)))
                }
                if (meta.isNotEmpty()) Text(
                    meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SelectionBar(
    count: Int,
    single: VFile?,
    onDelete: () -> Unit,
    onRename: () -> Unit,
    onArchive: () -> Unit,
    onExtract: () -> Unit,
    onConvert: () -> Unit,
) {
    GlassCard(shape = RoundedCornerShape(30.dp), strong = true, contentPadding = 6.dp) {
        Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
            if (count == 1) IconButton(onRename) { Icon(Icons.Rounded.DriveFileRenameOutline, stringResource(R.string.action_rename)) }
            IconButton(onArchive) { Icon(Icons.Rounded.FolderZip, stringResource(R.string.action_archive)) }
            if (single?.kind() == FileKind.Archive) IconButton(onExtract) { Icon(Icons.Rounded.Unarchive, stringResource(R.string.action_extract)) }
            if (single?.kind() == FileKind.Disc) IconButton(onConvert) { Icon(Icons.Rounded.Autorenew, stringResource(R.string.action_convert)) }
            IconButton(onDelete) { Icon(Icons.Rounded.Delete, stringResource(R.string.action_delete), tint = MaterialTheme.colorScheme.error) }
        }
    }
}

@Composable
private fun PermissionCard(onGrant: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.perm_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.size(6.dp))
        Text(stringResource(R.string.perm_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.size(12.dp))
        Button(onGrant) { Text(stringResource(R.string.perm_button)) }
    }
}

@Composable
fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(text, { text = it }, singleLine = true) },
        confirmButton = {
            TextButton({ if (text.isNotBlank()) onConfirm(text.trim()) }) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
