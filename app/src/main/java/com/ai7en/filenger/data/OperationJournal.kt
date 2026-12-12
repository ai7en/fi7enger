package com.ai7en.filenger.data

import com.ai7en.filenger.core.fs.VFile
import com.ai7en.filenger.core.fs.VFileSystem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Журнал обратимых операций (переименование, перемещение внутри памяти, создание папки, удаление в корзину).
 * Хранится только пока приложение запущено.
 */
@Singleton
class OperationJournal @Inject constructor(private val trash: TrashManager) {
    sealed interface Step {
        data class Rename(val fs: VFileSystem, val from: String, val to: String, val isDir: Boolean) : Step
        data class Mkdir(val fs: VFileSystem, val path: String) : Step
        data class Trash(val id: String) : Step
    }

    data class Entry(val id: Long, val title: String, val time: Long, val steps: List<Step>, val undone: Boolean = false)

    private var nextId = 1L
    private val _entries = MutableStateFlow<List<Entry>>(emptyList())
    val entries: StateFlow<List<Entry>> = _entries.asStateFlow()

    /** Последняя запись для плашки «Отменить»; null — плашку не показываем. */
    private val _bar = MutableStateFlow<Entry?>(null)
    val bar: StateFlow<Entry?> = _bar.asStateFlow()

    @Synchronized
    fun record(title: String, steps: List<Step>) {
        if (steps.isEmpty()) return
        val e = Entry(nextId++, title, System.currentTimeMillis(), steps)
        _entries.update { (listOf(e) + it).take(MAX) }
        _bar.value = e
    }

    fun dismissBar(id: Long) {
        _bar.update { if (it?.id == id) null else it }
    }

    /** Откатывает запись в обратном порядке шагов. Бросает исключение, если файлы уже изменены. */
    suspend fun undo(id: Long) {
        val e = _entries.value.firstOrNull { it.id == id } ?: return
        if (e.undone) return
        for (step in e.steps.asReversed()) {
            when (step) {
                is Step.Rename -> {
                    val name = step.to.trimEnd('/').substringAfterLast('/')
                    step.fs.rename(VFile(step.to, name, step.isDir, 0, 0), step.from)
                }
                is Step.Mkdir -> {
                    val name = step.path.trimEnd('/').substringAfterLast('/')
                    if (step.fs.list(step.path).isNotEmpty()) throw IllegalStateException("Folder is not empty: $name")
                    step.fs.delete(VFile(step.path, name, true, 0, 0))
                }
                is Step.Trash -> trash.restore(step.id)
            }
        }
        _entries.update { list -> list.map { if (it.id == id) it.copy(undone = true) else it } }
        _bar.update { if (it?.id == id) null else it }
    }

    private companion object {
        const val MAX = 30
    }
}
