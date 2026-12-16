package com.ai7en.filenger.ui.browser

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ai7en.filenger.R
import com.ai7en.filenger.core.fs.FileKind
import com.ai7en.filenger.core.fs.VFile
import com.ai7en.filenger.core.fs.extension
import com.ai7en.filenger.core.fs.kind
import com.ai7en.filenger.ui.components.GlassChip
import com.ai7en.filenger.ui.components.GlassDialog
import com.ai7en.filenger.ui.components.GlassTextButton
import com.ai7en.filenger.ui.components.GlassTextField
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.text.DateFormat
import java.util.Date

private fun hexOf(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it) }

/** Свойства файла или папки; для локальных файлов — ещё и контрольные суммы с проверкой по эталону. */
@Composable
fun PropertiesDialog(file: VFile, local: File?, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val extra by produceState<List<Pair<Int, String>>>(emptyList(), file.path) {
        value = withContext(Dispatchers.IO) { collectInfo(file, local, ctx) }
    }
    val folderSize by produceState<Long?>(null, file.path) {
        value = if (file.isDir && local != null) withContext(Dispatchers.IO) {
            local.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        } else null
    }

    var algo by remember { mutableStateOf("SHA-256") }
    var hash by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    var running by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    var reference by remember { mutableStateOf("") }

    GlassDialog({ job?.cancel(); onDismiss() }) {
        Column(Modifier.padding(20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.action_properties), style = MaterialTheme.typography.titleLarge)
            Row(label = R.string.props_name, value = file.name)
            Row(label = R.string.props_path, value = file.path)
            Row(
                label = R.string.props_type,
                value = if (file.isDir) stringResource(R.string.props_folder) else file.extension().uppercase().ifEmpty { file.kind().name },
            )
            val sizeText = if (file.isDir) folderSize?.let { formatSize(it) } ?: if (local != null) "…" else "—" else formatSize(file.size)
            Row(label = R.string.props_size, value = if (!file.isDir && file.size >= 1024) "$sizeText (${"%,d".format(file.size)} B)" else sizeText)
            if (file.modified > 0) Row(R.string.props_modified, DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(file.modified)))
            if (local != null) {
                val rights = buildString {
                    append(if (local.canRead()) "r" else "-")
                    append(if (local.canWrite()) "w" else "-")
                    append(if (local.canExecute()) "x" else "-")
                    if (local.isHidden) append(" · ").append(stringResource(R.string.props_hidden))
                }
                Row(R.string.props_access, rights)
            }
            extra.forEach { (l, v) -> Row(l, v) }

            if (local != null && local.isFile) {
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.props_checksum), style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("CRC32", "MD5", "SHA-1", "SHA-256").forEach { a ->
                        GlassChip(algo == a, { if (!running) { algo = a; hash = null } }, a)
                    }
                }
                if (running) {
                    LinearProgressIndicator(progress = { progress }, Modifier.fillMaxWidth())
                } else {
                    GlassTextButton({
                        running = true
                        hash = null
                        progress = 0f
                        job = scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                runCatching {
                                    val md = if (algo == "CRC32") null else MessageDigest.getInstance(algo)
                                    val crc = java.util.zip.CRC32()
                                    val total = local.length().coerceAtLeast(1)
                                    var done = 0L
                                    local.inputStream().use { i ->
                                        val buf = ByteArray(1 shl 20)
                                        while (true) {
                                            val n = i.read(buf)
                                            if (n < 0) break
                                            if (md != null) md.update(buf, 0, n) else crc.update(buf, 0, n)
                                            done += n
                                            progress = done.toFloat() / total
                                        }
                                    }
                                    if (md != null) hexOf(md.digest()) else "%08x".format(crc.value)
                                }
                            }
                            hash = result.getOrElse { it.message ?: "error" }
                            running = false
                        }
                    }) { Text(stringResource(R.string.props_compute)) }
                }
                hash?.let { h ->
                    SelectionContainer { Text(h, style = MaterialTheme.typography.bodySmall) }
                    GlassTextButton({
                        (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText(algo, h))
                    }) { Text(stringResource(R.string.props_copy)) }
                    GlassTextField(reference, { reference = it.trim() }, Modifier.fillMaxWidth(), label = stringResource(R.string.props_reference))
                    if (reference.length >= 8) {
                        val ok = reference.equals(h, ignoreCase = true)
                        Text(
                            stringResource(if (ok) R.string.props_match else R.string.props_mismatch),
                            color = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                GlassTextButton({ job?.cancel(); onDismiss() }) { Text(stringResource(R.string.action_close)) }
            }
        }
    }
}

@Composable
private fun Row(label: Int, value: String) {
    Column {
        Text(stringResource(label), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SelectionContainer { Text(value, style = MaterialTheme.typography.bodyMedium) }
    }
}

@Composable
private fun Row(horizontalArrangement: Arrangement.Horizontal, content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth(), horizontalArrangement = horizontalArrangement, verticalAlignment = Alignment.CenterVertically) { content() }
}

@Composable
private fun Row(modifier: Modifier, horizontalArrangement: Arrangement.Horizontal, content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.Row(modifier, horizontalArrangement = horizontalArrangement, verticalAlignment = Alignment.CenterVertically) { content() }
}

/** Метаданные медиа: размер картинки, длительность, разрешение видео. */
private fun collectInfo(file: VFile, local: File?, ctx: Context): List<Pair<Int, String>> {
    if (local == null || !local.isFile) return emptyList()
    val out = ArrayList<Pair<Int, String>>()
    com.ai7en.filenger.core.rom.RomHeader.read(local)?.let { rom ->
        out += R.string.props_rom_system to rom.system
        rom.title?.let { out += R.string.props_rom_title to it }
        rom.code?.let { out += R.string.props_rom_code to it }
        rom.region?.let {
            out += R.string.props_rom_region to ctx.getString(
                when (it) {
                    com.ai7en.filenger.core.rom.RomRegion.Japan -> R.string.region_japan
                    com.ai7en.filenger.core.rom.RomRegion.Usa -> R.string.region_usa
                    com.ai7en.filenger.core.rom.RomRegion.Europe -> R.string.region_europe
                    com.ai7en.filenger.core.rom.RomRegion.World -> R.string.region_world
                    com.ai7en.filenger.core.rom.RomRegion.Korea -> R.string.region_korea
                    com.ai7en.filenger.core.rom.RomRegion.China -> R.string.region_china
                    com.ai7en.filenger.core.rom.RomRegion.Other -> R.string.region_other
                },
            )
        }
        rom.version?.let { out += R.string.props_rom_version to it }
        rom.hardware?.let { out += R.string.props_rom_hardware to it }
        rom.declaredSize?.let {
            out += R.string.props_rom_declared to (formatSize(it) + " · " + ctx.getString(if (it == local.length() || it == local.length() - 512) R.string.rom_size_match else R.string.rom_size_differs))
        }
        rom.headerOk?.let { out += R.string.props_rom_header to ctx.getString(if (it) R.string.rom_check_ok else R.string.rom_check_bad) }
    }
    when (file.kind()) {
        FileKind.Image -> runCatching {
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(local.path, o)
            if (o.outWidth > 0) out += R.string.props_resolution to "${o.outWidth} × ${o.outHeight}"
        }
        FileKind.Audio, FileKind.Video -> runCatching {
            val r = MediaMetadataRetriever()
            try {
                r.setDataSource(local.path)
                r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()?.let {
                    val s = it / 1000
                    out += R.string.props_duration to "%d:%02d:%02d".format(s / 3600, s % 3600 / 60, s % 60)
                }
                val w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                val h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                if (w != null && h != null) out += R.string.props_resolution to "$w × $h"
            } finally {
                r.release()
            }
        }
        else -> Unit
    }
    return out
}
