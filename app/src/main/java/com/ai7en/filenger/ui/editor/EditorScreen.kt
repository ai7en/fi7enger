package com.ai7en.filenger.ui.editor

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.twotone.ArrowBack
import androidx.compose.material.icons.twotone.Save
import com.ai7en.filenger.ui.components.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ai7en.filenger.R
import com.ai7en.filenger.ui.components.GlassIconButton
import com.ai7en.filenger.ui.components.GlassCard

@Composable
fun EditorScreen(path: String, onBack: () -> Unit, vm: EditorViewModel = hiltViewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(path) { vm.load(path) }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().padding(16.dp)) {
        GlassCard(Modifier.fillMaxWidth(), contentPadding = 8.dp) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                GlassIconButton(onBack, Icons.AutoMirrored.TwoTone.ArrowBack, stringResource(R.string.action_back))
                Column(Modifier.weight(1f)) {
                    Text(path.substringAfterLast('/'), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val sub = when {
                        state.error != null -> state.error
                        state.info != null -> stringResource(state.info!!)
                        state.dirty -> stringResource(R.string.editor_unsaved)
                        else -> null
                    }
                    if (sub != null) Text(
                        sub,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                GlassIconButton({ vm.save(path) }, Icons.TwoTone.Save, stringResource(R.string.action_save), enabled = state.loaded && state.dirty && !state.busy)
            }
        }
        Spacer(Modifier.size(12.dp))
        GlassCard(Modifier.fillMaxWidth().weight(1f), contentPadding = 4.dp) {
            TextField(
                value = state.text,
                onValueChange = vm::onTextChange,
                enabled = state.loaded,
                modifier = Modifier.fillMaxSize(),
                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    disabledContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                ),
            )
        }
    }
}
