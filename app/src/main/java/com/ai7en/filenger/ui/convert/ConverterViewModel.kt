package com.ai7en.filenger.ui.convert

import android.content.Context
import androidx.lifecycle.ViewModel
import com.ai7en.filenger.R
import com.ai7en.filenger.core.convert.Converter
import com.ai7en.filenger.core.convert.ConverterRegistry
import com.ai7en.filenger.data.TaskManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import javax.inject.Inject

data class ConverterState(
    val input: File? = null,
    val options: List<Converter> = emptyList(),
)

@HiltViewModel
class ConverterViewModel @Inject constructor(
    private val registry: ConverterRegistry,
    private val tasks: TaskManager,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    private val _state = MutableStateFlow(ConverterState())
    val state: StateFlow<ConverterState> = _state.asStateFlow()

    fun setInput(path: String?) {
        if (path == null || path == _state.value.input?.absolutePath) return
        val file = File(path)
        _state.value = ConverterState(input = file, options = registry.forExtension(file.extension))
    }

    /** Конвертация идёт в фоне: диалог можно закрыть, прогресс виден в уведомлении и на панели задач. */
    fun run(converter: Converter) {
        val input = _state.value.input ?: return
        if (!converter.available) return
        val output = uniqueOutput(input, converter.outputExtension)
        tasks.submit(context.getString(R.string.task_convert, input.name)) {
            detail(output.name)
            try {
                converter.convert(input, output) { progress(it) }
            } catch (e: Throwable) {
                output.delete()
                throw e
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
