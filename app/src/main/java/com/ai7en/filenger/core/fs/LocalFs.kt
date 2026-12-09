package com.ai7en.filenger.core.fs

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

class LocalFs : VFileSystem {
    override val isLocal = true

    override suspend fun list(path: String): List<VFile> = withContext(Dispatchers.IO) {
        val children = File(path).listFiles() ?: throw IOException("Cannot read $path")
        children.map {
            VFile(it.absolutePath, it.name, it.isDirectory, if (it.isDirectory) 0 else it.length(), it.lastModified())
        }
    }

    override suspend fun open(path: String): InputStream = withContext(Dispatchers.IO) { File(path).inputStream() }

    override suspend fun create(path: String): OutputStream = withContext(Dispatchers.IO) { File(path).outputStream() }

    override suspend fun mkdir(path: String) = withContext(Dispatchers.IO) {
        if (!File(path).mkdirs()) throw IOException("Cannot create $path")
    }

    override suspend fun delete(file: VFile) = withContext(Dispatchers.IO) {
        val f = File(file.path)
        val ok = if (f.isDirectory) f.deleteRecursively() else f.delete()
        if (!ok) throw IOException("Cannot delete ${file.name}")
    }

    override suspend fun rename(file: VFile, newPath: String) = withContext(Dispatchers.IO) {
        if (!File(file.path).renameTo(File(newPath))) throw IOException("Cannot rename ${file.name}")
    }

    override fun close() = Unit
}
