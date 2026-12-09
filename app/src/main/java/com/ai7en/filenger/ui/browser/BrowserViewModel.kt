package com.ai7en.filenger.ui.browser

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ai7en.filenger.R
import com.ai7en.filenger.core.archive.ArchiveManager
import com.ai7en.filenger.core.fs.VFile
import com.ai7en.filenger.core.fs.joinPath
import com.ai7en.filenger.core.fs.parentOf
import com.ai7en.filenger.data.ActiveFs
import com.ai7en.filenger.data.FsSession
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class BrowserState(
    val path: String = "",
    val items: List<VFile> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val selected: Set<String> = emptySet(),
    val label: String? = null,
    val isLocal: Boolean = true,
    val atRoot: Boolean = true,
    @StringRes val message: Int? = null,
)

@HiltViewModel
class BrowserViewModel @Inject constructor(
    private val session: FsSession,
) : ViewModel() {

    private val _state = MutableStateFlow(BrowserState())
    val state: StateFlow<BrowserState> = _state.asStateFlow()

    private var active: ActiveFs = session.current.value

    init {
        viewModelScope.launch {
            session.current.collect {
                active = it
                load(it.root)
            }
        }
    }

    fun refresh() = load(_state.value.path.ifEmpty { active.root })

    private fun load(path: String) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            runCatching { active.fs.list(path) }
                .onSuccess { list ->
                    val sorted = list.sortedWith(compareByDescending<VFile> { it.isDir }.thenBy { it.name.lowercase() })
                    _state.update {
                        it.copy(
                            path = path,
                            items = sorted,
                            loading = false,
                            selected = emptySet(),
                            label = active.label,
                            isLocal = active.fs.isLocal,
                            atRoot = path.trimEnd('/') == active.root.trimEnd('/'),
                        )
                    }
                }
                .onFailure { e ->
                    _state.update { it.copy(loading = false, error = e.message ?: e.toString()) }
                }
        }
    }

    fun open(file: VFile) {
        if (file.isDir) load(file.path)
    }

    /** Возвращает true, если обработал «назад». */
    fun back(): Boolean {
        val s = _state.value
        return when {
            s.selected.isNotEmpty() -> { _state.update { it.copy(selected = emptySet()) }; true }
            !s.atRoot -> { load(parentOf(s.path)); true }
            else -> false
        }
    }

    fun up() {
        val s = _state.value
        if (!s.atRoot) load(parentOf(s.path))
    }

    fun toggleSelect(file: VFile) = _state.update {
        it.copy(selected = if (file.path in it.selected) it.selected - file.path else it.selected + file.path)
    }

    fun clearMessage() = _state.update { it.copy(message = null) }

    private fun selectedFiles(): List<VFile> = _state.value.let { s -> s.items.filter { it.path in s.selected } }

    fun singleSelected(): VFile? = selectedFiles().singleOrNull()

    private fun runOp(@StringRes done: Int? = null, block: suspend () -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            runCatching { block() }
                .onSuccess { if (done != null) _state.update { s -> s.copy(message = done) } }
                .onFailure { e -> _state.update { it.copy(error = e.message ?: e.toString()) } }
            load(_state.value.path)
        }
    }

    fun mkdir(name: String) = runOp { active.fs.mkdir(joinPath(_state.value.path, name)) }

    fun deleteSelected() {
        val files = selectedFiles()
        runOp { files.forEach { active.fs.delete(it) } }
    }

    fun rename(file: VFile, newName: String) =
        runOp { active.fs.rename(file, joinPath(parentOf(file.path), newName)) }

    fun extract(file: VFile) {
        if (!active.fs.isLocal) return _state.update { it.copy(message = R.string.files_local_only) }
        val src = File(file.path)
        val target = File(src.parentFile, src.name.substringBefore('.'))
        runOp(R.string.files_extracted) { ArchiveManager.extract(src, target) }
    }

    fun archiveSelected() {
        if (!active.fs.isLocal) return _state.update { it.copy(message = R.string.files_local_only) }
        val files = selectedFiles().map { File(it.path) }
        if (files.isEmpty()) return
        val base = if (files.size == 1) files[0].nameWithoutExtension else "archive"
        val dest = File(files[0].parentFile, "$base.zip")
        runOp(R.string.files_archived) { ArchiveManager.createZip(files, dest) }
    }
}
