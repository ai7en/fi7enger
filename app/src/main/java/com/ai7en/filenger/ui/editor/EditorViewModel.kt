package com.ai7en.filenger.ui.editor

import androidx.annotation.StringRes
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
    val text: String = "",
    val loaded: Boolean = false,
    val dirty: Boolean = false,
    val busy: Boolean = false,
    val error: String? = null,
    @StringRes val info: Int? = null,
)

@HiltViewModel
class EditorViewModel @Inject constructor(
    private val session: FsSession,
) : ViewModel() {

    private val _state = MutableStateFlow(EditorState())
    val state: StateFlow<EditorState> = _state.asStateFlow()

    private var loadedPath: String? = null

    fun load(path: String) {
        if (loadedPath == path) return
        loadedPath = path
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
            }.onSuccess { _state.value = EditorState(text = it, loaded = true) }
                .onFailure {
                    _state.value =
                        if (it is TooBig) EditorState(info = R.string.editor_too_big)
                        else EditorState(error = it.message ?: it.toString())
                }
        }
    }

    fun onTextChange(text: String) = _state.update { it.copy(text = text, dirty = true, info = null) }

    fun save(path: String) {
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            runCatching {
                withContext(Dispatchers.IO) {
                    session.current.value.fs.create(path).use { it.write(_state.value.text.toByteArray(Charsets.UTF_8)) }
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
