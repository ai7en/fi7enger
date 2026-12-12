package com.ai7en.filenger.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ai7en.filenger.R
import com.ai7en.filenger.ui.components.GlassButton
import com.ai7en.filenger.ui.components.GlassDialog
import com.ai7en.filenger.ui.components.GlassTextButton
import com.ai7en.filenger.ui.components.GlassTextField
import com.ai7en.filenger.ui.theme.ImagePalette
import com.ai7en.filenger.ui.theme.paletteFromColors

/** Новая гамма из картинки: четыре цвета можно заменить любым из найденных, сверху живой предпросмотр. */
@Composable
fun CustomPaletteDialog(found: List<Int>, onSave: (String, List<Int>) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    val slots = remember { mutableStateOf(ImagePalette.pickFour(found).let { it + List((4 - it.size).coerceAtLeast(0)) { _ -> found.first() } }) }
    var selected by remember { mutableIntStateOf(0) }
    val spec = remember(slots.value) { paletteFromColors(slots.value) }

    GlassDialog(onDismiss) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.custom_title), style = MaterialTheme.typography.titleMedium)
            GlassTextField(name, { name = it.take(24) }, Modifier.fillMaxWidth(), label = stringResource(R.string.custom_name))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(spec.bgDark to true, spec.bgLight to false).forEach { (bg, dark) ->
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(bg).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        val blobs = if (dark) spec.blobsDark else spec.blobsLight
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            blobs.forEach { Box(Modifier.size(14.dp).clip(CircleShape).background(it)) }
                        }
                        Box(
                            Modifier.clip(CircleShape).background(if (dark) spec.primaryDark else spec.primaryLight).padding(horizontal = 12.dp, vertical = 4.dp),
                        ) { Text("OK", color = if (dark) Color(0xFF101010) else Color.White, style = MaterialTheme.typography.labelMedium) }
                        Text("Download", color = if (dark) Color(0xFFF1F3FF) else Color(0xFF101428), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            Text(stringResource(R.string.custom_slots), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                slots.value.forEachIndexed { i, c ->
                    Box(
                        Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(14.dp)).background(Color(c))
                            .border(if (i == selected) 3.dp else 1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = if (i == selected) 0.9f else 0.25f), RoundedCornerShape(14.dp))
                            .clickable { selected = i },
                    )
                }
            }
            Text(stringResource(R.string.custom_found), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                found.forEach { c ->
                    Box(
                        Modifier.size(48.dp).clip(CircleShape).clickable {
                            slots.value = slots.value.toMutableList().also { it[selected] = c }
                        }.semantics { contentDescription = "#%06X".format(c and 0xFFFFFF) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.size(34.dp).clip(CircleShape).background(Color(c)).border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f), CircleShape))
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                GlassTextButton(onDismiss) { Text(stringResource(R.string.action_cancel)) }
                Spacer(Modifier.width(8.dp))
                GlassButton({ onSave(name, slots.value); onDismiss() }) { Text(stringResource(R.string.action_save)) }
            }
        }
    }
}
