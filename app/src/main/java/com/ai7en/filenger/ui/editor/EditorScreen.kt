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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.automirrored.twotone.Redo
import androidx.compose.material.icons.automirrored.twotone.Undo
import androidx.compose.material.icons.twotone.KeyboardArrowDown
import androidx.compose.material.icons.twotone.KeyboardArrowUp
import androidx.compose.material.icons.twotone.Search
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.ai7en.filenger.ui.components.GlassTextButton
import com.ai7en.filenger.ui.components.GlassTextField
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

    var findOpen by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var repl by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val text = state.value.text
    val matches = remember(query, text) {
        if (query.isEmpty()) emptyList() else {
            val list = ArrayList<Int>()
            var i = text.indexOf(query, 0, ignoreCase = true)
            while (i >= 0 && list.size < 5000) { list.add(i); i = text.indexOf(query, i + query.length, ignoreCase = true) }
            list
        }
    }
    fun jump(forward: Boolean) {
        if (matches.isEmpty()) return
        val sel = state.value.value.selection
        val at = if (forward) matches.firstOrNull { it >= sel.max } ?: matches.first()
        else matches.lastOrNull { it + query.length <= sel.min } ?: matches.last()
        vm.select(at, at + query.length)
        focus.requestFocus()
    }

    val scheme = MaterialTheme.colorScheme
    val lang = remember(path) { SyntaxHighlighter.langFor(path.substringAfterLast('.', "")) }
    val colors = remember(scheme) { HlColors(scheme.primary, scheme.tertiary, scheme.onSurfaceVariant, scheme.secondary, scheme.primary) }
    val transformation = remember(lang, colors) {
        if (lang == null) VisualTransformation.None else object : VisualTransformation {
            private var lastIn = ""
            private var lastOut: AnnotatedString? = null
            override fun filter(text: AnnotatedString): TransformedText {
                if (text.text.length > 250_000) return TransformedText(text, OffsetMapping.Identity)
                if (text.text != lastIn || lastOut == null) {
                    lastOut = SyntaxHighlighter.highlight(text.text, lang, colors)
                    lastIn = text.text
                }
                return TransformedText(lastOut!!, OffsetMapping.Identity)
            }
        }
    }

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
                GlassIconButton(vm::undo, Icons.AutoMirrored.TwoTone.Undo, stringResource(R.string.editor_undo), enabled = state.canUndo)
                GlassIconButton(vm::redo, Icons.AutoMirrored.TwoTone.Redo, stringResource(R.string.editor_redo), enabled = state.canRedo)
                GlassIconButton({ findOpen = !findOpen }, Icons.TwoTone.Search, stringResource(R.string.editor_find))
                GlassIconButton({ vm.save(path) }, Icons.TwoTone.Save, stringResource(R.string.action_save), enabled = state.loaded && state.dirty && !state.busy)
            }
        }
        if (findOpen) {
            Spacer(Modifier.size(8.dp))
            GlassCard(Modifier.fillMaxWidth(), contentPadding = 10.dp) {
                GlassTextField(query, { query = it }, Modifier.fillMaxWidth(), label = stringResource(R.string.editor_find))
                Spacer(Modifier.size(6.dp))
                GlassTextField(repl, { repl = it }, Modifier.fillMaxWidth(), label = stringResource(R.string.editor_replace_with))
                Spacer(Modifier.size(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val sel = state.value.selection
                    val idx = matches.indexOf(sel.min).let { if (it >= 0 && sel.length == query.length) it + 1 else 0 }
                    Text(
                        if (query.isEmpty()) "" else stringResource(R.string.editor_matches, idx, matches.size),
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    GlassIconButton({ jump(false) }, Icons.TwoTone.KeyboardArrowUp, stringResource(R.string.editor_prev), enabled = matches.isNotEmpty())
                    GlassIconButton({ jump(true) }, Icons.TwoTone.KeyboardArrowDown, stringResource(R.string.editor_next), enabled = matches.isNotEmpty())
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassTextButton({ if (vm.replaceSelection(query, repl)) jump(true) else jump(true) }, enabled = matches.isNotEmpty()) {
                        Text(stringResource(R.string.editor_replace))
                    }
                    GlassTextButton({ vm.replaceAll(query, repl) }, enabled = matches.isNotEmpty()) {
                        Text(stringResource(R.string.editor_replace_all))
                    }
                }
            }
        }
        Spacer(Modifier.size(12.dp))
        GlassCard(Modifier.fillMaxWidth().weight(1f), contentPadding = 4.dp) {
            TextField(
                value = state.value,
                onValueChange = vm::onValueChange,
                visualTransformation = transformation,
                enabled = state.loaded,
                modifier = Modifier.fillMaxSize().focusRequester(focus),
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
