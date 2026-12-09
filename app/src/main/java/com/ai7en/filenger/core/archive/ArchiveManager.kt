package com.ai7en.filenger.core.archive

import com.github.junrar.Archive
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.archivers.zip.Zip64Mode
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream
import org.apache.commons.compress.archivers.zip.ZipFile
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream

data class ArchiveEntryInfo(
    /** Имя записи как оно записано в архиве — по нему запись извлекается. */
    val rawName: String,
    /** Нормализованный путь без начального и конечного «/». */
    val path: String,
    val isDir: Boolean,
    val size: Long,
    val modified: Long,
)

/** Чтение ZIP / 7z / RAR (v4) / TAR / TAR.GZ, создание ZIP. */
object ArchiveManager {

    enum class Format { Zip, SevenZ, Rar, Tar, TarGz }

    fun formatOf(fileName: String): Format? {
        val n = fileName.lowercase()
        return when {
            n.endsWith(".zip") -> Format.Zip
            n.endsWith(".7z") -> Format.SevenZ
            n.endsWith(".rar") -> Format.Rar
            n.endsWith(".tar.gz") || n.endsWith(".tgz") -> Format.TarGz
            n.endsWith(".tar") -> Format.Tar
            else -> null
        }
    }

    private fun formatOrThrow(src: File) =
        formatOf(src.name) ?: throw IOException("Unsupported archive: ${src.name}")

    private fun normalize(name: String) = name.replace('\\', '/').trim('/')

    suspend fun extract(src: File, destDir: File) = withContext(Dispatchers.IO) {
        destDir.mkdirs()
        when (formatOrThrow(src)) {
            Format.Zip -> extractZip(src, destDir)
            Format.SevenZ -> extract7z(src, destDir)
            Format.Rar -> extractRar(src, destDir)
            Format.Tar -> src.inputStream().buffered().use { extractTar(it, destDir) }
            Format.TarGz -> GzipCompressorInputStream(BufferedInputStream(src.inputStream()))
                .use { extractTar(it, destDir) }
        }
    }

    /** Список записей архива без распаковки. */
    fun listEntries(src: File): List<ArchiveEntryInfo> {
        val out = ArrayList<ArchiveEntryInfo>()
        fun add(raw: String, dir: Boolean, size: Long, time: Long) {
            val p = normalize(raw)
            if (p.isNotEmpty()) out += ArchiveEntryInfo(raw, p, dir, if (dir) 0 else size.coerceAtLeast(0), time)
        }
        when (formatOrThrow(src)) {
            Format.Zip -> ZipFile.builder().setFile(src).get().use { zip ->
                for (e in zip.entries.asSequence()) add(e.name, e.isDirectory, e.size, e.time)
            }
            Format.SevenZ -> SevenZFile.builder().setFile(src).get().use { sz ->
                for (e in sz.entries) {
                    add(e.name, e.isDirectory, e.size, if (e.hasLastModifiedDate) e.lastModifiedDate.time else 0L)
                }
            }
            Format.Rar -> Archive(src).use { rar ->
                for (h in rar.fileHeaders) add(h.fileName, h.isDirectory, h.fullUnpackSize, h.getMTime()?.time ?: 0L)
            }
            Format.Tar -> src.inputStream().buffered().use { listTar(it, ::add) }
            Format.TarGz -> GzipCompressorInputStream(BufferedInputStream(src.inputStream()))
                .use { listTar(it, ::add) }
        }
        return out
    }

    private fun listTar(input: InputStream, add: (String, Boolean, Long, Long) -> Unit) {
        TarArchiveInputStream(input).use { tar ->
            while (true) {
                val e = tar.nextEntry ?: break
                add(e.name, e.isDirectory, e.size, e.lastModifiedDate.time)
            }
        }
    }

    /** Извлекает одну запись (по [rawName]) в файл [dest]. */
    fun extractEntry(src: File, rawName: String, dest: File) {
        dest.parentFile?.mkdirs()
        when (formatOrThrow(src)) {
            Format.Zip -> ZipFile.builder().setFile(src).get().use { zip ->
                val entry = zip.getEntry(rawName) ?: throw IOException("Entry not found: $rawName")
                zip.getInputStream(entry).use { writeTo(it, dest) }
            }
            Format.SevenZ -> SevenZFile.builder().setFile(src).get().use { sz ->
                val buf = ByteArray(64 * 1024)
                var entry = sz.nextEntry
                while (entry != null) {
                    if (entry.name == rawName) {
                        dest.outputStream().buffered().use { out ->
                            while (true) {
                                val n = sz.read(buf)
                                if (n < 0) break
                                out.write(buf, 0, n)
                            }
                        }
                        return
                    }
                    entry = sz.nextEntry
                }
                throw IOException("Entry not found: $rawName")
            }
            Format.Rar -> Archive(src).use { rar ->
                val header = rar.fileHeaders.firstOrNull { it.fileName == rawName }
                    ?: throw IOException("Entry not found: $rawName")
                dest.outputStream().buffered().use { rar.extractFile(header, it) }
            }
            Format.Tar -> src.inputStream().buffered().use { extractTarEntry(it, rawName, dest) }
            Format.TarGz -> GzipCompressorInputStream(BufferedInputStream(src.inputStream()))
                .use { extractTarEntry(it, rawName, dest) }
        }
    }

    private fun extractTarEntry(input: InputStream, rawName: String, dest: File) {
        TarArchiveInputStream(input).use { tar ->
            while (true) {
                val e = tar.nextEntry ?: break
                if (e.name == rawName) {
                    writeTo(tar, dest)
                    return
                }
            }
            throw IOException("Entry not found: $rawName")
        }
    }

    suspend fun createZip(sources: List<File>, dest: File) = withContext(Dispatchers.IO) {
        ZipArchiveOutputStream(dest).use { zip ->
            zip.setUseZip64(Zip64Mode.AsNeeded)
            for (src in sources) addToZip(zip, src, src.name)
        }
    }

    private fun addToZip(zip: ZipArchiveOutputStream, file: File, entryName: String) {
        if (file.isDirectory) {
            zip.putArchiveEntry(ZipArchiveEntry(file, entryName))
            zip.closeArchiveEntry()
            file.listFiles()?.forEach { addToZip(zip, it, "$entryName/${it.name}") }
        } else {
            zip.putArchiveEntry(ZipArchiveEntry(file, entryName))
            file.inputStream().use { it.copyTo(zip) }
            zip.closeArchiveEntry()
        }
    }

    private fun extractZip(src: File, dest: File) {
        ZipFile.builder().setFile(src).get().use { zip ->
            for (entry in zip.entries.asSequence()) {
                val target = safeTarget(dest, entry.name)
                if (entry.isDirectory) target.mkdirs()
                else {
                    target.parentFile?.mkdirs()
                    zip.getInputStream(entry).use { writeTo(it, target) }
                }
            }
        }
    }

    private fun extract7z(src: File, dest: File) {
        SevenZFile.builder().setFile(src).get().use { sz ->
            var entry = sz.nextEntry
            val buf = ByteArray(64 * 1024)
            while (entry != null) {
                val target = safeTarget(dest, entry.name)
                if (entry.isDirectory) target.mkdirs()
                else {
                    target.parentFile?.mkdirs()
                    target.outputStream().buffered().use { out ->
                        while (true) {
                            val n = sz.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                        }
                    }
                }
                entry = sz.nextEntry
            }
        }
    }

    private fun extractRar(src: File, dest: File) {
        Archive(src).use { rar ->
            for (h in rar.fileHeaders) {
                val target = safeTarget(dest, h.fileName)
                if (h.isDirectory) target.mkdirs()
                else {
                    target.parentFile?.mkdirs()
                    target.outputStream().buffered().use { rar.extractFile(h, it) }
                }
            }
        }
    }

    private fun extractTar(input: InputStream, dest: File) {
        TarArchiveInputStream(input).use { tar ->
            while (true) {
                val entry = tar.nextEntry ?: break
                val target = safeTarget(dest, entry.name)
                if (entry.isDirectory) target.mkdirs()
                else {
                    target.parentFile?.mkdirs()
                    writeTo(tar, target)
                }
            }
        }
    }

    private fun writeTo(input: InputStream, target: File) {
        target.outputStream().buffered().use { input.copyTo(it) }
    }

    /** Защита от zip-slip: итоговый путь обязан остаться внутри папки назначения. */
    private fun safeTarget(dest: File, entryName: String): File {
        val root = dest.canonicalFile
        val target = File(root, entryName.replace('\\', '/')).canonicalFile
        if (target != root && !target.path.startsWith(root.path + File.separator)) {
            throw IOException("Blocked unsafe entry: $entryName")
        }
        return target
    }
}
