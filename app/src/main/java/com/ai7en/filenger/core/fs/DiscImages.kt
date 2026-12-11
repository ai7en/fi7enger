package com.ai7en.filenger.core.fs

import java.io.Closeable
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.Inflater

/** Чтение логического образа диска (сектора по 2048 байт) с произвольным доступом. */
interface DiscReader : Closeable {
    /** Читает до [len] байт с логической позиции [pos]; -1 — конец образа. */
    fun read(pos: Long, buf: ByteArray, off: Int, len: Int): Int

    fun readFully(pos: Long, buf: ByteArray) {
        var done = 0
        while (done < buf.size) {
            val n = read(pos + done, buf, done, buf.size - done)
            if (n <= 0) throw IOException("Unexpected end of disc image")
            done += n
        }
    }
}

/** Обычный ISO: сектора по 2048 байт подряд. */
class PlainDisc(file: File) : DiscReader {
    private val raf = RandomAccessFile(file, "r")

    override fun read(pos: Long, buf: ByteArray, off: Int, len: Int): Int {
        raf.seek(pos)
        return raf.read(buf, off, len)
    }

    override fun close() = raf.close()
}

/** BIN с сырыми секторами по 2352 байта: данные лежат со смещением 16 (MODE1) или 24 (MODE2 form 1). */
class RawDisc(file: File, private val dataOffset: Int) : DiscReader {
    private val raf = RandomAccessFile(file, "r")

    override fun read(pos: Long, buf: ByteArray, off: Int, len: Int): Int {
        val sector = pos / 2048
        val inSector = (pos % 2048).toInt()
        val n = minOf(len, 2048 - inSector)
        raf.seek(sector * RAW_SECTOR + dataOffset + inSector)
        return raf.read(buf, off, n)
    }

    override fun close() = raf.close()

    companion object {
        const val RAW_SECTOR = 2352

        /** Смещение данных, если файл похож на сырой образ; иначе null. */
        fun detect(file: File): Int? {
            if (file.length() < RAW_SECTOR) return null
            val head = ByteArray(16)
            RandomAccessFile(file, "r").use { it.readFully(head) }
            val sync = head[0].toInt() == 0 && (1..10).all { head[it].toInt() == -1 } && head[11].toInt() == 0
            if (!sync) return null
            return when (head[15].toInt()) {
                1 -> 16
                2 -> 24
                else -> null
            }
        }
    }
}

/** CSO (CISO v1): индекс блоков читается один раз, блоки распаковываются по требованию. */
class CsoImage(private val file: File) {
    private val blockSize: Int
    private val shift: Int
    private val total: Long
    private val index: LongArray

    init {
        RandomAccessFile(file, "r").use { raf ->
            val hdr = ByteArray(24)
            raf.readFully(hdr)
            val bb = ByteBuffer.wrap(hdr).order(ByteOrder.LITTLE_ENDIAN)
            val magic = ByteArray(4).also { bb.get(it) }
            if (String(magic, Charsets.US_ASCII) != "CISO") throw IOException("Not a CSO file")
            bb.getInt()
            total = bb.getLong()
            blockSize = bb.getInt()
            bb.get()
            shift = bb.get().toInt()
            if (blockSize <= 0) throw IOException("Bad CSO block size")
            val blocks = ((total + blockSize - 1) / blockSize).toInt()
            val raw = ByteArray((blocks + 1) * 4)
            raf.readFully(raw)
            val idx = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN)
            index = LongArray(blocks + 1) { idx.getInt().toLong() and 0xFFFFFFFFL }
        }
    }

    fun reader(): DiscReader = object : DiscReader {
        private val raf = RandomAccessFile(file, "r")
        private val inflater = Inflater(true)
        private val block = ByteArray(blockSize)
        private var cached = -1

        private fun load(i: Int) {
            if (cached == i) return
            val plain = index[i] and PLAIN != 0L
            val offset = (index[i] and 0x7FFFFFFFL) shl shift
            val end = (index[i + 1] and 0x7FFFFFFFL) shl shift
            raf.seek(offset)
            if (plain) {
                raf.readFully(block, 0, blockSize)
            } else {
                val size = (end - offset).toInt()
                val comp = ByteArray(size + 1)
                raf.readFully(comp, 0, size)
                inflater.reset()
                inflater.setInput(comp)
                var got = 0
                while (got < blockSize) {
                    val r = inflater.inflate(block, got, blockSize - got)
                    if (r == 0 && (inflater.finished() || inflater.needsInput() || inflater.needsDictionary())) break
                    got += r
                }
                if (got != blockSize) throw IOException("Corrupt CSO block $i")
            }
            cached = i
        }

        override fun read(pos: Long, buf: ByteArray, off: Int, len: Int): Int {
            if (pos >= total) return -1
            val want = minOf(len.toLong(), total - pos).toInt()
            var done = 0
            while (done < want) {
                val p = pos + done
                load((p / blockSize).toInt())
                val inBlock = (p % blockSize).toInt()
                val n = minOf(blockSize - inBlock, want - done)
                System.arraycopy(block, inBlock, buf, off + done, n)
                done += n
            }
            return done
        }

        override fun close() {
            inflater.end()
            raf.close()
        }
    }

    private companion object {
        const val PLAIN = 0x80000000L
    }
}
