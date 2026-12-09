package com.ai7en.filenger.data

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Превращает путь в текущей файловой системе (FTP, SMB, архив) в локальный файл — для просмотра и «Открыть с помощью». */
@Singleton
class FileResolver @Inject constructor(
    private val session: FsSession,
    @ApplicationContext private val context: Context,
) {
    suspend fun local(path: String): File = withContext(Dispatchers.IO) {
        val active = session.current.value
        if (active.fs.isLocal) return@withContext File(path)
        val dir = File(context.cacheDir, "open").apply { mkdirs() }
        val target = File(dir, "${path.hashCode().toUInt()}_${path.substringAfterLast('/')}")
        active.fs.open(path).use { input -> target.outputStream().use { input.copyTo(it) } }
        target
    }
}
