package com.ai7en.filenger.ui.browser

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.twotone.Delete
import com.ai7en.filenger.ui.components.GlassIconButton
import com.ai7en.filenger.R
import com.ai7en.filenger.core.fs.VFile
import com.ai7en.filenger.core.fs.parentOf
import com.ai7en.filenger.ui.components.GlassDialog
import com.ai7en.filenger.ui.components.GlassTextButton
import com.ai7en.filenger.ui.components.GlassTextField
import com.ai7en.filenger.ui.components.GlassChip
import kotlinx.coroutines.delay

private fun filterLabel(f: SearchFilter): Int = when (f) {
    SearchFilter.All -> R.string.filter_all
    SearchFilter.Images -> R.string.filter_images
    SearchFilter.Video -> R.string.filter_video
    SearchFilter.Audio -> R.string.filter_audio
    SearchFilter.Documents -> R.string.filter_docs
    SearchFilter.Archives -> R.string.filter_archives
    SearchFilter.Discs -> R.string.filter_discs
}

/** Поиск по имени в открытой папке и во всех вложенных, с фильтром по типу. */
@Composable
fun SearchDialog(vm: BrowserViewModel, onDismiss: () -> Unit) {
    val state by vm.searchState.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(SearchFilter.All) }
    var inContent by remember { mutableStateOf(false) }

    LaunchedEffect(query, filter, inContent) {
        delay(300)
        vm.search(query, filter, inContent)
    }
    DisposableEffect(Unit) { onDispose { vm.cancelSearch() } }

    GlassDialog(onDismiss) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.action_search), style = MaterialTheme.typography.titleLarge)
            GlassTextField(
                query,
                { query = it },
                Modifier.fillMaxWidth(),
                label = stringResource(R.string.search_hint),
            )
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassChip(inContent, { inContent = !inContent }, stringResource(R.string.search_in_content))
                SearchFilter.entries.forEach {
                    GlassChip(filter == it, { filter = it }, stringResource(filterLabel(it)))
                }
            }
            if (state.running) LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape))
            if (state.results.isEmpty() && !state.running && (query.isNotBlank() || filter != SearchFilter.All)) {
                Text(stringResource(R.string.search_none), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LazyColumn(Modifier.heightIn(max = 380.dp)) {
                items(state.results, key = { it.path }) { f ->
                    ResultRow(f) {
                        vm.goTo(if (f.isDir) f.path else parentOf(f.path))
                        onDismiss()
                    }
                }
            }
            if (state.truncated) {
                Text(
                    stringResource(R.string.search_more, state.results.size),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                GlassTextButton(onDismiss) { Text(stringResource(R.string.action_close)) }
            }
        }
    }
}

@Composable
fun DuplicatesDialog(vm: BrowserViewModel, onDismiss: () -> Unit) {
    val state by vm.dupState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.findDuplicates() }
    DisposableEffect(Unit) { onDispose { vm.cancelDuplicates() } }

    GlassDialog(onDismiss) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.duplicates_title), style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(R.string.duplicates_summary, state.groups.size, formatSize(state.wasted)),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.running) LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape))
            LazyColumn(Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(state.groups, key = { it[0].path }) { group ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            stringResource(R.string.duplicates_group, group.size, formatSize(group[0].size)),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        group.forEach { f ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        f.path.substringBeforeLast('/'),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                GlassIconButton({ vm.deleteDuplicate(f) }, Icons.TwoTone.Delete, stringResource(R.string.action_delete), tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                GlassTextButton(onDismiss) { Text(stringResource(R.string.action_close)) }
            }
        }
    }
}

@Composable
private fun ResultRow(f: VFile, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).clickable(onClick = onClick).padding(horizontal = 8.dp, vertical = 8.dp),
    ) {
        Text(f.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            parentOf(f.path) + if (!f.isDir) "  ·  " + formatSize(f.size) else "",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Что занимает место в открытой папке: самые тяжёлые элементы сверху, папку можно открыть. */
@Composable
fun AnalyzeDialog(vm: BrowserViewModel, onDuplicates: () -> Unit, onDismiss: () -> Unit) {
    val state by vm.analyzeState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.analyze() }
    DisposableEffect(Unit) { onDispose { vm.cancelAnalyze() } }

    GlassDialog(onDismiss) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.analyze_title), style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(R.string.analyze_total, formatSize(state.total)),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.running) LinearProgressIndicator(Modifier.fillMaxWidth().clip(CircleShape))
            LazyColumn(Modifier.heightIn(max = 400.dp)) {
                items(state.entries.take(40), key = { it.file.path }) { e ->
                    Column(
                        Modifier.fillMaxWidth()
                            .clip(MaterialTheme.shapes.small)
                            .clickable(enabled = e.file.isDir) { vm.goTo(e.file.path); onDismiss() }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(e.file.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(formatSize(e.size), style = MaterialTheme.typography.labelLarge)
                        }
                        LinearProgressIndicator(
                            progress = { if (state.total > 0) (e.size.toFloat() / state.total).coerceIn(0f, 1f) else 0f },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                            gapSize = 0.dp,
                            drawStopIndicator = {},
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                GlassTextButton(onDuplicates) { Text(stringResource(R.string.duplicates_title)) }
                GlassTextButton(onDismiss) { Text(stringResource(R.string.action_close)) }
            }
        }
    }
}
