package com.ai7en.filenger.ui.browser

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ai7en.filenger.R
import com.ai7en.filenger.core.fs.parentOf
import com.ai7en.filenger.data.RomConsole
import com.ai7en.filenger.data.RomEntry
import com.ai7en.filenger.ui.components.GlassChip
import com.ai7en.filenger.ui.components.GlassDialog
import com.ai7en.filenger.ui.components.GlassTextButton
import com.ai7en.filenger.ui.components.Icon
import com.ai7en.filenger.ui.components.RomIcons
import java.text.DateFormat
import java.util.Date

/** Все образы игр на устройстве, сгруппированные по консолям. Список сохраняется, поэтому открывается сразу. */
@Composable
fun RomLibraryDialog(vm: BrowserViewModel, onDismiss: () -> Unit) {
    val state by vm.romState.collectAsStateWithLifecycle()
    var console by remember { mutableStateOf<RomConsole?>(null) }
    LaunchedEffect(Unit) { vm.openRomLibrary() }
    DisposableEffect(Unit) { onDispose { vm.cancelRomScan() } }

    val counts = remember(state.entries) { state.entries.groupingBy { it.console }.eachCount() }
    val shown = remember(state.entries, console) { state.entries.filter { console == null || it.console == console } }

    GlassDialog(onDismiss) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.roms_title), style = MaterialTheme.typography.titleLarge)
            Text(
                when {
                    state.scanning && state.entries.isEmpty() -> stringResource(R.string.roms_scanning, state.dirs)
                    state.scanning -> stringResource(R.string.roms_scanning_cached, state.entries.size, state.dirs)
                    else -> stringResource(R.string.roms_summary, state.entries.size, formatScanTime(state.scannedAt))
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.scanning) LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassChip(console == null, { console = null }, stringResource(R.string.roms_all, state.entries.size))
                RomConsole.entries.filter { (counts[it] ?: 0) > 0 }.forEach {
                    GlassChip(console == it, { console = it }, "${it.label} · ${counts[it]}")
                }
            }
            if (shown.isEmpty() && !state.scanning) {
                Text(stringResource(R.string.roms_none), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LazyColumn(Modifier.heightIn(max = 400.dp)) {
                items(shown, key = { it.path }, contentType = { "rom" }) { e ->
                    RomRow(e) {
                        vm.goTo(parentOf(e.path))
                        onDismiss()
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                GlassTextButton({ vm.rescanRoms() }, enabled = !state.scanning) { Text(stringResource(R.string.action_refresh)) }
                GlassTextButton(onDismiss) { Text(stringResource(R.string.action_close)) }
            }
        }
    }
}

private fun formatScanTime(t: Long): String =
    if (t <= 0) "—" else DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(t))

@Composable
private fun RomRow(e: RomEntry, onClick: () -> Unit) {
    val look = RomIcons.forExtension(e.name.substringAfterLast('.', "").lowercase())
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (look != null) {
            val icon: ImageVector = look.icon
            Icon(icon, null, Modifier.size(32.dp), tint = look.tint)
            Spacer(Modifier.size(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(e.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                formatSize(e.size) + "  ·  " + parentOf(e.path),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
