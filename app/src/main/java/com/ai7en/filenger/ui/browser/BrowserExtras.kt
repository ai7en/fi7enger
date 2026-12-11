package com.ai7en.filenger.ui.browser

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.twotone.Check
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ai7en.filenger.R
import com.ai7en.filenger.core.fs.VFile
import com.ai7en.filenger.ui.components.GlassDialog
import com.ai7en.filenger.ui.components.GlassTextButton
import com.ai7en.filenger.ui.components.Icon
import java.io.File

val TagColors = listOf(
    Color(0xFFFF5C6C), Color(0xFFFF9A5C), Color(0xFFFFD25C),
    Color(0xFF5CD68A), Color(0xFF5CA8FF), Color(0xFFB07CFF),
)

private val TagNames = listOf(R.string.tag_0, R.string.tag_1, R.string.tag_2, R.string.tag_3, R.string.tag_4, R.string.tag_5)

@Composable
fun TagDot(color: Int, modifier: Modifier = Modifier, size: Int = 10) {
    Box(modifier.size(size.dp).clip(CircleShape).background(TagColors[color.coerceIn(0, 5)]))
}

/** Ряд цветных кружков (минимум 48dp на нажатие). [selected] подсвечен галочкой. */
@Composable
fun TagPicker(selected: Int?, onPick: (Int?) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        TagColors.forEachIndexed { i, c ->
            val name = stringResource(TagNames[i])
            Box(
                Modifier.size(48.dp).clip(CircleShape).clickable { onPick(if (selected == i) null else i) }.semantics { contentDescription = name },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.size(30.dp).clip(CircleShape).background(c)
                        .border(if (selected == i) 3.dp else 1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = if (selected == i) 0.9f else 0.25f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected == i) Icon(Icons.TwoTone.Check, null, Modifier.size(18.dp), tint = Color.White)
                }
            }
        }
    }
}

@Composable
fun RecentDialog(paths: List<String>, onOpen: (VFile) -> Unit, onClear: () -> Unit, onDismiss: () -> Unit) {
    val files = remember(paths) {
        paths.mapNotNull { p ->
            val f = File(p)
            if (f.isFile) VFile(p, f.name, false, f.length(), f.lastModified()) else null
        }
    }
    GlassDialog(onDismiss) {
        Column(Modifier.padding(vertical = 12.dp)) {
            Text(stringResource(R.string.recent_title), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            if (files.isEmpty()) {
                Text(stringResource(R.string.recent_empty), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
            } else {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(files, key = { it.path }) { f ->
                        Column(Modifier.fillMaxWidth().clickable { onOpen(f) }.padding(horizontal = 20.dp, vertical = 10.dp).heightIn(min = 48.dp)) {
                            Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                f.path.substringBeforeLast('/'),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                Spacer(Modifier.size(4.dp))
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.End) {
                    GlassTextButton(onClear) { Text(stringResource(R.string.recent_clear)) }
                }
            }
        }
    }
}
