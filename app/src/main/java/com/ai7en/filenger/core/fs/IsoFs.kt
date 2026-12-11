package com.ai7en.filenger.core.fs

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/** Образ ISO 9660 как папка, только чтение (секторы по 2048 байт, без Joliet и Rock Ridge). */
class IsoFs(
    private val openReader: () -> DiscReader,
    /** Вызывается при закрытии (например, удалить временный образ). */
    private val onClose: () -> Unit = {},
) : VFileSystem {
    constructor(iso: File) : this({ PlainDisc(iso) })

    override val isLocal = false
    override val isReadOnly = true

    private class Rec(val name: String, val extent: Long, val size: Long, val isDir: Boolean, val modified: Long)

    private var root: Rec? = null

    private fun le32(b: ByteArray, o: Int): Long =
        (b[o].toLong() and 0xFF) or ((b[o + 1].toLong() and 0xFF) shl 8) or
            ((b[o + 2].toLong() and 0xFF) shl 16) or ((b[o + 3].toLong() and 0xFF) shl 24)

    private fun rootRec(): Rec {
        root?.let { return it }
        openReader().use { f ->
            val pvd = ByteArray(SECTOR)
            f.readFully(16L * SECTOR, pvd)
            if (pvd[0].toInt() != 1 || String(pvd, 1, 5, Charsets.US_ASCII) != "CD001") throw IOException("Unsupported ISO image")
            return Rec("", le32(pvd, 156 + 2), le32(pvd, 156 + 10), true, 0).also { root = it }
        }
    }

    private fun parseDir(dir: Rec): List<Rec> {
        if (dir.size <= 0 || dir.size > 64L * 1024 * 1024) return emptyList()
        val data = ByteArray(dir.size.toInt())
        openReader().use { f -> f.readFully(dir.extent * SECTOR, data) }
        val out = ArrayList<Rec>()
        var pos = 0
        while (pos < data.size) {
            val len = data[pos].toInt() and 0xFF
            if (len == 0) {
                pos = (pos / SECTOR + 1) * SECTOR
                continue
            }
            if (pos + len > data.size || len < 34) break
            val nameLen = data[pos + 32].toInt() and 0xFF
            val first = data[pos + 33].toInt()
            if (!(nameLen == 1 && (first == 0 || first == 1))) {
                var name = String(data, pos + 33, nameLen, Charsets.ISO_8859_1).substringBefore(';').trimEnd('.')
                if (name.isEmpty()) name = "?"
                val flags = data[pos + 25].toInt()
                val cal = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
                    clear()
                    set(1900 + (data[pos + 18].toInt() and 0xFF), (data[pos + 19].toInt() and 0xFF) - 1, data[pos + 20].toInt() and 0xFF,
                        data[pos + 21].toInt() and 0xFF, data[pos + 22].toInt() and 0xFF, data[pos + 23].toInt() and 0xFF)
                }
                out += Rec(name, le32(data, pos + 2), le32(data, pos + 10), flags and 2 != 0, cal.timeInMillis)
            }
            pos += len
        }
        return out
    }

    private fun resolve(path: String): Rec {
        var cur = rootRec()
        for (part in path.trim('/').split('/').filter { it.isNotEmpty() }) {
            cur = parseDir(cur).firstOrNull { it.name.equals(part, ignoreCase = true) } ?: throw FileNotFoundException(path)
        }
        return cur
    }

    override suspend fun list(path: String): List<VFile> = withContext(Dispatchers.IO) {
        val dir = resolve(path)
        val base = if (path.endsWith("/")) path else "$path/"
        parseDir(dir).map { VFile(base + it.name, it.name, it.isDir, it.size, it.modified) }
    }

    override suspend fun open(path: String): InputStream = withContext(Dispatchers.IO) {
        val rec = resolve(path)
        if (rec.isDir) throw IOException("Not a file: $path")
        val reader = openReader()
        object : InputStream() {
            private var left = rec.size
            private var pos = rec.extent * SECTOR
            private val one = ByteArray(1)

            override fun read(): Int = if (read(one, 0, 1) < 0) -1 else one[0].toInt() and 0xFF

            override fun read(b: ByteArray, off: Int, len: Int): Int {
                if (left <= 0) return -1
                val n = reader.read(pos, b, off, minOf(len.toLong(), left).toInt())
                if (n > 0) {
                    left -= n
                    pos += n
                }
                return n
            }

            override fun close() = reader.close()
        }
    }

    private fun readOnly(): Nothing = throw UnsupportedOperationException("ISO image is read-only")

    override suspend fun create(path: String): OutputStream = readOnly()
    override suspend fun mkdir(path: String) = readOnly()
    override suspend fun delete(file: VFile) = readOnly()
    override suspend fun rename(file: VFile, newPath: String) = readOnly()
    override fun close() = onClose()

    private companion object {
        const val SECTOR = 2048
    }
}
