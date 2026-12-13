package com.ai7en.filenger.core.archive

import me.zhanghai.android.libarchive.Archive
import me.zhanghai.android.libarchive.ArchiveEntry
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.ByteBuffer

/** Чтение RAR (v4 и v5) через libarchive. Только чтение; запароленные архивы не поддерживаются. */
internal object RarReader {
    private const val BLOCK = 64 * 1024

    private inline fun <T> withArchive(src: File, block: (Long) -> T): T {
        val archive = Archive.readNew()
        try {
            Archive.setCharset(archive, "UTF-8".toByteArray(Charsets.UTF_8))
            Archive.readSupportFilterAll(archive)
            Archive.readSupportFormatRar(archive)
            Archive.readSupportFormatRar5(archive)
            Archive.readOpenFileName(archive, src.absolutePath.toByteArray(Charsets.UTF_8), BLOCK.toLong())
            return block(archive)
        } finally {
            runCatching { Archive.free(archive) }
        }
    }

    private fun nameOf(entry: Long): String =
        ArchiveEntry.pathnameUtf8(entry)
            ?: ArchiveEntry.pathname(entry)?.toString(Charsets.UTF_8)
            ?: ""

    private fun typeOf(entry: Long): Int = ArchiveEntry.stat(entry).stMode and ArchiveEntry.AE_IFMT

    fun list(src: File): List<ArchiveEntryInfo> = withArchive(src) { archive ->
        val result = ArrayList<ArchiveEntryInfo>()
        var entry = Archive.readNextHeader(archive)
        while (entry != 0L) {
            val type = typeOf(entry)
            // Ссылки и спецфайлы пропускаем: их нельзя ни показать, ни безопасно распаковать.
            if (type == ArchiveEntry.AE_IFDIR || type == ArchiveEntry.AE_IFREG) {
                val stat = ArchiveEntry.stat(entry)
                val name = nameOf(entry)
                val path = name.replace('\\', '/').trim('/')
                if (path.isNotEmpty()) {
                    val isDir = type == ArchiveEntry.AE_IFDIR
                    result += ArchiveEntryInfo(
                        rawName = name,
                        path = path,
                        isDir = isDir,
                        size = if (isDir) 0 else stat.stSize.coerceAtLeast(0),
                        modified = stat.stMtim.tvSec * 1000,
                    )
                }
            }
            entry = Archive.readNextHeader(archive)
        }
        result
    }

    /** Распаковывает всё; [target] превращает имя записи в безопасный путь внутри папки назначения. */
    /** [target] возвращает файл для записи; для файлов null означает «пропустить». Для папок значение используется как есть. */
    fun extractAll(src: File, target: (name: String, isDir: Boolean, size: Long, modified: Long) -> File?) = withArchive(src) { archive ->
        var entry = Archive.readNextHeader(archive)
        while (entry != 0L) {
            val type = typeOf(entry)
            val name = nameOf(entry)
            if (name.isNotBlank()) {
                when (type) {
                    ArchiveEntry.AE_IFDIR -> target(name, true, 0L, -1L)?.mkdirs()
                    ArchiveEntry.AE_IFREG -> {
                        val stat = ArchiveEntry.stat(entry)
                        val file = target(name, false, stat.stSize, stat.stMtim.tvSec * 1000)
                        if (file != null) {
                            file.parentFile?.mkdirs()
                            writeData(archive, file)
                        }
                    }
                }
            }
            entry = Archive.readNextHeader(archive)
        }
    }

    fun extractEntry(src: File, rawName: String, dest: File) = withArchive(src) { archive ->
        var entry = Archive.readNextHeader(archive)
        while (entry != 0L) {
            if (typeOf(entry) == ArchiveEntry.AE_IFREG && nameOf(entry) == rawName) {
                writeData(archive, dest)
                return@withArchive
            }
            entry = Archive.readNextHeader(archive)
        }
        throw IOException("Entry not found: $rawName")
    }

    /** Читает данные текущей записи в файл. */
    private fun writeData(archive: Long, dest: File) {
        val buffer = ByteBuffer.allocateDirect(BLOCK)
        FileOutputStream(dest).channel.use { channel ->
            while (true) {
                buffer.clear()
                Archive.readData(archive, buffer)
                val read = buffer.position()
                if (read == 0) break
                buffer.flip()
                while (buffer.hasRemaining()) channel.write(buffer)
            }
        }
    }
}
