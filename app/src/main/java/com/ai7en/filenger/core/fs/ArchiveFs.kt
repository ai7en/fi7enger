package com.ai7en.filenger.core.fs

import com.ai7en.filenger.core.archive.ArchiveManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/** Только для чтения: архив как папка. Файлы извлекаются в кэш по требованию. */
class ArchiveFs(
    private val archive: File,
    private val cacheDir: File,
) : VFileSystem {
    override val isLocal = false
    override val isReadOnly = true

    private class Node(val rawName: String?, val path: String, val isDir: Boolean, val size: Long, val modified: Long)

    private var index: List<Node>? = null

    private suspend fun nodes(): List<Node> {
        index?.let { return it }
        return withContext(Dispatchers.IO) { build().also { index = it } }
    }

    private fun build(): List<Node> {
        val map = LinkedHashMap<String, Node>()
        for (e in ArchiveManager.listEntries(archive)) {
            // Достраиваем родительские папки, которых нет в архиве явной записью.
            var parent = e.path.substringBeforeLast('/', "")
            while (parent.isNotEmpty()) {
                map.putIfAbsent(parent, Node(null, parent, true, 0, 0))
                parent = parent.substringBeforeLast('/', "")
            }
            map[e.path] = Node(e.rawName, e.path, e.isDir, e.size, e.modified)
        }
        return map.values.toList()
    }

    override suspend fun list(path: String): List<VFile> {
        val dir = path.trim('/')
        return nodes()
            .filter { it.path.substringBeforeLast('/', "") == dir }
            .map { VFile("/" + it.path, it.path.substringAfterLast('/'), it.isDir, it.size, it.modified) }
    }

    override suspend fun open(path: String): InputStream {
        val wanted = path.trim('/')
        val node = nodes().firstOrNull { it.path == wanted } ?: throw FileNotFoundException(path)
        val raw = node.rawName ?: throw IOException("Not a file: $path")
        return withContext(Dispatchers.IO) {
            cacheDir.mkdirs()
            val name = node.path.substringAfterLast('/')
            val out = File(cacheDir, "${archive.absolutePath.hashCode().toUInt()}_${node.path.hashCode().toUInt()}_$name")
            ArchiveManager.extractEntry(archive, raw, out)
            out.inputStream()
        }
    }

    private fun readOnly(): Nothing = throw UnsupportedOperationException("Archive is read-only")

    override suspend fun create(path: String): OutputStream = readOnly()
    override suspend fun mkdir(path: String) = readOnly()
    override suspend fun delete(file: VFile) = readOnly()
    override suspend fun rename(file: VFile, newPath: String) = readOnly()
    override fun close() = Unit
}
