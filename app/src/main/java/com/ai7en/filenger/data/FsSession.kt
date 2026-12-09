package com.ai7en.filenger.data

import android.os.Environment
import com.ai7en.filenger.core.fs.LocalFs
import com.ai7en.filenger.core.fs.VFileSystem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class ActiveFs(
    val fs: VFileSystem,
    val root: String,
    /** Имя подключения или архива; null — локальная память. */
    val label: String?,
    /** Путь в родительской файловой системе, куда вернуться (есть только у вложенных, например архивов). */
    val returnPath: String? = null,
    /** Устанавливается при возврате из вложенной системы: открыть этот путь вместо корня. */
    val startPath: String? = null,
) {
    val nested: Boolean get() = returnPath != null
}

/**
 * Текущая «открытая» файловая система, общая для браузера, редактора и плеера.
 * Архивы открываются поверх неё как вложенные: [push] / [pop].
 */
@Singleton
class FsSession @Inject constructor() {
    private val localRoot = Environment.getExternalStorageDirectory().absolutePath
    private val stack = mutableListOf(ActiveFs(LocalFs(), localRoot, null))
    private val _current = MutableStateFlow(stack.last())
    val current: StateFlow<ActiveFs> = _current.asStateFlow()

    @Synchronized
    fun use(fs: VFileSystem, root: String, label: String?) {
        stack.forEach { it.fs.close() }
        stack.clear()
        stack.add(ActiveFs(fs, root, label))
        _current.value = stack.last()
    }

    @Synchronized
    fun useLocal() = use(LocalFs(), localRoot, null)

    @Synchronized
    fun push(fs: VFileSystem, root: String, label: String, returnPath: String) {
        stack.add(ActiveFs(fs, root, label, returnPath))
        _current.value = stack.last()
    }

    /** Закрывает вложенную систему и возвращается к предыдущей. false — выходить некуда. */
    @Synchronized
    fun pop(): Boolean {
        if (stack.size <= 1) return false
        val top = stack.removeAt(stack.lastIndex)
        top.fs.close()
        _current.value = stack.last().copy(startPath = top.returnPath)
        return true
    }
}
