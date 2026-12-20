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
import androidx.compose.foundation.background
import androidx.compose.material.icons.twotone.FolderOpen
import com.ai7en.filenger.ui.components.GlassChip
import androidx.compose.material.icons.twotone.SwapHoriz
import androidx.compose.material.icons.twotone.CompareArrows
import androidx.compose.material.icons.twotone.VideogameAsset
import androidx.compose.material.icons.twotone.PlayArrow
import androidx.compose.material.icons.twotone.SportsEsports
import androidx.compose.material.icons.twotone.SelectAll
import androidx.compose.material.icons.twotone.PushPin
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.basicMarquee
import androidx.compose.material.icons.twotone.Code
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import com.ai7en.filenger.ui.components.reliefBleed
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.material.icons.twotone.GridView
import androidx.compose.material.icons.twotone.History
import androidx.compose.material.icons.twotone.Restore
import androidx.compose.material.icons.twotone.Schedule
import androidx.compose.material.icons.twotone.Category
import androidx.compose.material.icons.twotone.SortByAlpha
import androidx.compose.material.icons.twotone.Share
import androidx.compose.material.icons.twotone.Info
import androidx.compose.material.icons.twotone.Transform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material.icons.twotone.NoteAdd
import com.ai7en.filenger.ui.components.GlassMenuItem
import com.ai7en.filenger.ui.components.GlassMenuDivider
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import com.ai7en.filenger.ui.shareFiles
import androidx.compose.material.icons.twotone.Lock
import androidx.compose.material.icons.twotone.Palette
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.twotone.InsertDriveFile
import androidx.compose.material.icons.automirrored.twotone.OpenInNew
import androidx.compose.material.icons.automirrored.twotone.Sort
import androidx.compose.material.icons.twotone.ArrowDownward
import androidx.compose.material.icons.twotone.ArrowUpward
import androidx.compose.material.icons.twotone.Add
import androidx.compose.material.icons.twotone.Close
import androidx.compose.material.icons.twotone.DonutLarge
import androidx.compose.material.icons.twotone.Search
import androidx.compose.material.icons.twotone.ContentCopy
import androidx.compose.material.icons.twotone.ContentCut
import androidx.compose.material.icons.twotone.ContentPaste
import androidx.compose.material.icons.twotone.Audiotrack
import androidx.compose.material.icons.twotone.Autorenew
import androidx.compose.material.icons.twotone.Build
import androidx.compose.material.icons.twotone.Check
import androidx.compose.material.icons.twotone.CreateNewFolder
import androidx.compose.material.icons.twotone.Delete
import androidx.compose.material.icons.twotone.Description
import androidx.compose.material.icons.twotone.DriveFileRenameOutline
import androidx.compose.material.icons.twotone.Folder
import androidx.compose.material.icons.twotone.FolderZip
import androidx.compose.material.icons.twotone.Image
import androidx.compose.material.icons.twotone.Movie
import androidx.compose.material.icons.twotone.MoreVert
import androidx.compose.material.icons.twotone.PictureAsPdf
import androidx.compose.material.icons.twotone.Refresh
import androidx.compose.material.icons.twotone.Storage
import androidx.compose.material.icons.twotone.Unarchive
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import com.ai7en.filenger.ui.components.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.ai7en.filenger.R
import com.ai7en.filenger.core.archive.ArchiveManager
import com.ai7en.filenger.core.fs.FileKind
import com.ai7en.filenger.core.fs.VFile
import com.ai7en.filenger.core.fs.extension
import com.ai7en.filenger.core.fs.kind
import com.ai7en.filenger.data.SortField
import com.ai7en.filenger.data.TabInfo
import com.ai7en.filenger.ui.components.GlassAlertDialog
import com.ai7en.filenger.ui.components.GlassTextField
import com.ai7en.filenger.ui.components.GlassTextButton
import com.ai7en.filenger.ui.components.GlassButton
import com.ai7en.filenger.ui.components.GlassCard
import com.ai7en.filenger.ui.components.StatusBarGlass
import com.ai7en.filenger.ui.components.GlassDropdownMenu
import com.ai7en.filenger.ui.components.GlassIconButton
import com.ai7en.filenger.ui.components.GlassIconTile
import com.ai7en.filenger.ui.components.GlassDialog
import com.ai7en.filenger.ui.components.glassSource
import com.ai7en.filenger.ui.convert.ConvertDialog
import com.ai7en.filenger.ui.openWith
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import java.io.File
import java.text.DateFormat
import java.util.Date

private fun hasStorageAccess(ctx: android.content.Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Environment.isExternalStorageManager()
    else ctx.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == android.content.pm.PackageManager.PERMISSION_GRANTED

internal fun formatSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val units = arrayOf("KB", "MB", "GB", "TB")
    var v = bytes.toDouble()
    var i = -1
    while (v >= 1024 && i < units.lastIndex) { v /= 1024; i++ }
    return String.format("%.1f %s", v, units[i])
}

private val CodeExt = setOf("kt", "kts", "java", "py", "js", "ts", "c", "h", "cpp", "sh", "html", "css", "gradle", "json", "xml", "yml", "yaml")

/** Цвета по типу файла: одинаковы во всех палитрах, чтобы тип читался с первого взгляда в длинном списке. */
private fun kindTint(file: VFile): Color = when (file.kind()) {
    FileKind.Folder -> Color(0xFFFFB454)
    FileKind.Image -> Color(0xFFFF7FB0)
    FileKind.Video -> Color(0xFFA48BFF)
    FileKind.Audio -> Color(0xFF4FD9C0)
    FileKind.Archive -> Color(0xFFFF9A5C)
    FileKind.Pdf -> Color(0xFFFF6B6B)
    FileKind.Disc -> Color(0xFFC9A6FF)
    FileKind.Text -> if (file.extension() in CodeExt) Color(0xFF6FDC8C) else Color(0xFF6FA8FF)
    FileKind.Other -> com.ai7en.filenger.ui.components.RomIcons.forExtension(file.extension())?.tint ?: Color(0xFF9AA8C0)
}

/** Всё, что строка выводит из самого файла, считается один раз на файл, а не при каждой перерисовке при прокрутке. */
@androidx.compose.runtime.Immutable
private class RowInfo(val kind: FileKind, val icon: ImageVector, val tint: Color, val ext: String, val meta: String)

private val rowDateFormat: DateFormat by lazy { DateFormat.getDateInstance(DateFormat.MEDIUM) }

private fun rowInfo(file: VFile) = RowInfo(
    kind = file.kind(),
    icon = iconFor(file),
    tint = kindTint(file),
    ext = file.extension().uppercase(),
    meta = buildString {
        if (!file.isDir) append(formatSize(file.size)).append(" · ")
        if (file.modified > 0) append(rowDateFormat.format(Date(file.modified)))
    },
)

private fun iconFor(file: VFile): ImageVector = when (file.kind()) {
    FileKind.Folder -> Icons.TwoTone.Folder
    FileKind.Text -> if (file.extension() in CodeExt) Icons.TwoTone.Code else Icons.TwoTone.Description
    FileKind.Audio -> Icons.TwoTone.Audiotrack
    FileKind.Video -> Icons.TwoTone.Movie
    FileKind.Image -> Icons.TwoTone.Image
    FileKind.Pdf -> Icons.TwoTone.PictureAsPdf
    FileKind.Archive -> Icons.TwoTone.FolderZip
    FileKind.Disc -> Icons.TwoTone.Storage
    FileKind.Other -> com.ai7en.filenger.ui.components.RomIcons.forExtension(file.extension())?.icon ?: Icons.AutoMirrored.TwoTone.InsertDriveFile
}

/** Бейдж расширения справа в строке. */
@Composable
private fun ExtBadge(text: String, tint: Color) {
    Text(
        text,
        Modifier
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.16f))
            .border(1.dp, tint.copy(alpha = 0.5f), CircleShape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        color = tint,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
    )
}

@Composable
fun BrowserScreen(
    onOpenEditor: (String) -> Unit,
    onOpenMedia: (String) -> Unit,
    onOpenImage: (String) -> Unit,
    onOpenPdf: (String) -> Unit,
    vm: BrowserViewModel = hiltViewModel(),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var hasAccess by remember { mutableStateOf(hasStorageAccess(ctx)) }
    var showNewFolder by remember { mutableStateOf(false) }
    var showNewFile by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<VFile?>(null) }
    var deleteTargets by remember { mutableStateOf<List<VFile>?>(null) }
    var optionsTarget by remember { mutableStateOf<VFile?>(null) }
    var patchFile by remember { mutableStateOf<VFile?>(null) }
    var patchRom by remember { mutableStateOf<File?>(null) }
    var convertPath by remember { mutableStateOf<String?>(null) }

    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    // Без разрешения на уведомления фоновая задача всё равно работает, просто без прогресса в шторке.
    val requestNotifications = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    val legacyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        hasAccess = hasStorageAccess(ctx)
        if (hasAccess) vm.refresh()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        val now = hasStorageAccess(ctx)
        if (now && !hasAccess) vm.refresh()
        hasAccess = now
    }

    var backProgress by androidx.compose.runtime.mutableFloatStateOf(0f)
    androidx.activity.compose.PredictiveBackHandler(enabled = state.selected.isNotEmpty() || !state.atRoot || state.nested) { events ->
        try {
            events.collect { backProgress = it.progress }
            vm.back()
        } catch (_: kotlinx.coroutines.CancellationException) {
            // жест отменён — список возвращается на место
        } finally {
            backProgress = 0f
        }
    }

    val needsPermission = state.isLocal && !state.nested && !hasAccess

    val guarded: (String, () -> Unit) -> Unit = { path, go ->
        if (vm.needsUnlock(path)) authenticate(ctx, ctx.getString(R.string.protect_prompt)) { vm.unlock(path); go() } else go()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { vm.relock() }
    val openReq by vm.openRequest.collectAsStateWithLifecycle()
    LaunchedEffect(openReq) {
        openReq?.let { p -> vm.consumeOpenRequest(); guarded(p) { vm.goTo(p) } }
    }
    var showBatch by remember { mutableStateOf(false) }
    var showJournal by remember { mutableStateOf(false) }
    var protectConfirm by remember { mutableStateOf<VFile?>(null) }
    val journalEntries by vm.journalEntries.collectAsStateWithLifecycle()
    val undoBar by vm.undoBar.collectAsStateWithLifecycle()
    if (showBatch) BatchRenameDialog(
        files = vm.selectedFiles(),
        existing = state.items.map { it.name }.toSet(),
        onApply = vm::renameMany,
        onDismiss = { showBatch = false },
    )
    if (showJournal) JournalDialog(journalEntries, vm::undo) { showJournal = false }
    protectConfirm?.let { f ->
        GlassAlertDialog(
            onDismissRequest = { protectConfirm = null },
            text = { Text(stringResource(R.string.protect_confirm)) },
            confirmButton = {
                GlassButton({
                    protectConfirm = null
                    if (canAuthenticate(ctx)) { vm.setProtected(f.path, true); vm.unlock(f.path) }
                    else android.widget.Toast.makeText(ctx, R.string.protect_need_lock, android.widget.Toast.LENGTH_LONG).show()
                }) { Text(stringResource(R.string.action_ok)) }
            },
            dismissButton = { GlassTextButton({ protectConfirm = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }

    val openFile: (VFile) -> Unit = { f ->
        if (state.isLocal && !f.isDir && !state.nested) vm.addRecent(f.path)
        when (f.kind()) {
            FileKind.Folder -> guarded(f.path) { vm.open(f) }
            FileKind.Text -> onOpenEditor(f.path)
            FileKind.Audio, FileKind.Video -> onOpenMedia(f.path)
            FileKind.Image -> onOpenImage(f.path)
            FileKind.Pdf -> onOpenPdf(f.path)
            FileKind.Archive -> vm.openArchive(f)
            FileKind.Disc -> if (state.isLocal) convertPath = f.path else optionsTarget = f
            FileKind.Other -> optionsTarget = f
        }
    }

    var showSearch by remember { mutableStateOf(false) }
    var showRecent by remember { mutableStateOf(false) }
    var showCompare by remember { mutableStateOf(false) }
    var showBatchConvert by remember { mutableStateOf(false) }
    var showActions by remember { mutableStateOf(false) }
    var showRoms by remember { mutableStateOf(false) }
    var showRomRename by remember { mutableStateOf(false) }
    var emuTarget by remember { mutableStateOf<VFile?>(null) }
    if (showRomRename) RomRenameDialog(
        files = vm.selectedFiles().filter { !it.isDir && com.ai7en.filenger.data.RomConsole.of(it.extension()) != null },
        existing = state.items.map { it.name }.toSet(),
        onApply = vm::renameMany,
        onDismiss = { showRomRename = false },
    )
    emuTarget?.let { f ->
        val console = com.ai7en.filenger.data.RomConsole.of(f.extension())
        if (console != null) EmulatorPickerDialog(
            file = File(f.path),
            console = console,
            onPicked = { pkg, remember ->
                emuTarget = null
                if (remember) vm.setEmulator(console, pkg)
                if (!launchInEmulator(ctx, File(f.path), pkg)) android.widget.Toast.makeText(ctx, R.string.emu_failed, android.widget.Toast.LENGTH_SHORT).show()
            },
            onDismiss = { emuTarget = null },
        )
    }
    if (showRoms) RomLibraryDialog(vm) { showRoms = false }
    val fileCompare by vm.fileCompare.collectAsStateWithLifecycle()
    if (fileCompare != null) FileCompareDialog(vm) { vm.closeFileCompare() }
    var extractFiles by remember { mutableStateOf<List<VFile>?>(null) }
    if (showBatchConvert) {
        val files = vm.selectedFiles()
        val options = vm.batchConverters()
        GlassAlertDialog(
            onDismissRequest = { showBatchConvert = false },
            title = { Text(stringResource(R.string.batch_conv_title, files.size)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { c ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(c.labelRes), Modifier.weight(1f))
                            GlassButton({ showBatchConvert = false; requestNotifications(); vm.convertBatch(files, c) }, enabled = c.available) { Text(stringResource(R.string.action_convert)) }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { GlassTextButton({ showBatchConvert = false }) { Text(stringResource(R.string.action_close)) } },
        )
    }
    var propsTarget by remember { mutableStateOf<VFile?>(null) }
    propsTarget?.let { PropertiesDialog(it, vm.resolveLocalOrNull(it)) { propsTarget = null } }
    if (showCompare) CompareDialog(vm) { showCompare = false }
    if (showRecent) RecentDialog(state.recent, onOpen = { showRecent = false; openFile(it) }, onClear = vm::clearRecent) { showRecent = false }
    var showAnalyze by remember { mutableStateOf(false) }
    if (showSearch) SearchDialog(vm) { showSearch = false }
    var showDuplicates by remember { mutableStateOf(false) }
    var showCleanup by remember { mutableStateOf(false) }
    if (showAnalyze) AnalyzeDialog(vm, onDuplicates = { showAnalyze = false; showDuplicates = true }, onCleanup = { showAnalyze = false; showCleanup = true }) { showAnalyze = false }
    if (showCleanup) CleanupDialog(vm, trashOn = vm.trashEnabled()) { showCleanup = false }
    if (showDuplicates) DuplicatesDialog(vm) { showDuplicates = false }
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    LaunchedEffect(state.restoreSeq) {
        if (state.gridView) gridState.scrollToItem(state.restoreIndex, state.restoreOffset)
        else listState.scrollToItem(state.restoreIndex, state.restoreOffset)
        // Дальше запоминаем, докуда пролистал пользователь в этой папке.
        if (state.gridView) snapshotFlow { gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset }.collect { vm.noteScroll(it.first, it.second) }
        else snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }.collect { vm.noteScroll(it.first, it.second) }
    }
    val density = LocalDensity.current
    var topBarHeight by remember { mutableStateOf(0.dp) }
    val tabs by vm.tabs.collectAsStateWithLifecycle()

    Box(
        Modifier.fillMaxSize().then(
            if (backProgress > 0f) Modifier.graphicsLayer {
                val s = 1f - 0.08f * backProgress
                scaleX = s
                scaleY = s
                alpha = 1f - 0.25f * backProgress
                shape = RoundedCornerShape(28.dp)
                clip = true
            } else Modifier,
        ),
    ) {
        val listTop = topBarHeight + 8.dp
        // Своё дерево на каждую папку: старый список не остаётся поверх нового при входе и выходе.
        // Потянуть вниз на верху списка: заново прочитать папку.
        var pulling by remember { mutableStateOf(false) }
        androidx.compose.runtime.LaunchedEffect(pulling, state.loading) {
            if (pulling && !state.loading) {
                kotlinx.coroutines.delay(500)
                if (!state.loading) pulling = false
            }
        }
        val pullState = androidx.compose.material3.pulltorefresh.rememberPullToRefreshState()
        androidx.compose.material3.pulltorefresh.PullToRefreshBox(
            isRefreshing = pulling,
            onRefresh = { pulling = true; vm.refresh() },
            state = pullState,
            modifier = Modifier.fillMaxSize(),
            indicator = {
                androidx.compose.material3.pulltorefresh.PullToRefreshDefaults.Indicator(
                    state = pullState,
                    isRefreshing = pulling,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = listTop),
                    containerColor = MaterialTheme.colorScheme.surface,
                    color = MaterialTheme.colorScheme.primary,
                )
            },
        ) {
        androidx.compose.runtime.key(state.path) {
        when {
            needsPermission -> PermissionCard(Modifier.padding(top = listTop).padding(horizontal = 16.dp)) {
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
            state.error != null -> GlassCard(Modifier.fillMaxWidth().padding(top = listTop).padding(horizontal = 16.dp)) {
                Text(state.error ?: "", color = MaterialTheme.colorScheme.error)
            }
            state.items.isEmpty() && !state.loading -> GlassCard(Modifier.fillMaxWidth().padding(top = listTop).padding(horizontal = 16.dp)) {
                Text(stringResource(R.string.files_empty), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            state.gridView -> LazyVerticalGrid(
                GridCells.Adaptive(116.dp),
                state = gridState,
                modifier =
                Modifier.fillMaxSize().glassSource(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = listTop, bottom = 180.dp),
            ) {
                gridItems(state.items, key = { it.path }, contentType = { if (it.isDir) 0 else 1 }) { file ->
                    GridTile(
                        file = file,
                        showThumbnail = state.isLocal,
                        selected = file.path in state.selected,
                        tag = state.tags[file.path],
                        onClick = { if (state.selected.isNotEmpty()) vm.toggleSelect(file) else openFile(file) },
                        onLongClick = { if (state.readOnly) optionsTarget = file else vm.toggleSelect(file) },
                        onMore = { optionsTarget = file },
                    )
                }
            }
            else -> LazyColumn(
                Modifier.fillMaxSize().glassSource(),
                state = listState,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = listTop, bottom = 180.dp),
            ) {
                items(state.items, key = { it.path }, contentType = { if (it.isDir) 0 else 1 }) { file ->
                    FileRow(
                        modifier = Modifier.animateItem(),
                        file = file,
                        showThumbnail = state.isLocal,
                        selected = file.path in state.selected,
                        tag = state.tags[file.path],
                        onClick = {
                            if (state.selected.isNotEmpty()) vm.toggleSelect(file) else openFile(file)
                        },
                        onLongClick = { if (state.readOnly) optionsTarget = file else vm.toggleSelect(file) },
                        onMore = { optionsTarget = file },
                    )
                }
            }
        }
        }
        }

        // Шапка и вкладки лежат поверх списка: он прокручивается под размытым стеклом.
        StatusBarGlass(topBarHeight, Modifier.align(Alignment.TopCenter))
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .onSizeChanged { topBarHeight = with(density) { it.height.toDp() } }
                .statusBarsPadding()
                .padding(horizontal = 16.dp),
        ) {
            Spacer(Modifier.size(8.dp))
            HeaderCard(state, vm::up, vm::refresh, vm::setSort, vm::toggleFoldersFirst, { showSearch = true }, { showAnalyze = true }, { showRecent = true }, vm::toggleGrid, { showCompare = true }, { showJournal = true }, { showRoms = true }, { p -> guarded(p) { vm.goTo(p) } }, vm::togglePin)
            Spacer(Modifier.size(8.dp))
            TabStrip(tabs, vm::selectTab, vm::closeTab, vm::newTab)
            val usedTags = state.tags.values.toSet().sorted()
            if (usedTags.isNotEmpty() && state.isLocal) {
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    usedTags.forEach { c ->
                        val on = state.tagFilter == c
                        Box(
                            Modifier.size(48.dp).clip(CircleShape).clickable { vm.setTagFilter(c) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                Modifier.size(if (on) 26.dp else 20.dp).clip(CircleShape).background(TagColors[c.coerceIn(0, 5)])
                                    .border(if (on) 3.dp else 1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = if (on) 0.9f else 0.25f), CircleShape),
                            )
                        }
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
                undoBar?.let { b -> UndoBar(b, onUndo = { vm.undo(b.id) }, onTimeout = { vm.dismissUndoBar(b.id) }) }
                if (state.selected.isNotEmpty()) {
                    SelectionBar(
                        count = state.selected.size,
                        onSelectAll = vm::selectAll,
                        onActions = { showActions = true },
                    )
                } else if (!state.readOnly) {
                    if (state.clipCount > 0) {
                        GlassCard(shape = CircleShape, strong = true, contentPadding = 0.dp) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Row(
                                    Modifier.clip(CircleShape).clickable { requestNotifications(); vm.paste() }
                                        .padding(start = 16.dp, end = 12.dp).height(48.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(Icons.TwoTone.ContentPaste, null)
                                    Text(
                                        stringResource(R.string.action_paste) + " (${state.clipCount})",
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                                GlassIconButton(vm::clearClip, Icons.TwoTone.Close, stringResource(R.string.clip_clear))
                            }
                        }
                    }
                    var addMenu by remember { mutableStateOf(false) }
                    Box {
                        GlassCard(
                            shape = CircleShape,
                            strong = true,
                            onClick = { addMenu = true },
                            contentPadding = 14.dp,
                        ) { Icon(Icons.TwoTone.Add, stringResource(R.string.action_new)) }
                        GlassDropdownMenu(expanded = addMenu, onDismissRequest = { addMenu = false }) {
                            GlassMenuItem(stringResource(R.string.action_new_folder), { addMenu = false; showNewFolder = true }, Icons.TwoTone.CreateNewFolder)
                            if (!state.readOnly) GlassMenuItem(stringResource(R.string.action_new_file), { addMenu = false; showNewFile = true }, Icons.TwoTone.NoteAdd)
                        }
                    }
                }
            }
        }

        if (state.loading) CircularProgressIndicator(Modifier.align(Alignment.Center))
    }

    if (showNewFile) NameDialog(
        title = stringResource(R.string.action_new_file),
        initial = "",
        onDismiss = { showNewFile = false },
        onConfirm = { vm.createFile(it); showNewFile = false },
    )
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
    deleteTargets?.let { targets ->
        GlassAlertDialog(
            onDismissRequest = { deleteTargets = null },
            text = { Text(stringResource(R.string.files_delete_confirm, targets.size)) },
            confirmButton = {
                GlassButton({ vm.delete(targets); deleteTargets = null }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = { GlassTextButton({ deleteTargets = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    optionsTarget?.let { f ->
        val kind = f.kind()
        FileOptionsDialog(
            file = f,
            onDismiss = { optionsTarget = null },
            canModify = !state.readOnly,
            canOpen = kind != FileKind.Other,
            canOpenWith = !f.isDir,
            canExtract = kind == FileKind.Archive && state.isLocal && ArchiveManager.formatOf(f.name) != null,
            canConvert = kind == FileKind.Disc && state.isLocal,
            canArchive = state.isLocal && !state.readOnly,
            canBrowse = state.isLocal && f.extension() in setOf("iso", "cso", "chd", "bin"),
            onBrowse = { optionsTarget = null; vm.openIso(f) },
            canPatch = state.isLocal && !state.nested && !f.isDir && com.ai7en.filenger.core.patch.RomPatcher.isPatch(f.name),
            onPatch = { optionsTarget = null; patchFile = f; patchRom = null },
            canEmulate = state.isLocal && !state.nested && !f.isDir && com.ai7en.filenger.data.RomConsole.of(f.extension()) != null,
            onEmulate = {
                optionsTarget = null
                val console = com.ai7en.filenger.data.RomConsole.of(f.extension())
                val pkg = console?.let { vm.emulatorFor(it) }
                if (!launchInEmulator(ctx, File(f.path), pkg)) emuTarget = f
            },
            onPickEmulator = { optionsTarget = null; emuTarget = f },
            tag = state.tags[f.path],
            onTag = { c -> vm.setTag(f.path, c) },
            canTag = state.isLocal && !state.nested,
            onProps = { optionsTarget = null; propsTarget = f },
            canShare = !f.isDir,
            onShare = {
                optionsTarget = null
                scope.launch {
                    runCatching { vm.resolveLocal(f) }
                        .onSuccess { shareFiles(ctx, listOf(it)) }
                        .onFailure { e -> android.widget.Toast.makeText(ctx, e.message ?: "", android.widget.Toast.LENGTH_SHORT).show() }
                }
            },
            canProtect = f.isDir && state.isLocal && !state.nested,
            protectedNow = f.path in state.protectedDirs,
            onProtect = {
                optionsTarget = null
                if (f.path in state.protectedDirs) authenticate(ctx, ctx.getString(R.string.protect_prompt)) { vm.setProtected(f.path, false) }
                else protectConfirm = f
            },
            canPin = f.isDir && state.isLocal,
            pinned = f.path in state.pinned,
            onPin = { optionsTarget = null; vm.togglePin(f.path) },
            onOpen = { optionsTarget = null; openFile(f) },
            onOpenWith = {
                optionsTarget = null
                scope.launch {
                    runCatching { vm.resolveLocal(f) }
                        .onSuccess { openWith(ctx, it) }
                        .onFailure { e -> android.widget.Toast.makeText(ctx, e.message ?: "", android.widget.Toast.LENGTH_SHORT).show() }
                }
            },
            onExtract = { optionsTarget = null; vm.extract(f) },
            onConvert = { optionsTarget = null; requestNotifications(); convertPath = f.path },
            onArchive = { optionsTarget = null; vm.archive(listOf(f)) },
            onRename = { optionsTarget = null; renameTarget = f },
            onDelete = { optionsTarget = null; deleteTargets = listOf(f) },
        )
    }
    if (showActions && state.selected.isNotEmpty()) {
        val files = vm.selectedFiles()
        val archives = if (state.isLocal) files.filter { !it.isDir && ArchiveManager.formatOf(it.name) != null } else emptyList()
        val converters = vm.batchConverters()
        SelectionActionsDialog(
            count = files.size,
            showCut = !state.readOnly,
            archivesCount = archives.size,
            canConvert = converters.isNotEmpty(),
            canRomRename = state.isLocal && !state.readOnly && files.any { !it.isDir && com.ai7en.filenger.data.RomConsole.of(it.extension()) != null },
            onRomRename = { showActions = false; showRomRename = true },
            canCompareFiles = state.isLocal && files.size == 2 && files.none { it.isDir },
            onCompareFiles = { showActions = false; vm.compareFiles(files[0], files[1]) },
            onDismiss = { showActions = false },
            onSelectAll = { showActions = false; vm.selectAll() },
            onInvert = { showActions = false; vm.invertSelection() },
            onCopy = { showActions = false; vm.copySelected(false) },
            onCut = { showActions = false; vm.copySelected(true) },
            onRename = { showActions = false; if (files.size == 1) renameTarget = files.single() else showBatch = true },
            onExtract = { showActions = false; extractFiles = archives },
            onArchive = { showActions = false; vm.archive(files) },
            onConvert = { showActions = false; showBatchConvert = true },
            onShare = {
                showActions = false
                scope.launch {
                    runCatching { files.filter { !it.isDir }.map { vm.resolveLocal(it) } }
                        .onSuccess { shareFiles(ctx, it) }
                        .onFailure { e -> android.widget.Toast.makeText(ctx, e.message ?: "", android.widget.Toast.LENGTH_SHORT).show() }
                }
            },
            onDelete = { showActions = false; deleteTargets = files },
        )
    }
    extractFiles?.let { list ->
        ExtractDialog(
            count = list.size,
            start = File(state.path).takeIf { it.isDirectory } ?: android.os.Environment.getExternalStorageDirectory(),
            onConfirm = { mode, dest, del -> extractFiles = null; requestNotifications(); vm.extractMany(list, mode, dest, del) },
            onDismiss = { extractFiles = null },
        )
    }
    patchFile?.let { pf ->
        val rom = patchRom
        if (rom == null) {
            RomPickerDialog(
                start = File(pf.path).parentFile ?: android.os.Environment.getExternalStorageDirectory(),
                onPick = { patchRom = it },
                onDismiss = { patchFile = null },
            )
        } else {
            PatchNameDialog(
                rom = rom,
                onConfirm = { name ->
                    requestNotifications()
                    vm.applyPatch(File(pf.path), rom, name)
                    patchFile = null
                    patchRom = null
                },
                onDismiss = { patchFile = null; patchRom = null },
            )
        }
    }
    convertPath?.let { path ->
        ConvertDialog(path, onDismiss = { convertPath = null })
    }
    state.message?.let {
        GlassAlertDialog(
            onDismissRequest = vm::clearMessage,
            text = { Text(stringResource(it)) },
            confirmButton = { GlassButton(vm::clearMessage) { Text(stringResource(R.string.action_ok)) } },
        )
    }
    state.dialogError?.let {
        GlassAlertDialog(
            onDismissRequest = vm::clearDialogError,
            text = { Text(it) },
            confirmButton = { GlassButton(vm::clearDialogError) { Text(stringResource(R.string.action_ok)) } },
        )
    }
}

@Composable
private fun HeaderCard(
    state: BrowserState,
    onUp: () -> Unit,
    onRefresh: () -> Unit,
    onSort: (SortField) -> Unit,
    onFoldersFirst: () -> Unit,
    onSearch: () -> Unit,
    onAnalyze: () -> Unit,
    onRecent: () -> Unit,
    onGrid: () -> Unit,
    onCompare: () -> Unit,
    onJournal: () -> Unit,
    onRoms: () -> Unit,
    onPinnedGo: (String) -> Unit,
    onUnpin: (String) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    var pinMenu by remember { mutableStateOf(false) }
    GlassCard(Modifier.fillMaxWidth(), strong = true, contentPadding = 8.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassIconButton(onUp, Icons.TwoTone.ArrowUpward, stringResource(R.string.action_up), enabled = !state.atRoot || state.nested)
            Spacer(Modifier.size(6.dp))
            Column(Modifier.weight(1f)) {
                val title = if (state.selected.isNotEmpty()) stringResource(R.string.files_selected, state.selected.size)
                else state.label ?: stringResource(R.string.files_local)
                Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    state.path,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (state.isLocal && !state.nested) StorageInfo(state.path)
            }
            GlassIconButton(onSearch, Icons.TwoTone.Search, stringResource(R.string.action_search))
            Spacer(Modifier.size(4.dp))
            Box {
                GlassIconButton({ menu = true }, Icons.AutoMirrored.TwoTone.Sort, stringResource(R.string.sort_title))
                GlassDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    listOf(
                        Triple(SortField.Name, R.string.sort_name, Icons.TwoTone.SortByAlpha),
                        Triple(SortField.Size, R.string.sort_size, Icons.TwoTone.Storage),
                        Triple(SortField.Date, R.string.sort_date, Icons.TwoTone.Schedule),
                        Triple(SortField.Type, R.string.sort_type, Icons.TwoTone.Category),
                    ).forEach { (field, label, icon) ->
                        GlassMenuItem(
                            text = stringResource(label),
                            icon = icon,
                            selected = state.sortField == field,
                            onClick = { onSort(field) },
                            trailing = {
                                if (state.sortField == field) Icon(
                                    if (state.sortAscending) Icons.TwoTone.ArrowUpward else Icons.TwoTone.ArrowDownward,
                                    null,
                                    Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            },
                        )
                    }
                    GlassMenuDivider()
                    GlassMenuItem(
                        text = stringResource(R.string.sort_folders_first),
                        icon = Icons.TwoTone.Folder,
                        selected = state.foldersFirst,
                        onClick = onFoldersFirst,
                        trailing = { if (state.foldersFirst) Icon(Icons.TwoTone.Check, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary) },
                    )
                    GlassMenuDivider()
                    GlassMenuItem(stringResource(if (state.gridView) R.string.menu_list else R.string.menu_grid), { menu = false; onGrid() }, Icons.TwoTone.GridView)
                    GlassMenuItem(stringResource(R.string.menu_recent), { menu = false; onRecent() }, Icons.TwoTone.History)
                    GlassMenuItem(stringResource(R.string.menu_journal), { menu = false; onJournal() }, Icons.TwoTone.Restore)
                    GlassMenuItem(stringResource(R.string.menu_compare), { menu = false; onCompare() }, Icons.TwoTone.SwapHoriz)
                    GlassMenuItem(stringResource(R.string.menu_analyze), { menu = false; onAnalyze() }, Icons.TwoTone.DonutLarge)
                    GlassMenuItem(stringResource(R.string.menu_roms), { menu = false; onRoms() }, Icons.TwoTone.VideogameAsset)
                    GlassMenuDivider()
                    GlassMenuItem(stringResource(R.string.action_refresh), { menu = false; onRefresh() }, Icons.TwoTone.Refresh)
                }
            }
            Spacer(Modifier.size(4.dp))
            Box {
                GlassIconButton({ pinMenu = true }, Icons.TwoTone.PushPin, stringResource(R.string.menu_pinned), enabled = state.isLocal)
                GlassDropdownMenu(expanded = pinMenu, onDismissRequest = { pinMenu = false }) {
                    if (state.pinned.isEmpty()) {
                        Text(
                            stringResource(R.string.pinned_empty),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.widthIn(max = 260.dp).padding(horizontal = 18.dp, vertical = 14.dp),
                        )
                    }
                    state.pinned.forEach { p ->
                        GlassMenuItem(
                            text = p.substringAfterLast('/').ifEmpty { p },
                            icon = Icons.TwoTone.Folder,
                            selected = state.path == p,
                            onClick = { pinMenu = false; onPinnedGo(p) },
                            trailing = {
                                Box(
                                    Modifier.size(40.dp).clip(CircleShape).clickable { onUnpin(p) },
                                    contentAlignment = Alignment.Center,
                                ) { Icon(Icons.TwoTone.Close, stringResource(R.string.action_unpin), Modifier.size(18.dp)) }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GridTile(
    file: VFile,
    showThumbnail: Boolean,
    selected: Boolean,
    tag: Int?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMore: () -> Unit,
) {
    val info = remember(file) { rowInfo(file) }
    val kind = info.kind
    GlassCard(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        highlight = selected,
        blur = false,
        onClick = onClick,
        onLongClick = onLongClick,
        contentPadding = 8.dp,
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.fillMaxWidth().height(84.dp), contentAlignment = Alignment.Center) {
                if (showThumbnail && (kind == FileKind.Image || kind == FileKind.Video)) {
                    AsyncImage(
                        model = remember(file) { com.ai7en.filenger.data.ThumbRequest(File(file.path), file.modified) },
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)),
                    )
                } else {
                    GlassIconTile(info.icon, info.tint, size = 56.dp)
                }
                if (tag != null) TagDot(tag, Modifier.align(Alignment.TopStart).padding(4.dp), size = 14)
                if (selected) {
                    Box(
                        Modifier.align(Alignment.TopEnd).size(24.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.TwoTone.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onPrimary) }
                }
            }
            Spacer(Modifier.size(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    file.name,
                    Modifier.weight(1f).padding(start = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Box(
                    Modifier.size(48.dp).clip(CircleShape).clickable(onClick = onMore),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.TwoTone.MoreVert, stringResource(R.string.action_options), Modifier.size(20.dp)) }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun FileRow(
    modifier: Modifier = Modifier,
    file: VFile,
    showThumbnail: Boolean,
    selected: Boolean,
    tag: Int?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMore: () -> Unit,
) {
    val info = remember(file) { rowInfo(file) }
    val kind = info.kind
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    // Длинное имя медленно бежит, пока строку удерживают пальцем и пока она выбрана.
    val scrolling = pressed || selected
    GlassCard(
        modifier.fillMaxWidth(),
        interactionSource = source,
        shape = RoundedCornerShape(22.dp),
        highlight = selected,
        blur = false,
        onClick = onClick,
        onLongClick = onLongClick,
        contentPadding = 10.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (showThumbnail && (kind == FileKind.Image || kind == FileKind.Video)) {
                AsyncImage(
                    model = remember(file) { com.ai7en.filenger.data.ThumbRequest(File(file.path), file.modified) },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)),
                )
            } else {
                GlassIconTile(info.icon, info.tint)
            }
            Spacer(Modifier.size(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    file.name,
                    modifier = if (scrolling) Modifier.basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = 300, repeatDelayMillis = 1200, velocity = 28.dp) else Modifier,
                    maxLines = 1,
                    overflow = if (scrolling) TextOverflow.Clip else TextOverflow.Ellipsis,
                )
                val meta = info.meta
                if (meta.isNotEmpty()) Text(
                    meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (tag != null) {
                TagDot(tag)
                Spacer(Modifier.size(6.dp))
            }
            val ext = info.ext
            if (!file.isDir && ext.isNotEmpty() && ext.length <= 5) {
                ExtBadge(ext, info.tint)
                Spacer(Modifier.size(4.dp))
            }
            if (selected) {
                Box(
                    Modifier.size(24.dp).clip(CircleShape)
                        .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.7f), MaterialTheme.colorScheme.primary))),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.TwoTone.Check, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onPrimary) }
            }
            GlassIconButton(onMore, Icons.TwoTone.MoreVert, stringResource(R.string.action_options))
        }
    }
}

/** Компактная панель выбора: счётчик, «Все» и «Действия». Размеры фиксированы, ничего не прыгает. */
@Composable
private fun SelectionBar(count: Int, onSelectAll: () -> Unit, onActions: () -> Unit) {
    GlassCard(shape = RoundedCornerShape(30.dp), strong = true, contentPadding = 6.dp) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                stringResource(R.string.selected_count, count),
                Modifier.padding(start = 14.dp, end = 8.dp),
                style = MaterialTheme.typography.titleSmall,
            )
            GlassTextButton(onSelectAll) { Text(stringResource(R.string.action_select_all_short)) }
            GlassButton(onActions) { Text(stringResource(R.string.action_actions)) }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(
        text.uppercase(),
        Modifier.padding(start = 20.dp, top = 10.dp, bottom = 2.dp),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Все действия над выбранными файлами списком с подписями и группами. */
@Composable
private fun SelectionActionsDialog(
    count: Int,
    showCut: Boolean,
    archivesCount: Int,
    canConvert: Boolean,
    canCompareFiles: Boolean,
    onCompareFiles: () -> Unit,
    canRomRename: Boolean,
    onRomRename: () -> Unit,
    onDismiss: () -> Unit,
    onSelectAll: () -> Unit,
    onInvert: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onRename: () -> Unit,
    onExtract: () -> Unit,
    onArchive: () -> Unit,
    onConvert: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    GlassDialog(onDismiss) {
        Column(Modifier.heightIn(max = 600.dp).verticalScroll(rememberScrollState()).padding(vertical = 12.dp)) {
            Text(
                stringResource(R.string.selected_count, count),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            SectionHeader(stringResource(R.string.sel_group_select))
            OptionRow(Icons.TwoTone.SelectAll, stringResource(R.string.action_select_all), onSelectAll)
            OptionRow(Icons.TwoTone.SwapHoriz, stringResource(R.string.action_invert), onInvert)
            SectionHeader(stringResource(R.string.sel_group_files))
            OptionRow(Icons.TwoTone.ContentCopy, stringResource(R.string.action_copy), onCopy)
            if (showCut) OptionRow(Icons.TwoTone.ContentCut, stringResource(R.string.action_cut), onCut)
            OptionRow(Icons.TwoTone.DriveFileRenameOutline, stringResource(R.string.action_rename), onRename)
            if (canRomRename) OptionRow(Icons.TwoTone.VideogameAsset, stringResource(R.string.action_rom_rename), onRomRename)
            if (canCompareFiles) OptionRow(Icons.TwoTone.CompareArrows, stringResource(R.string.action_compare_files), onCompareFiles)
            SectionHeader(stringResource(R.string.sel_group_archives))
            if (archivesCount > 0) OptionRow(Icons.TwoTone.Unarchive, stringResource(R.string.extract_action_count, archivesCount), onExtract)
            OptionRow(Icons.TwoTone.FolderZip, stringResource(R.string.action_archive), onArchive)
            if (canConvert) OptionRow(Icons.TwoTone.Transform, stringResource(R.string.action_convert), onConvert)
            SectionHeader(stringResource(R.string.sel_group_other))
            OptionRow(Icons.TwoTone.Share, stringResource(R.string.action_share), onShare)
            OptionRow(Icons.TwoTone.Delete, stringResource(R.string.action_delete), onDelete, danger = true)
        }
    }
}

@Composable
private fun FileOptionsDialog(
    file: VFile,
    onDismiss: () -> Unit,
    canModify: Boolean,
    canOpen: Boolean,
    canOpenWith: Boolean,
    canExtract: Boolean,
    canConvert: Boolean,
    canArchive: Boolean,
    tag: Int?,
    onTag: (Int?) -> Unit,
    canTag: Boolean,
    onProps: () -> Unit,
    canShare: Boolean,
    onShare: () -> Unit,
    canProtect: Boolean,
    protectedNow: Boolean,
    onProtect: () -> Unit,
    canPin: Boolean,
    pinned: Boolean,
    onPin: () -> Unit,
    canBrowse: Boolean,
    onBrowse: () -> Unit,
    canPatch: Boolean,
    onPatch: () -> Unit,
    canEmulate: Boolean,
    onEmulate: () -> Unit,
    onPickEmulator: () -> Unit,
    onOpen: () -> Unit,
    onOpenWith: () -> Unit,
    onExtract: () -> Unit,
    onConvert: () -> Unit,
    onArchive: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    GlassDialog(onDismiss) {
        Column(Modifier.padding(vertical = 12.dp)) {
            Text(
                file.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
            if (canOpen) OptionRow(Icons.AutoMirrored.TwoTone.OpenInNew, stringResource(R.string.action_open), onOpen)
            if (canOpenWith) OptionRow(Icons.AutoMirrored.TwoTone.OpenInNew, stringResource(R.string.action_open_with), onOpenWith)
            OptionRow(Icons.TwoTone.Info, stringResource(R.string.action_properties), onProps)
            if (canShare) OptionRow(Icons.TwoTone.Share, stringResource(R.string.action_share), onShare)
            if (canExtract) OptionRow(Icons.TwoTone.Unarchive, stringResource(R.string.action_extract), onExtract)
            if (canConvert) OptionRow(Icons.TwoTone.Autorenew, stringResource(R.string.action_convert), onConvert)
            if (canArchive) OptionRow(Icons.TwoTone.FolderZip, stringResource(R.string.action_archive), onArchive)
            if (canBrowse) OptionRow(Icons.TwoTone.FolderOpen, stringResource(R.string.action_browse_iso), onBrowse)
            if (canEmulate) {
                OptionRow(Icons.TwoTone.PlayArrow, stringResource(R.string.action_emulate), onEmulate)
                OptionRow(Icons.TwoTone.SportsEsports, stringResource(R.string.action_pick_emulator), onPickEmulator)
            }
            if (canPatch) OptionRow(Icons.TwoTone.Build, stringResource(R.string.action_patch), onPatch)
            if (canTag) {
                Text(stringResource(R.string.tag_title), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 20.dp, top = 8.dp))
                TagPicker(tag, onTag)
            }
            if (canProtect) OptionRow(Icons.TwoTone.Lock, stringResource(if (protectedNow) R.string.protect_off else R.string.protect_on), onProtect)
            if (canPin) OptionRow(Icons.TwoTone.PushPin, stringResource(if (pinned) R.string.action_unpin else R.string.action_pin), onPin)
            if (canModify) {
                OptionRow(Icons.TwoTone.DriveFileRenameOutline, stringResource(R.string.action_rename), onRename)
                OptionRow(Icons.TwoTone.Delete, stringResource(R.string.action_delete), onDelete, danger = true)
            }
        }
    }
}

@Composable
private fun OptionRow(icon: ImageVector, label: String, onClick: () -> Unit, danger: Boolean = false) {
    val color = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlassIconTile(icon, if (danger) color else MaterialTheme.colorScheme.primary, size = 38.dp)
        Spacer(Modifier.size(14.dp))
        Text(label, color = color)
    }
}

@Composable
private fun PermissionCard(modifier: Modifier = Modifier, onGrant: () -> Unit) {
    GlassCard(modifier.fillMaxWidth()) {
        Text(stringResource(R.string.perm_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.size(6.dp))
        Text(stringResource(R.string.perm_body), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.size(12.dp))
        GlassButton(onGrant) { Text(stringResource(R.string.perm_button)) }
    }
}

@Composable
fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    GlassAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { GlassTextField(text, { text = it }, Modifier.fillMaxWidth()) },
        confirmButton = {
            GlassButton({ if (text.isNotBlank()) onConfirm(text.trim()) }) { Text(stringResource(R.string.action_ok)) }
        },
        dismissButton = { GlassTextButton(onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

private fun tabTitle(tab: TabInfo, local: String): String {
    val atRoot = tab.path.trimEnd('/') == tab.root.trimEnd('/')
    return when {
        atRoot -> tab.label ?: local
        else -> tab.path.trimEnd('/').substringAfterLast('/').ifEmpty { tab.label ?: local }
    }
}

/** Вкладки папок: у каждой своя папка и подключение. */
@Composable
private fun TabStrip(
    tabs: List<TabInfo>,
    onSelect: (Long) -> Unit,
    onClose: (Long) -> Unit,
    onNew: () -> Unit,
) {
    val local = stringResource(R.string.files_local)
    val closeText = stringResource(R.string.tab_close)
    val relief = com.ai7en.filenger.ui.components.isRelief()
    Row(
        (if (relief) Modifier.reliefBleed(16.dp, 16.dp) else Modifier)
            .fillMaxWidth().horizontalScroll(rememberScrollState())
            .then(if (relief) Modifier.padding(horizontal = 16.dp, vertical = 16.dp) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        tabs.forEach { tab ->
            GlassCard(
                shape = CircleShape,
                strong = tab.active,
                onClick = { onSelect(tab.id) },
                contentPadding = 0.dp,
            ) {
                Row(
                    Modifier.padding(start = 16.dp, end = if (tabs.size > 1) 4.dp else 16.dp).height(40.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        tabTitle(tab, local),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 140.dp),
                    )
                    if (tabs.size > 1) {
                        IconButton({ onClose(tab.id) }, Modifier.size(48.dp)) {
                            Icon(Icons.TwoTone.Close, closeText, Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
        GlassCard(shape = CircleShape, onClick = onNew, contentPadding = 0.dp) {
            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                Icon(Icons.TwoTone.Add, stringResource(R.string.tab_new), Modifier.size(22.dp))
            }
        }
    }
}

/** Свободное место во внутренней памяти: подпись и тонкая полоска занятого. */
@Composable
private fun StorageInfo(refreshKey: String) {
    val info = remember(refreshKey) {
        runCatching {
            val st = android.os.StatFs(Environment.getExternalStorageDirectory().path)
            st.blockSizeLong.let { it * st.availableBlocksLong to it * st.blockCountLong }
        }.getOrNull()
    } ?: return
    val (free, total) = info
    if (total <= 0) return
    Spacer(Modifier.size(4.dp))
    Text(
        stringResource(R.string.storage_free, formatSize(free), formatSize(total)),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
    )
    Spacer(Modifier.size(3.dp))
    LinearProgressIndicator(
        progress = { (1f - free.toFloat() / total).coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
        strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
        gapSize = 0.dp,
        drawStopIndicator = {},
    )
}
