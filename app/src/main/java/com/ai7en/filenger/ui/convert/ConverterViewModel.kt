package com.ai7en.filenger.ui.convert

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ai7en.filenger.core.convert.Converter
import com.ai7en.filenger.core.convert.ConverterRegistry
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class ConverterState(
    val input: File? = null,
    val options: List<Converter> = emptyList(),
    val running: Boolean = false,
    val progress: Float = 0f,
    val resultName: String? = null,
    val error: String? = null,
)

@HiltViewModel
class ConverterViewModel @Inject constructor(
    private val registry: ConverterRegistry,
) : ViewModel() {

    private val _state = MutableStateFlow(ConverterState())
    val state: StateFlow<ConverterState> = _state.asStateFlow()

    fun setInput(path: String?) {
        if (path == null || path == _state.value.input?.absolutePath) return
        val file = File(path)
        _state.value = ConverterState(input = file, options = registry.forExtension(file.extension))
    }

    fun run(converter: Converter) {
        val input = _state.value.input ?: return
        if (_state.value.running || !converter.available) return
        val output = uniqueOutput(input, converter.outputExtension)
        viewModelScope.launch {
            _state.update { it.copy(running = true, progress = 0f, resultName = null, error = null) }
            runCatching { converter.convert(input, output) { p -> _state.update { s -> s.copy(progress = p) } } }
                .onSuccess { _state.update { it.copy(running = false, resultName = output.name) } }
                .onFailure { e ->
                    output.delete()
                    _state.update { it.copy(running = false, error = e.message ?: e.toString()) }
                }
        }
    }

    private fun uniqueOutput(input: File, ext: String): File {
        val base = input.nameWithoutExtension
        var out = File(input.parentFile, "$base.$ext")
        var n = 1
        while (out.exists()) out = File(input.parentFile, "$base ($n).$ext").also { n++ }
        return out
    }
}
