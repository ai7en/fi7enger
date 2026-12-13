package com.ai7en.filenger.ui.editor

import android.os.SystemClock
import androidx.annotation.StringRes
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ai7en.filenger.R
import com.ai7en.filenger.data.FsSession
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class EditorState(
    val value: TextFieldValue = TextFieldValue(""),
    val loaded: Boolean = false,
    val dirty: Boolean = false,
    val busy: Boolean = false,
    val error: String? = null,
    @StringRes val info: Int? = null,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
)

@HiltViewModel
class EditorViewModel @Inject constructor(
    private val session: FsSession,
) : ViewModel() {

    private val _state = MutableStateFlow(EditorState())
    val state: StateFlow<EditorState> = _state.asStateFlow()

    private var loadedPath: String? = null
    private val undoStack = ArrayDeque<TextFieldValue>()
    private val redoStack = ArrayDeque<TextFieldValue>()
    private var lastPush = 0L

    fun load(path: String) {
        if (loadedPath == path) return
        loadedPath = path
        undoStack.clear(); redoStack.clear()
        viewModelScope.launch {
            _state.value = EditorState(busy = true)
            runCatching {
                withContext(Dispatchers.IO) {
                    session.current.value.fs.open(path).use { input ->
                        val buffer = java.io.ByteArrayOutputStream()
                        val chunk = ByteArray(8192)
                        var total = 0
                        while (true) {
                            val n = input.read(chunk)
                            if (n < 0) break
                            total += n
                            if (total > MAX_BYTES) throw TooBig()
                            buffer.write(chunk, 0, n)
                        }
                        buffer.toString(Charsets.UTF_8.name())
                    }
                }
            }.onSuccess { _state.value = EditorState(value = TextFieldValue(it), loaded = true) }
                .onFailure {
                    _state.value =
                        if (it is TooBig) EditorState(info = R.string.editor_too_big)
                        else EditorState(error = it.message ?: it.toString())
                }
        }
    }

    /** Ввод с клавиатуры: подряд идущие правки в пределах ~0,8 с попадают в один шаг отмены. */
    fun onValueChange(v: TextFieldValue) {
        val cur = _state.value.value
        if (v.text == cur.text) {
            _state.update { it.copy(value = v) }
            return
        }
        val now = SystemClock.uptimeMillis()
        if (undoStack.isEmpty() || now - lastPush > 800) pushUndo(cur)
        lastPush = now
        redoStack.clear()
        _state.update { it.copy(value = v, dirty = true, info = null, canUndo = true, canRedo = false) }
    }

    private fun pushUndo(v: TextFieldValue) {
        undoStack.addLast(v)
        if (undoStack.size > 200) undoStack.removeFirst()
    }

    /** Правка из кода (замена): всегда отдельный шаг отмены. */
    private fun replaceWith(v: TextFieldValue) {
        pushUndo(_state.value.value)
        lastPush = 0L
        redoStack.clear()
        _state.update { it.copy(value = v, dirty = true, info = null, canUndo = true, canRedo = false) }
    }

    fun undo() {
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(_state.value.value)
        lastPush = 0L
        _state.update { it.copy(value = prev, dirty = true, canUndo = undoStack.isNotEmpty(), canRedo = true) }
    }

    fun redo() {
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(_state.value.value)
        lastPush = 0L
        _state.update { it.copy(value = next, dirty = true, canUndo = true, canRedo = redoStack.isNotEmpty()) }
    }

    fun select(start: Int, end: Int) {
        _state.update { it.copy(value = it.value.copy(selection = TextRange(start, end))) }
    }

    /** Заменить выделенное совпадение. Возвращает true, если выделение действительно было совпадением. */
    fun replaceSelection(query: String, replacement: String): Boolean {
        val v = _state.value.value
        val sel = v.selection
        if (query.isEmpty() || sel.length != query.length) return false
        if (!v.text.regionMatches(sel.min, query, 0, query.length, ignoreCase = true)) return false
        val text = v.text.substring(0, sel.min) + replacement + v.text.substring(sel.max)
        val caret = sel.min + replacement.length
        replaceWith(TextFieldValue(text, TextRange(caret)))
        return true
    }

    fun replaceAll(query: String, replacement: String): Int {
        if (query.isEmpty()) return 0
        val v = _state.value.value
        val re = Regex(Regex.escape(query), RegexOption.IGNORE_CASE)
        val count = re.findAll(v.text).count()
        if (count == 0) return 0
        replaceWith(TextFieldValue(re.replace(v.text, Regex.escapeReplacement(replacement)), TextRange(0)))
        return count
    }

    fun save(path: String) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            runCatching {
                withContext(Dispatchers.IO) {
                    session.current.value.fs.create(path).use { it.write(_state.value.value.text.toByteArray(Charsets.UTF_8)) }
                }
            }.onSuccess { _state.update { it.copy(busy = false, dirty = false, info = R.string.editor_saved) } }
                .onFailure { e -> _state.update { it.copy(busy = false, error = e.message ?: e.toString()) } }
        }
    }

    private class TooBig : Exception()

    private companion object {
        const val MAX_BYTES = 5 * 1024 * 1024
    }
}
