package com.ai7en.filenger.ui.browser

import android.content.Context
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ai7en.filenger.R
import com.ai7en.filenger.core.archive.ArchiveManager
import com.ai7en.filenger.core.fs.ArchiveFs
import com.ai7en.filenger.core.fs.VFile
import com.ai7en.filenger.core.fs.kind
import com.ai7en.filenger.core.fs.FileKind
import com.ai7en.filenger.core.fs.extension
import com.ai7en.filenger.core.fs.joinPath
import com.ai7en.filenger.core.fs.parentOf
import com.ai7en.filenger.data.ActiveFs
import com.ai7en.filenger.data.AppSettings
import com.ai7en.filenger.data.FileResolver
import com.ai7en.filenger.data.FileTransfers
import com.ai7en.filenger.data.TaskManager
import com.ai7en.filenger.data.TrashManager
import com.ai7en.filenger.data.FsSession
import com.ai7en.filenger.data.SettingsRepository
import com.ai7en.filenger.data.SortField
import com.ai7en.filenger.data.TabInfo
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import com.ai7en.filenger.core.fs.IsoFs
import com.ai7en.filenger.core.fs.CsoImage
import com.ai7en.filenger.core.fs.PlainDisc
import com.ai7en.filenger.core.fs.RawDisc
import com.ai7en.filenger.core.convert.ChdToImageConverter
import com.ai7en.filenger.data.DiffEntry
import com.ai7en.filenger.data.DiffKind
import com.ai7en.filenger.data.FolderCompare
import com.ai7en.filenger.data.OperationJournal
import com.ai7en.filenger.data.TabView
import com.ai7en.filenger.core.fs.VFileSystem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class BrowserState(
    val path: String = "",
    val items: List<VFile> = emptyList(),
    val loading: Boolean = false,
    /** Ошибка чтения папки — показывается вместо списка. */
    val error: String? = null,
    /** Ошибка операции — показывается диалогом поверх списка. */
    val dialogError: String? = null,
    val selected: Set<String> = emptySet(),
    val label: String? = null,
    val isLocal: Boolean = true,
    val readOnly: Boolean = false,
    val atRoot: Boolean = true,
    val nested: Boolean = false,
    val sortField: SortField = SortField.Name,
    val sortAscending: Boolean = true,
    val foldersFirst: Boolean = true,
    val clipCount: Int = 0,
    val clipMove: Boolean = false,
    val pinned: List<String> = emptyList(),
    val tags: Map<String, Int> = emptyMap(),
    val tagFilter: Int? = null,
    val gridView: Boolean = false,
    val recent: List<String> = emptyList(),
    val protectedDirs: Set<String> = emptySet(),
    val restoreIndex: Int = 0,
    val restoreOffset: Int = 0,
    val restoreSeq: Int = 0,
    @StringRes val message: Int? = null,
)

enum class SearchFilter { All, Images, Video, Audio, Documents, Archives, Discs }

data class SearchState(val running: Boolean = false, val results: List<VFile> = emptyList(), val truncated: Boolean = false)

data class SizeEntry(val file: VFile, val size: Long)

data class AnalyzeState(val running: Boolean = false, val entries: List<SizeEntry> = emptyList(), val total: Long = 0)

data class CompareState(
    val running: Boolean = false,
    val entries: List<DiffEntry> = emptyList(),
    val same: Int = 0,
    val truncated: Boolean = false,
    val leftLabel: String = "",
    val rightLabel: String = "",
    val canSync: Boolean = false,
    val error: String? = null,
)

data class DupState(val running: Boolean = false, val groups: List<List<VFile>> = emptyList(), val wasted: Long = 0)

private const val SEARCH_LIMIT = 300
private const val DUP_LIMIT = 50_000

@HiltViewModel
class BrowserViewModel @Inject constructor(
    private val session: FsSession,
    private val settingsRepo: SettingsRepository,
    private val resolver: FileResolver,
    private val transfers: FileTransfers,
    private val conflicts: com.ai7en.filenger.data.ConflictCoordinator,
    private val trash: TrashManager,
    private val folderCompare: FolderCompare,
    private val journal: OperationJournal,
    private val converterRegistry: com.ai7en.filenger.core.convert.ConverterRegistry,
    private val chdConverter: ChdToImageConverter,
    private val tasks: TaskManager,
    private val openRequests: com.ai7en.filenger.data.OpenRequests,
    @ApplicationContext private val context: Context,
) : ViewModel() {
    val openRequest = openRequests.request
    fun consumeOpenRequest() = openRequests.consume()

    private val _state = MutableStateFlow(BrowserState())
    val state: StateFlow<BrowserState> = _state.asStateFlow()

    val tabs: StateFlow<List<TabInfo>> = session.tabList

    private var active: ActiveFs = session.current.value
    private var loadSeq = 0
    private var raw: List<VFile> = emptyList()
    private var settings = AppSettings()
    private var tagFilter: Int? = null
    // Позиция прокрутки по папкам: ключ «вкладка:путь». Нужна, чтобы после выхода из папки список встал на прежнее место.
    private val scrollMemory = HashMap<String, Pair<Int, Int>>()
    private var scrollKey = ""

    fun noteScroll(index: Int, offset: Int) {
        if (scrollKey.isNotEmpty()) scrollMemory[scrollKey] = index to offset
    }

    init {
        viewModelScope.launch {
            session.current.collect {
                active = it
                raw = emptyList()
                _state.update { s -> s.copy(items = emptyList(), selected = emptySet(), error = null) }
                load(it.startPath ?: it.root)
            }
        }
        viewModelScope.launch {
            transfers.clip.collect { c ->
                _state.update { it.copy(clipCount = c?.files?.size ?: 0, clipMove = c?.move ?: false) }
            }
        }
        viewModelScope.launch {
            // После завершения фоновой задачи (вставка, конвертация) обновляем папку.
            tasks.state.map { it.finishedSeq }.distinctUntilChanged().drop(1).collect { refresh() }
        }
        viewModelScope.launch {
            settingsRepo.settings.collect { s ->
                settings = s
                _state.update {
                    it.copy(
                        items = sorted(raw),
                        sortField = s.sortField,
                        sortAscending = s.sortAscending,
                        foldersFirst = s.foldersFirst,
                        pinned = s.pinned.sorted(),
                        tags = s.tags,
                        gridView = s.gridView,
                        recent = s.recent.filterNot { p -> isProtectedPath(p) },
                        protectedDirs = s.protectedDirs,
                    )
                }
            }
        }
    }

    private fun sorted(list: List<VFile>): List<VFile> {
        val base: Comparator<VFile> = when (settings.sortField) {
            SortField.Name -> compareBy<VFile> { it.name.lowercase() }
            SortField.Size -> compareBy<VFile> { it.size }.thenBy { it.name.lowercase() }
            SortField.Date -> compareBy<VFile> { it.modified }.thenBy { it.name.lowercase() }
            SortField.Type -> compareBy<VFile> { it.extension() }.thenBy { it.name.lowercase() }
        }
        val ordered = if (settings.sortAscending) base else base.reversed()
        val full = if (settings.foldersFirst) compareByDescending<VFile> { it.isDir }.then(ordered) else ordered
        val filter = tagFilter
        val shown = if (filter == null) list else list.filter { settings.tags[it.path] == filter }
        return shown.sortedWith(full)
    }

    fun setTagFilter(color: Int?) {
        tagFilter = if (tagFilter == color) null else color
        _state.update { it.copy(tagFilter = tagFilter, items = sorted(raw)) }
    }

    fun setTag(path: String, color: Int?) {
        viewModelScope.launch { settingsRepo.setTag(path, color) }
    }

    fun toggleGrid() {
        viewModelScope.launch { settingsRepo.setGridView(!settings.gridView) }
    }

    fun addRecent(path: String) {
        if (isProtectedPath(path)) return
        viewModelScope.launch { settingsRepo.addRecent(path) }
    }

    fun clearRecent() {
        viewModelScope.launch { settingsRepo.clearRecent() }
    }

    fun setSort(field: SortField) {
        viewModelScope.launch {
            if (settings.sortField == field) settingsRepo.setSort(field, !settings.sortAscending)
            else settingsRepo.setSort(field, true)
        }
    }

    fun toggleFoldersFirst() {
        viewModelScope.launch { settingsRepo.setFoldersFirst(!settings.foldersFirst) }
    }

    fun refresh() = load(_state.value.path.ifEmpty { active.root })

    fun selectTab(id: Long) = session.selectTab(id)

    fun newTab() = session.newLocalTab()

    fun closeTab(id: Long) = session.closeTab(id)

    private fun load(path: String) {
        val seq = ++loadSeq
        val target = active
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            runCatching { target.fs.list(path) }
                .onSuccess { list ->
                    if (seq != loadSeq) return@onSuccess
                    raw = list
                    session.setPath(target.tabId, path)
                    scrollKey = "${target.tabId}:$path"
                    val saved = scrollMemory[scrollKey] ?: (0 to 0)
                    _state.update {
                        it.copy(
                            restoreIndex = saved.first,
                            restoreOffset = saved.second,
                            restoreSeq = it.restoreSeq + 1,
                            path = path,
                            items = sorted(list),
                            loading = false,
                            selected = emptySet(),
                            label = target.label,
                            isLocal = target.fs.isLocal,
                            readOnly = target.fs.isReadOnly,
                            nested = target.nested,
                            atRoot = path.trimEnd('/') == target.root.trimEnd('/'),
                        )
                    }
                }
                .onFailure { e ->
                    if (seq != loadSeq) return@onFailure
                    _state.update { it.copy(loading = false, error = e.message ?: e.toString()) }
                }
        }
    }

    fun open(file: VFile) {
        if (file.isDir) load(file.path)
    }

    /** Открывает архив как папку (только чтение). */
    fun openArchive(file: VFile) {
        if (ArchiveManager.formatOf(file.name) == null) {
            _state.update { it.copy(dialogError = "Unsupported archive: ${file.name}") }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            runCatching {
                val local = resolver.local(file.path)
                val fs = ArchiveFs(local, File(context.cacheDir, "archive"))
                fs.list("/") // сразу проверяем, что архив читается
                fs
            }.onSuccess { fs ->
                _state.update { it.copy(loading = false) }
                session.push(fs, "/", file.name, returnPath = _state.value.path)
            }.onFailure { e ->
                _state.update { it.copy(loading = false, dialogError = e.message ?: e.toString()) }
            }
        }
    }

    /** Возвращает true, если обработал «назад». */
    fun back(): Boolean {
        val s = _state.value
        return when {
            s.selected.isNotEmpty() -> { _state.update { it.copy(selected = emptySet()) }; true }
            !s.atRoot -> { load(parentOf(s.path)); true }
            s.nested -> session.pop()
            else -> false
        }
    }

    fun up() {
        val s = _state.value
        when {
            !s.atRoot -> load(parentOf(s.path))
            s.nested -> session.pop()
        }
    }

    fun toggleSelect(file: VFile) = _state.update {
        it.copy(selected = if (file.path in it.selected) it.selected - file.path else it.selected + file.path)
    }

    fun selectAll() = _state.update { it.copy(selected = it.items.map { f -> f.path }.toSet()) }

    fun invertSelection() = _state.update { s ->
        val all = s.items.map { it.path }.toSet()
        s.copy(selected = all - s.selected)
    }

    fun togglePin(path: String) {
        viewModelScope.launch { settingsRepo.togglePinned(path) }
    }

    fun copySelected(move: Boolean) {
        val files = selectedFiles()
        if (files.isEmpty()) return
        transfers.set(active.fs, files, move && !active.fs.isReadOnly)
        _state.update { it.copy(selected = emptySet()) }
    }

    fun paste() {
        if (active.fs.isReadOnly) return
        transfers.paste(active.fs, _state.value.path)
    }

    fun clearClip() = transfers.clear()

    fun clearMessage() = _state.update { it.copy(message = null) }

    fun clearDialogError() = _state.update { it.copy(dialogError = null) }

    fun selectedFiles(): List<VFile> = _state.value.let { s -> s.items.filter { it.path in s.selected } }

    suspend fun resolveLocal(file: VFile): File = resolver.local(file.path)

    /** Файл на локальной памяти (без скачивания); для FTP/SMB и архивов — null. */
    fun resolveLocalOrNull(file: VFile): File? = if (active.fs.isLocal) File(file.path).takeIf { it.exists() } else null

    private fun runOp(@StringRes done: Int? = null, block: suspend () -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            runCatching { block() }
                .onSuccess { if (done != null) _state.update { s -> s.copy(message = done) } }
                .onFailure { e -> _state.update { it.copy(dialogError = e.message ?: e.toString()) } }
            load(_state.value.path)
        }
    }

    fun mkdir(name: String) = runOp {
        val path = joinPath(_state.value.path, name)
        active.fs.mkdir(path)
        journal.record(context.getString(R.string.journal_mkdir), listOf(OperationJournal.Step.Mkdir(active.fs, path)))
    }

    fun createFile(name: String) = runOp {
        if (_state.value.items.any { it.name == name }) throw java.io.IOException(context.getString(R.string.file_exists, name))
        active.fs.create(joinPath(_state.value.path, name)).close()
    }

    fun delete(files: List<VFile>) = runOp {
        val toTrash = settings.useTrash && active.fs.isLocal && !active.fs.isReadOnly
        val steps = mutableListOf<OperationJournal.Step>()
        files.forEach {
            if (toTrash && !trash.isInside(it.path)) steps += OperationJournal.Step.Trash(trash.moveToTrash(it.path))
            else active.fs.delete(it)
        }
        if (steps.isNotEmpty()) journal.record(context.getString(R.string.journal_delete, steps.size), steps)
    }

    fun rename(file: VFile, newName: String) = runOp {
        val target = joinPath(parentOf(file.path), newName)
        active.fs.rename(file, target)
        journal.record(context.getString(R.string.journal_rename), listOf(OperationJournal.Step.Rename(active.fs, file.path, target, file.isDir)))
    }

    /** Пакетное переименование: если новое имя совпадает со старым именем другого файла из набора, идём через временные имена. */
    fun renameMany(pairs: List<Pair<VFile, String>>) = runOp {
        val fs = active.fs
        val todo = pairs.filter { it.first.name != it.second }
        val olds = todo.map { it.first.name }.toSet()
        val needTemp = todo.any { it.second in olds }
        val steps = mutableListOf<OperationJournal.Step>()
        if (needTemp) {
            val temps = todo.mapIndexed { i, (f, _) ->
                val tmp = joinPath(parentOf(f.path), ".fl-tmp-$i-${System.nanoTime()}")
                fs.rename(f, tmp)
                tmp
            }
            todo.forEachIndexed { i, (f, name) ->
                val target = joinPath(parentOf(f.path), name)
                fs.rename(f.copy(path = temps[i]), target)
                steps += OperationJournal.Step.Rename(fs, f.path, target, f.isDir)
            }
        } else {
            todo.forEach { (f, name) ->
                val target = joinPath(parentOf(f.path), name)
                fs.rename(f, target)
                steps += OperationJournal.Step.Rename(fs, f.path, target, f.isDir)
            }
        }
        journal.record(context.getString(R.string.journal_rename_many, steps.size), steps)
        _state.update { it.copy(selected = emptySet()) }
    }

    // ---------- журнал операций ----------
    val journalEntries: StateFlow<List<OperationJournal.Entry>> = journal.entries
    val undoBar: StateFlow<OperationJournal.Entry?> = journal.bar

    fun dismissUndoBar(id: Long) = journal.dismissBar(id)

    fun undo(id: Long) {
        viewModelScope.launch {
            runCatching { journal.undo(id) }
                .onFailure { e -> _state.update { it.copy(dialogError = e.message ?: e.toString()) } }
            refresh()
        }
    }

    // ---------- защищённые папки (доступ внутри приложения, без шифрования) ----------
    private val unlocked = mutableSetOf<String>()

    private fun protectedRoot(path: String): String? =
        settings.protectedDirs.firstOrNull { path == it || path.startsWith("$it/") }

    private fun isProtectedPath(path: String) = protectedRoot(path) != null

    /** Нужно ли подтверждение, чтобы войти в папку [path] (только локальная память). */
    fun needsUnlock(path: String): Boolean {
        if (!active.fs.isLocal) return false
        val root = protectedRoot(path) ?: return false
        return root !in unlocked
    }

    fun unlock(path: String) {
        protectedRoot(path)?.let { unlocked += it }
    }

    fun setProtected(path: String, on: Boolean) {
        viewModelScope.launch {
            settingsRepo.setProtected(path, on)
            if (!on) unlocked -= path
        }
    }

    /** Приложение ушло в фон: снова закрываем папки и выводим из защищённой, если находились внутри. */
    fun relock() {
        unlocked.clear()
        val here = _state.value.path
        val root = protectedRoot(here)
        if (root != null && active.fs.isLocal) load(parentOf(root))
    }

    fun extract(file: VFile) {
        if (!active.fs.isLocal) return _state.update { it.copy(message = R.string.files_local_only) }
        val src = File(file.path)
        val target = File(src.parentFile, src.name.substringBefore('.'))
        runOp(R.string.files_extracted) { ArchiveManager.extract(src, target) }
    }

    /** Пакетная распаковка одной фоновой задачей; папки не перезаписываются: при совпадении имени добавляется номер. */
    fun extractMany(files: List<VFile>, mode: ExtractMode, chosen: File?, deleteAfter: Boolean) {
        if (!active.fs.isLocal) return _state.update { it.copy(message = R.string.files_local_only) }
        val archives = files.filter { !it.isDir && ArchiveManager.formatOf(it.name) != null }.map { File(it.path) }
        if (archives.isEmpty()) return
        val useTrash = settings.useTrash
        tasks.submit(context.getString(R.string.task_extract_batch, archives.size)) {
            fun uniqueDir(base: File): File {
                var d = base
                var n = 1
                while (d.exists()) d = File(base.parentFile, "${base.name} (${n++})")
                return d
            }
            val common = when (mode) {
                ExtractMode.Common -> uniqueDir(File(archives[0].parentFile, context.getString(R.string.extract_common_name)))
                ExtractMode.Chosen -> chosen
                ExtractMode.Separate -> null
            }
            val session = com.ai7en.filenger.data.ConflictSession(conflicts) { name -> detail(context.getString(R.string.conflict_waiting, name)) }
            val job = kotlin.coroutines.coroutineContext[kotlinx.coroutines.Job]
            // Распаковка идёт в блокирующем коде, поэтому вопрос задаём через runBlocking, привязанный к задаче: «Отмена» его прерывает.
            val handler = ArchiveManager.ConflictHandler { target, size, modified ->
                kotlinx.coroutines.runBlocking(job ?: kotlin.coroutines.EmptyCoroutineContext) {
                    val choice = session.decide(
                        com.ai7en.filenger.data.ConflictInfo(target.name, false, target.length(), target.lastModified(), size, modified),
                    )
                    when (choice) {
                        com.ai7en.filenger.data.ConflictChoice.Replace -> target
                        com.ai7en.filenger.data.ConflictChoice.KeepBoth -> {
                            val dot = target.name.lastIndexOf('.').takeIf { it > 0 }
                            val stem = dot?.let { target.name.substring(0, it) } ?: target.name
                            val ext = dot?.let { target.name.substring(it) } ?: ""
                            var n = 1
                            var f = File(target.parentFile, "$stem ($n)$ext")
                            while (f.exists()) f = File(target.parentFile, "$stem (${++n})$ext")
                            f
                        }
                        com.ai7en.filenger.data.ConflictChoice.IfNewer -> if (modified <= 0 || modified > target.lastModified()) target else null
                        else -> null
                    }
                }
            }
            var ok = 0
            var failed = 0
            val steps = mutableListOf<OperationJournal.Step>()
            archives.forEachIndexed { i, src ->
                detail("${i + 1}/${archives.size}: ${src.name}")
                progress(i.toFloat() / archives.size)
                val target = common ?: uniqueDir(File(src.parentFile, src.name.substringBefore('.')))
                try {
                    ArchiveManager.extract(src, target, handler)
                    ok++
                    if (deleteAfter) {
                        if (useTrash && !trash.isInside(src.path)) steps += OperationJournal.Step.Trash(trash.moveToTrash(src.path))
                        else src.delete()
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Throwable) {
                    failed++
                    if (common == null) target.deleteRecursively()
                }
            }
            if (steps.isNotEmpty()) journal.record(context.getString(R.string.journal_delete, steps.size), steps)
            if (ok == 0) throw java.io.IOException(context.getString(R.string.extract_all_failed))
            detail(context.getString(R.string.extract_summary, ok, failed))
        }
        _state.update { it.copy(selected = emptySet()) }
    }

    fun archive(files: List<VFile>) {
        if (!active.fs.isLocal) return _state.update { it.copy(message = R.string.files_local_only) }
        val src = files.map { File(it.path) }
        if (src.isEmpty()) return
        val base = if (src.size == 1) src[0].nameWithoutExtension else "archive"
        val dest = File(src[0].parentFile, "$base.zip")
        runOp(R.string.files_archived) { ArchiveManager.createZip(src, dest) }
    }

    // ---------- поиск и анализ места: идут по текущей файловой системе, начиная с открытой папки ----------

    private val _search = MutableStateFlow(SearchState())
    val searchState: StateFlow<SearchState> = _search.asStateFlow()
    private var searchJob: Job? = null

    private val _analyze = MutableStateFlow(AnalyzeState())
    val analyzeState: StateFlow<AnalyzeState> = _analyze.asStateFlow()
    private var analyzeJob: Job? = null

    fun goTo(path: String) = load(path)

    /** Конвертеры, подходящие сразу для всех выбранных файлов (одинаковое расширение, локальная память). */
    fun batchConverters(): List<com.ai7en.filenger.core.convert.Converter> {
        val files = selectedFiles()
        if (files.size < 2 || !active.fs.isLocal || files.any { it.isDir }) return emptyList()
        val ext = files.map { it.extension() }.distinct().singleOrNull() ?: return emptyList()
        return converterRegistry.forExtension(ext)
    }

    /** Пакетная конвертация одной фоновой задачей: файлы по очереди, в конце — сводка экономии места. */
    fun convertBatch(files: List<VFile>, converter: com.ai7en.filenger.core.convert.Converter) {
        if (!converter.available) return
        tasks.submit(context.getString(R.string.task_convert_batch, files.size)) {
            var before = 0L
            var after = 0L
            var failed = 0
            files.forEachIndexed { i, f ->
                val input = File(f.path)
                var out = File(input.parentFile, input.nameWithoutExtension + "." + converter.outputExtension)
                var n = 1
                while (out.exists()) out = File(input.parentFile, input.nameWithoutExtension + " ($n)." + converter.outputExtension).also { n++ }
                detail("${i + 1}/${files.size}: ${input.name}")
                try {
                    converter.convert(input, out) { p -> progress((i + p) / files.size) }
                    before += input.length()
                    after += out.length()
                } catch (e: kotlinx.coroutines.CancellationException) {
                    out.delete()
                    throw e
                } catch (e: Throwable) {
                    out.delete()
                    failed++
                }
            }
            if (failed == files.size) throw java.io.IOException(context.getString(R.string.batch_conv_all_failed))
            val saved = before - after
            detail(context.getString(R.string.batch_conv_summary, files.size - failed, failed, if (saved >= 0) formatBytesShort(saved) else "-" + formatBytesShort(-saved)))
        }
        _state.update { it.copy(selected = emptySet()) }
    }

    /** Патч образа игры: результат пишется рядом с оригиналом под новым именем, оригинал не меняется. */
    fun applyPatch(patch: File, rom: File, outName: String) {
        val out = File(rom.parentFile, outName)
        tasks.submit(context.getString(R.string.task_patch, rom.name)) {
            detail(patch.name)
            if (out.exists()) throw java.io.IOException(context.getString(R.string.patch_exists))
            try {
                com.ai7en.filenger.core.patch.RomPatcher.apply(patch, rom, out) { progress(it) }
                detail(context.getString(R.string.patch_done, out.name))
            } catch (e: com.ai7en.filenger.core.patch.PatchException) {
                out.delete()
                val res = when (e.error) {
                    com.ai7en.filenger.core.patch.PatchError.Unsupported -> R.string.patch_err_unsupported
                    com.ai7en.filenger.core.patch.PatchError.Corrupt -> R.string.patch_err_corrupt
                    com.ai7en.filenger.core.patch.PatchError.WrongRom -> R.string.patch_err_wrong
                    com.ai7en.filenger.core.patch.PatchError.BadResult -> R.string.patch_err_result
                }
                throw java.io.IOException(context.getString(res))
            } catch (e: Throwable) {
                out.delete()
                throw e
            }
        }
    }

    private fun formatBytesShort(b: Long): String = when {
        b >= 1L shl 30 -> "%.2f GB".format(b / (1L shl 30).toDouble())
        b >= 1L shl 20 -> "%.1f MB".format(b / (1L shl 20).toDouble())
        else -> "%d KB".format(b / 1024)
    }

    // ---------- коллекция ROM ----------

    private val romLibrary = com.ai7en.filenger.data.RomLibrary(File(context.filesDir, "rom_library.tsv"))
    private val _roms = MutableStateFlow(com.ai7en.filenger.data.RomLibState())
    val romState: StateFlow<com.ai7en.filenger.data.RomLibState> = _roms.asStateFlow()
    private var romJob: Job? = null

    /** Показывает сохранённый список сразу, а свежее сканирование идёт в фоне. */
    fun openRomLibrary() {
        if (_roms.value.entries.isEmpty()) {
            viewModelScope.launch {
                val cached = withContext(Dispatchers.IO) { romLibrary.readCache() }
                if (cached != null && _roms.value.entries.isEmpty()) {
                    val alive = withContext(Dispatchers.IO) { cached.second.filter { File(it.path).exists() } }
                    _roms.update { it.copy(entries = alive, scannedAt = cached.first) }
                }
            }
        }
        rescanRoms()
    }

    fun rescanRoms() {
        romJob?.cancel()
        romJob = viewModelScope.launch {
            _roms.update { it.copy(scanning = true, dirs = 0) }
            try {
                val root = android.os.Environment.getExternalStorageDirectory()
                val list = romLibrary.scan(root, File(root, ".Filenger-trash"), { isProtectedPath(it) }) { dirs, found ->
                    // Пока идёт скан, старый список не заменяем частичным: он не должен «худеть» на глазах.
                    _roms.update { if (it.scannedAt == 0L) it.copy(dirs = dirs, entries = found) else it.copy(dirs = dirs) }
                }
                val now = System.currentTimeMillis()
                withContext(Dispatchers.IO) { romLibrary.writeCache(list, now) }
                _roms.value = com.ai7en.filenger.data.RomLibState(list, false, 0, now)
            } finally {
                _roms.update { it.copy(scanning = false) }
            }
        }
    }

    fun emulatorFor(console: com.ai7en.filenger.data.RomConsole): String? = settings.emulators[console.name.lowercase()]

    fun setEmulator(console: com.ai7en.filenger.data.RomConsole, pkg: String?) {
        viewModelScope.launch { settingsRepo.setEmulator(console.name.lowercase(), pkg) }
    }

    fun cancelRomScan() {
        romJob?.cancel()
    }

    // ---------- сравнение двух файлов ----------

    data class FileCompareState(
        val a: VFile,
        val b: VFile,
        val running: Boolean = true,
        val progress: Float = 0f,
        val result: com.ai7en.filenger.data.FileCompareResult? = null,
        val error: String? = null,
    )

    private val _fileCompare = MutableStateFlow<FileCompareState?>(null)
    val fileCompare: StateFlow<FileCompareState?> = _fileCompare.asStateFlow()
    private var compareJob: Job? = null

    fun compareFiles(a: VFile, b: VFile) {
        compareJob?.cancel()
        _fileCompare.value = FileCompareState(a, b)
        compareJob = viewModelScope.launch {
            try {
                val r = com.ai7en.filenger.data.FileComparer.compare(File(a.path), File(b.path)) { p ->
                    _fileCompare.update { it?.copy(progress = p) }
                }
                _fileCompare.update { it?.copy(running = false, progress = 1f, result = r) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _fileCompare.update { it?.copy(running = false, error = e.message ?: e.javaClass.simpleName) }
            }
        }
    }

    fun closeFileCompare() {
        compareJob?.cancel()
        _fileCompare.value = null
    }

    fun cancelSearch() {
        searchJob?.cancel()
        _search.value = SearchState()
    }

    fun search(query: String, filter: SearchFilter, inContent: Boolean = false) {
        searchJob?.cancel()
        val q = query.trim()
        if (q.isEmpty() && filter == SearchFilter.All) {
            _search.value = SearchState()
            return
        }
        val fs = active.fs
        val start = _state.value.path
        searchJob = viewModelScope.launch {
            _search.value = SearchState(running = true)
            val found = mutableListOf<VFile>()
            val queue = ArrayDeque<String>().apply { add(start) }
            var lastPublish = 0L
            try {
                while (queue.isNotEmpty() && found.size < SEARCH_LIMIT) {
                    ensureActive()
                    val dir = queue.removeFirst()
                    val children = runCatching { fs.list(dir) }.getOrDefault(emptyList())
                    for (c in children) {
                        if (c.isDir && !trash.isInside(c.path) && !isProtectedPath(c.path)) queue.add(c.path)
                        if (isProtectedPath(c.path)) continue
                        if (matches(c, q, filter)) found += c
                        else if (inContent && q.isNotEmpty() && !c.isDir && fs.isLocal && filterAllows(c, filter) && contentMatches(c, q)) found += c
                        if (found.size >= SEARCH_LIMIT) break
                    }
                    val now = System.currentTimeMillis()
                    if (now - lastPublish > 300) {
                        lastPublish = now
                        _search.update { it.copy(results = found.toList()) }
                    }
                }
            } finally {
                _search.update { it.copy(running = false, results = found.toList(), truncated = found.size >= SEARCH_LIMIT) }
            }
        }
    }

    private fun filterAllows(f: VFile, filter: SearchFilter) = filter == SearchFilter.All || filter == SearchFilter.Documents

    /** Ищет строку внутри текстового файла (до 2 МБ); двоичные файлы пропускаются. */
    private suspend fun contentMatches(f: VFile, q: String): Boolean = withContext(Dispatchers.IO) {
        if (f.kind() != FileKind.Text || f.size > 2L * 1024 * 1024) return@withContext false
        runCatching {
            File(f.path).bufferedReader().use { r ->
                val head = CharArray(512)
                val n = r.read(head)
                if (n <= 0 || head.take(n).any { it == '\u0000' }) return@use false
                if (String(head, 0, n).contains(q, ignoreCase = true)) return@use true
                r.lineSequence().any { it.contains(q, ignoreCase = true) }
            }
        }.getOrDefault(false)
    }

    private fun matches(f: VFile, q: String, filter: SearchFilter): Boolean {
        if (q.isNotEmpty() && !f.name.contains(q, ignoreCase = true)) return false
        if (filter == SearchFilter.All) return true
        return when (f.kind()) {
            FileKind.Image -> filter == SearchFilter.Images
            FileKind.Video -> filter == SearchFilter.Video
            FileKind.Audio -> filter == SearchFilter.Audio
            FileKind.Text, FileKind.Pdf -> filter == SearchFilter.Documents
            FileKind.Archive -> filter == SearchFilter.Archives
            FileKind.Disc -> filter == SearchFilter.Discs
            else -> false
        }
    }

    fun cancelAnalyze() {
        analyzeJob?.cancel()
        _analyze.value = AnalyzeState()
    }

    fun analyze() {
        analyzeJob?.cancel()
        val fs = active.fs
        val start = _state.value.path
        analyzeJob = viewModelScope.launch {
            _analyze.value = AnalyzeState(running = true)
            val entries = mutableListOf<SizeEntry>()
            try {
                suspend fun sizeOf(f: VFile): Long {
                    ensureActive()
                    if (!f.isDir) return f.size
                    return runCatching { fs.list(f.path) }.getOrDefault(emptyList()).sumOf { sizeOf(it) }
                }
                for (child in fs.list(start)) {
                    entries += SizeEntry(child, sizeOf(child))
                    _analyze.update { AnalyzeState(true, entries.sortedByDescending { it.size }, entries.sumOf { e -> e.size }) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                // Недоступная папка: показываем то, что успели посчитать.
            } finally {
                _analyze.update { it.copy(running = false) }
            }
        }
    }

    // ---------- умная очистка ----------

    data class CleanupState(
        val running: Boolean = false,
        val scanned: Int = 0,
        val groups: Map<com.ai7en.filenger.data.CleanupKind, List<com.ai7en.filenger.data.CleanupItem>> = emptyMap(),
        val selected: Set<String> = emptySet(),
        val finished: Boolean = false,
    ) {
        val selectedItems get() = groups.values.flatten().filter { it.path in selected }
    }

    private val cleanupScanner = com.ai7en.filenger.data.CleanupScanner()
    private val _cleanup = MutableStateFlow(CleanupState())
    val cleanupState: StateFlow<CleanupState> = _cleanup.asStateFlow()
    private var cleanupJob: Job? = null

    fun trashEnabled() = settings.useTrash

    fun scanCleanup() {
        cleanupJob?.cancel()
        cleanupJob = viewModelScope.launch {
            _cleanup.value = CleanupState(running = true)
            val groups = try {
                cleanupScanner.scan(
                    android.os.Environment.getExternalStorageDirectory(),
                    File(android.os.Environment.getExternalStorageDirectory(), ".Filenger-trash"),
                    settings.protectedDirs,
                ) { n -> _cleanup.update { it.copy(scanned = n) } }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                emptyMap()
            }
            // Заранее отмечены только безопасные группы; остальное пользователь выбирает сам.
            val pre = listOf(com.ai7en.filenger.data.CleanupKind.Junk, com.ai7en.filenger.data.CleanupKind.Empty)
                .flatMap { groups[it].orEmpty() }.map { it.path }.toSet()
            _cleanup.value = CleanupState(groups = groups, selected = pre, finished = true)
        }
    }

    fun cancelCleanup() {
        cleanupJob?.cancel()
        _cleanup.value = CleanupState()
    }

    fun toggleCleanup(path: String) = _cleanup.update {
        it.copy(selected = if (path in it.selected) it.selected - path else it.selected + path)
    }

    fun toggleCleanupGroup(kind: com.ai7en.filenger.data.CleanupKind) = _cleanup.update { st ->
        val paths = st.groups[kind].orEmpty().map { it.path }.toSet()
        st.copy(selected = if (st.selected.containsAll(paths)) st.selected - paths else st.selected + paths)
    }

    fun runCleanup() {
        val items = _cleanup.value.selectedItems
        if (items.isEmpty()) return
        val toTrash = settings.useTrash
        tasks.submit(context.getString(R.string.cleanup_task, items.size)) {
            val steps = mutableListOf<OperationJournal.Step>()
            var freed = 0L
            var failed = 0
            items.forEachIndexed { i, item ->
                detail(item.name)
                try {
                    val size = if (item.isDir) 0L else item.size
                    if (toTrash) steps += OperationJournal.Step.Trash(trash.moveToTrash(item.path))
                    else if (!File(item.path).deleteRecursively()) throw java.io.IOException(item.name)
                    freed += size
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (_: Throwable) {
                    failed++
                }
                progress((i + 1f) / items.size)
            }
            if (steps.isNotEmpty()) journal.record(context.getString(R.string.journal_delete, steps.size), steps)
            detail(context.getString(R.string.cleanup_done, items.size - failed, formatBytesShort(freed)))
        }
        // Убираем обработанное из списка, чтобы диалог не показывал уже удалённое.
        val gone = items.map { it.path }.toSet()
        _cleanup.update { st ->
            st.copy(groups = st.groups.mapValues { (_, l) -> l.filter { it.path !in gone } }.filterValues { it.isNotEmpty() }, selected = emptySet())
        }
    }

    private val _dups = MutableStateFlow(DupState())
    val dupState: StateFlow<DupState> = _dups.asStateFlow()
    private var dupJob: Job? = null

    fun cancelDuplicates() {
        dupJob?.cancel()
    }

    /** Ищет одинаковые файлы в текущей папке и глубже: сначала по размеру, затем по SHA-1. */
    fun findDuplicates() {
        dupJob?.cancel()
        val fs = active.fs
        val start = _state.value.path
        dupJob = viewModelScope.launch {
            _dups.value = DupState(running = true)
            try {
                withContext(Dispatchers.IO) {
                    val bySize = HashMap<Long, MutableList<VFile>>()
                    val stack = ArrayDeque<String>().apply { add(start) }
                    var count = 0
                    while (stack.isNotEmpty() && count < DUP_LIMIT) {
                        ensureActive()
                        val dir = stack.removeLast()
                        for (c in runCatching { fs.list(dir) }.getOrDefault(emptyList())) {
                            if (isProtectedPath(c.path)) continue
                            if (c.isDir) stack.add(c.path)
                            else if (c.size > 0) {
                                bySize.getOrPut(c.size) { mutableListOf() } += c
                                count++
                            }
                        }
                    }
                    val groups = mutableListOf<List<VFile>>()
                    for (candidates in bySize.values.filter { it.size > 1 }) {
                        val byHash = HashMap<String, MutableList<VFile>>()
                        for (f in candidates) {
                            ensureActive()
                            val h = runCatching { sha1(fs, f) }.getOrNull() ?: continue
                            byHash.getOrPut(h) { mutableListOf() } += f
                        }
                        for (g in byHash.values.filter { it.size > 1 }) {
                            groups += g
                            _dups.value = DupState(true, groups.sortedByDescending { it[0].size * (it.size - 1) }, groups.sumOf { it[0].size * (it.size - 1) })
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                // Часть папок недоступна: показываем найденное.
            } finally {
                _dups.update { it.copy(running = false) }
            }
        }
    }

    private suspend fun sha1(fs: VFileSystem, f: VFile): String {
        val md = java.security.MessageDigest.getInstance("SHA-1")
        fs.open(f.path).use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /** Удаляет один файл из группы дубликатов и убирает его из результата. */
    fun deleteDuplicate(file: VFile) {
        delete(listOf(file))
        _dups.update { s ->
            val groups = s.groups.map { g -> g.filter { it.path != file.path } }.filter { it.size > 1 }
            DupState(s.running, groups, groups.sumOf { it[0].size * (it.size - 1) })
        }
    }

    /** Открывает образ диска (ISO, CSO, BIN, CHD) как папку только для чтения. */
    fun openIso(file: VFile) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            runCatching {
                withContext(Dispatchers.IO) {
                    val src = resolver.local(file.path)
                    when (file.extension()) {
                        "cso" -> {
                            val img = CsoImage(src)
                            IsoFs({ img.reader() }).also { it.list("/") }
                        }
                        "chd" -> openChd(src)
                        "bin" -> {
                            val off = RawDisc.detect(src)
                            if (off == null) IsoFs(src) else IsoFs({ RawDisc(src, off) })
                        }
                        else -> IsoFs(src)
                    }.also { it.list("/") }
                }
            }.onSuccess { fs ->
                _state.update { it.copy(loading = false) }
                session.push(fs, "/", file.name, returnPath = _state.value.path)
            }.onFailure { e ->
                _state.update { it.copy(loading = false, dialogError = e.message ?: e.toString()) }
            }
        }
    }

    /** У CHD нет произвольного доступа в нашем JNI: распаковываем во временную папку, при закрытии удаляем. */
    private suspend fun openChd(src: File): IsoFs {
        val dir = File(context.cacheDir, "chd-browse")
        dir.deleteRecursively()
        dir.mkdirs()
        chdConverter.convert(src, File(dir, "img.iso")) {}
        val iso = dir.listFiles()?.firstOrNull { it.extension == "iso" }
        val bin = dir.listFiles()?.firstOrNull { it.extension == "bin" }
        val cleanup = { dir.deleteRecursively(); Unit }
        return when {
            iso != null -> IsoFs({ PlainDisc(iso) }, cleanup)
            bin != null -> {
                val off = RawDisc.detect(bin)
                if (off == null) { cleanup(); throw IllegalArgumentException(context.getString(R.string.browse_unsupported)) }
                IsoFs({ RawDisc(bin, off) }, cleanup)
            }
            else -> { cleanup(); throw IllegalArgumentException(context.getString(R.string.browse_unsupported)) }
        }
    }

    // --- Сравнение и синхронизация папок ---
    private val _compare = MutableStateFlow(CompareState())
    val compareState: StateFlow<CompareState> = _compare.asStateFlow()
    private var cmpLeft: TabView? = null
    private var cmpRight: TabView? = null
    private var cmpEntries: List<DiffEntry> = emptyList()

    fun otherTabs(): List<TabView> = session.views().filter { it.id != active.tabId }

    fun runCompare(otherId: Long, reversed: Boolean) {
        val here = session.views().firstOrNull { it.id == active.tabId } ?: return
        val me = here.copy(path = _state.value.path.ifEmpty { here.path })
        val other = session.views().firstOrNull { it.id == otherId } ?: return
        val (l, r) = if (reversed) other to me else me to other
        cmpLeft = l
        cmpRight = r
        viewModelScope.launch {
            _compare.value = CompareState(running = true, leftLabel = l.label ?: "", rightLabel = r.label ?: "")
            runCatching { folderCompare.compare(l.fs, l.path, r.fs, r.path) }
                .onSuccess { res ->
                    cmpEntries = res.entries
                    _compare.value = CompareState(
                        entries = res.entries, same = res.same, truncated = res.truncated,
                        leftLabel = l.label ?: "", rightLabel = r.label ?: "",
                        canSync = !r.fs.isReadOnly && res.entries.any { it.kind != DiffKind.OnlyRight },
                    )
                }
                .onFailure { e -> _compare.value = CompareState(error = e.message ?: e.toString()) }
        }
    }

    fun syncCompared() {
        val l = cmpLeft ?: return
        val r = cmpRight ?: return
        folderCompare.sync(l.fs, r.fs, r.path, cmpEntries)
        _compare.value = CompareState()
    }

    fun clearCompare() {
        _compare.value = CompareState()
    }
}
