package com.ai7en.filenger.ui.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ai7en.filenger.R
import com.ai7en.filenger.core.fs.VFile
import com.ai7en.filenger.data.LineDiffKind
import com.ai7en.filenger.ui.components.GlassDialog
import com.ai7en.filenger.ui.components.GlassTextButton
import java.text.DateFormat
import java.util.Date

/** Сравнение двух файлов: размеры, даты, CRC32, число отличающихся байт и построчная разница для текста. */
@Composable
fun FileCompareDialog(vm: BrowserViewModel, onDismiss: () -> Unit) {
    val st by vm.fileCompare.collectAsStateWithLifecycle()
    val s = st ?: return
    val r = s.result
    GlassDialog(onDismiss) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.fcmp_title), style = MaterialTheme.typography.titleLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Side(Modifier.weight(1f), s.a, r?.crcA)
                Side(Modifier.weight(1f), s.b, r?.crcB)
            }
            if (s.running) LinearProgressIndicator(progress = { s.progress }, Modifier.fillMaxWidth().clip(CircleShape))
            s.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (r != null) {
                if (r.identical) {
                    Text(stringResource(R.string.fcmp_identical), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleSmall)
                } else {
                    Text(
                        stringResource(R.string.fcmp_differ, r.differingBytes, "0x%X".format(r.firstDiff)),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    if (r.sizeA != r.sizeB) {
                        Text(stringResource(R.string.fcmp_size_differs), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    val diff = r.diff
                    if (diff == null) {
                        Text(stringResource(R.string.fcmp_no_diff), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        LazyColumn(
                            Modifier.heightIn(max = 300.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                        ) {
                            itemsIndexed(diff) { _, line ->
                                val (bg, mark) = when (line.kind) {
                                    LineDiffKind.Added -> Color(0xFF4CAF50).copy(alpha = 0.22f) to "+ "
                                    LineDiffKind.Removed -> Color(0xFFE5484D).copy(alpha = 0.22f) to "− "
                                    else -> Color.Transparent to "  "
                                }
                                Text(
                                    if (line.kind == LineDiffKind.Skipped) "… " + stringResource(R.string.fcmp_skipped, line.text.toInt()) else mark + line.text,
                                    Modifier.fillMaxWidth().background(bg).padding(horizontal = 10.dp, vertical = 2.dp),
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (line.kind == LineDiffKind.Skipped) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        if (r.diffTruncated) {
                            Text(stringResource(R.string.fcmp_truncated), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                GlassTextButton(onDismiss) { Text(stringResource(R.string.action_close)) }
            }
        }
    }
}

@Composable
private fun Side(modifier: Modifier, f: VFile, crc: String?) {
    Column(modifier) {
        Text(f.name, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
        Text(formatSize(f.size), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            if (f.modified > 0) DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(f.modified)) else "—",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "CRC32 " + (crc ?: "…"),
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
