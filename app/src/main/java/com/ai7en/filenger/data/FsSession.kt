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
    /** Имя подключения; null — локальная память. */
    val label: String?,
)

/** Текущая «открытая» файловая система, общая для браузера, редактора и плеера. */
@Singleton
class FsSession @Inject constructor() {
    private val localRoot = Environment.getExternalStorageDirectory().absolutePath
    private val _current = MutableStateFlow(ActiveFs(LocalFs(), localRoot, null))
    val current: StateFlow<ActiveFs> = _current.asStateFlow()

    fun use(fs: VFileSystem, root: String, label: String?) {
        val old = _current.value
        _current.value = ActiveFs(fs, root, label)
        if (!old.fs.isLocal) old.fs.close()
    }

    fun useLocal() = use(LocalFs(), localRoot, null)
}
