package com.ai7en.filenger.data

import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class TrashItem(
    val id: String,
    val name: String,
    val origin: String,
    val deletedAt: Long,
    val isDir: Boolean,
    val size: Long,
)

/**
 * Корзина для локальной памяти: файл переносится в `.Filenger-trash/<id>/data/`, рядом лежит origin.txt
 * (исходный путь и время). Перенос внутри одного тома — это переименование, поэтому он мгновенный.
 */
@Singleton
class TrashManager @Inject constructor() {
    private val root = File(Environment.getExternalStorageDirectory(), ".Filenger-trash")

    fun isInside(path: String): Boolean = path == root.path || path.startsWith(root.path + "/")

    /** Возвращает id записи корзины (нужен для отмены удаления). */
    suspend fun moveToTrash(path: String): String = withContext(Dispatchers.IO) {
        val src = File(path)
        if (!src.exists()) throw IOException("Not found: $path")
        val entry = File(root, UUID.randomUUID().toString())
        val data = File(entry, "data").also { it.mkdirs() }
        File(root, ".nomedia").takeIf { !it.exists() }?.createNewFile()
        val dst = File(data, src.name)
        if (!src.renameTo(dst)) {
            src.copyRecursively(dst, overwrite = false)
            if (!src.deleteRecursively()) throw IOException("Cannot delete ${src.name}")
        }
        File(entry, "origin.txt").writeText(src.absolutePath + "\n" + System.currentTimeMillis())
        entry.name
    }

    suspend fun list(): List<TrashItem> = withContext(Dispatchers.IO) {
        root.listFiles { f -> f.isDirectory }.orEmpty().mapNotNull { entry ->
            val file = File(entry, "data").listFiles()?.firstOrNull() ?: return@mapNotNull null
            val lines = runCatching { File(entry, "origin.txt").readLines() }.getOrDefault(emptyList())
            TrashItem(
                id = entry.name,
                name = file.name,
                origin = lines.getOrNull(0) ?: file.name,
                deletedAt = lines.getOrNull(1)?.toLongOrNull() ?: entry.lastModified(),
                isDir = file.isDirectory,
                size = if (file.isDirectory) 0 else file.length(),
            )
        }.sortedByDescending { it.deletedAt }
    }

    /** Возвращает путь, куда восстановлен файл (если исходное имя занято — с суффиксом). */
    suspend fun restore(id: String): String = withContext(Dispatchers.IO) {
        val entry = File(root, id)
        val file = File(entry, "data").listFiles()?.firstOrNull() ?: throw IOException("Not found")
        val origin = File(File(entry, "origin.txt").readLines().firstOrNull() ?: file.name)
        val dir = origin.parentFile ?: File(Environment.getExternalStorageDirectory().path)
        dir.mkdirs()
        var target = File(dir, origin.name)
        var n = 1
        while (target.exists()) {
            val stem = origin.nameWithoutExtension
            val ext = origin.extension.let { if (it.isEmpty() || origin.isDirectory) "" else ".$it" }
            target = File(dir, "$stem ($n)$ext")
            n++
        }
        if (!file.renameTo(target)) {
            file.copyRecursively(target, overwrite = false)
            file.deleteRecursively()
        }
        entry.deleteRecursively()
        target.absolutePath
    }

    suspend fun delete(id: String) = withContext(Dispatchers.IO) {
        File(root, id).deleteRecursively()
        Unit
    }

    suspend fun empty() = withContext(Dispatchers.IO) {
        root.listFiles { f -> f.isDirectory }.orEmpty().forEach { it.deleteRecursively() }
    }
}
