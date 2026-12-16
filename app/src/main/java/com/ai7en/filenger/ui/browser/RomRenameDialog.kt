package com.ai7en.filenger.ui.browser

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ai7en.filenger.R
import com.ai7en.filenger.core.fs.VFile
import com.ai7en.filenger.core.rom.RomHeader
import com.ai7en.filenger.core.rom.RomInfo
import com.ai7en.filenger.core.rom.RomRegion
import com.ai7en.filenger.ui.components.GlassButton
import com.ai7en.filenger.ui.components.GlassChip
import com.ai7en.filenger.ui.components.GlassDialog
import com.ai7en.filenger.ui.components.GlassTextButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private class RomRename(val file: VFile, val newName: String?)

private val illegal = Regex("[\\\\/:*?\"<>|\\p{Cntrl}]")

private fun cleanTitle(raw: String, titleCase: Boolean): String {
    var t = raw.replace(illegal, " ").replace(Regex("\\s+"), " ").trim().trimEnd('?', '.', ' ')
    if (titleCase && t.none { it.isLowerCase() }) {
        t = t.split(' ').joinToString(" ") { w -> w.lowercase().replaceFirstChar { it.titlecase() } }
    }
    return t
}

private fun regionTag(r: RomRegion?): String? = when (r) {
    RomRegion.Japan -> "Japan"
    RomRegion.Usa -> "USA"
    RomRegion.Europe -> "Europe"
    RomRegion.World -> "World"
    RomRegion.Korea -> "Korea"
    RomRegion.China -> "China"
    else -> null
}

private fun plan(
    files: List<VFile>,
    headers: Map<String, RomInfo?>,
    existing: Set<String>,
    titleCase: Boolean,
    region: Boolean,
    code: Boolean,
): List<RomRename> {
    val taken = existing.toMutableSet()
    // Имена переименовываемых файлов освобождаются: «A.gba → A.gba» не конфликт сам с собой.
    files.forEach { taken.remove(it.name) }
    return files.map { f ->
        val info = headers[f.path] ?: return@map RomRename(f, null)
        val title = info.title?.let { cleanTitle(it, titleCase) }.orEmpty()
        if (title.isEmpty()) return@map RomRename(f, null)
        val ext = f.name.substringAfterLast('.', "")
        val base = buildString {
            append(title)
            if (region) regionTag(info.region)?.let { append(" (").append(it).append(')') }
            if (code) info.code?.let { append(" [").append(it).append(']') }
        }
        var name = if (ext.isEmpty()) base else "$base.$ext"
        var n = 1
        while (name in taken && name != f.name) {
            name = if (ext.isEmpty()) "$base ($n)" else "$base ($n).$ext"
            n++
        }
        taken += name
        RomRename(f, name.takeIf { it != f.name })
    }
}

/** Пакетное переименование образов по названию из их заголовка, в духе «Game Title (USA).gba». */
@Composable
fun RomRenameDialog(
    files: List<VFile>,
    existing: Set<String>,
    onApply: (List<Pair<VFile, String>>) -> Unit,
    onDismiss: () -> Unit,
) {
    var titleCase by remember { mutableStateOf(true) }
    var region by remember { mutableStateOf(true) }
    var code by remember { mutableStateOf(false) }
    val headers by produceState<Map<String, RomInfo?>?>(null, files) {
        value = withContext(Dispatchers.IO) { files.associate { it.path to RomHeader.read(File(it.path)) } }
    }
    val h = headers
    val rows = remember(h, titleCase, region, code) { h?.let { plan(files, it, existing, titleCase, region, code) } }
    val changes = rows?.filter { it.newName != null } ?: emptyList()
    GlassDialog(onDismiss) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.romren_title), style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassChip(titleCase, { titleCase = !titleCase }, stringResource(R.string.romren_titlecase))
                GlassChip(region, { region = !region }, stringResource(R.string.romren_region))
                GlassChip(code, { code = !code }, stringResource(R.string.romren_code))
            }
            if (rows == null) {
                Text(stringResource(R.string.romren_reading), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Text(
                    stringResource(R.string.romren_summary, changes.size, rows.size - changes.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(rows, key = { it.file.path }) { r ->
                        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Text(r.file.name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                r.newName ?: stringResource(R.string.romren_skip),
                                color = if (r.newName != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                GlassTextButton(onDismiss) { Text(stringResource(R.string.action_cancel)) }
                GlassButton(
                    { onApply(changes.map { it.file to it.newName!! }); onDismiss() },
                    enabled = changes.isNotEmpty(),
                ) { Text(stringResource(R.string.romren_apply)) }
            }
        }
    }
}
