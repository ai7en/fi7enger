package com.ai7en.filenger.core.archive

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.sevenz.SevenZFile
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.archivers.zip.ZipArchiveEntry
import org.apache.commons.compress.archivers.zip.ZipArchiveOutputStream
import org.apache.commons.compress.archivers.zip.ZipFile
import org.apache.commons.compress.compressors.gzip.GzipCompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream

/** Распаковка ZIP / 7z / TAR / TAR.GZ и создание ZIP. */
object ArchiveManager {

    suspend fun extract(src: File, destDir: File) = withContext(Dispatchers.IO) {
        destDir.mkdirs()
        val name = src.name.lowercase()
        when {
            name.endsWith(".zip") -> extractZip(src, destDir)
            name.endsWith(".7z") -> extract7z(src, destDir)
            name.endsWith(".tar") -> src.inputStream().buffered().use { extractTar(it, destDir) }
            name.endsWith(".tar.gz") || name.endsWith(".tgz") ->
                GzipCompressorInputStream(BufferedInputStream(src.inputStream())).use { extractTar(it, destDir) }
            else -> throw IOException("Unsupported archive: ${src.name}")
        }
    }

    suspend fun createZip(sources: List<File>, dest: File) = withContext(Dispatchers.IO) {
        ZipArchiveOutputStream(dest).use { zip ->
            zip.setUseZip64(org.apache.commons.compress.archivers.zip.Zip64Mode.AsNeeded)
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
        val target = File(root, entryName).canonicalFile
        if (target != root && !target.path.startsWith(root.path + File.separator)) {
            throw IOException("Blocked unsafe entry: $entryName")
        }
        return target
    }
}
