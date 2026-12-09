package com.ai7en.filenger.core.convert

import java.io.BufferedOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * Кодек формата CSO (CISO v1): блоки по 2048 байт, raw deflate, старший бит индекса — «блок не сжат».
 * Блокирующий код; вызывающая сторона запускает его на IO-диспетчере.
 */
object CsoCodec {
    const val BLOCK_SIZE = 2048
    private const val HEADER_SIZE = 24
    private const val PLAIN_FLAG = 0x80000000L

    fun compress(input: File, output: File, onProgress: (Float) -> Unit = {}, shiftOverride: Int? = null) {
        val total = input.length()
        val blocks = ((total + BLOCK_SIZE - 1) / BLOCK_SIZE).toInt()
        // Для образов больше 1 ГБ выравниваем блоки по 4 байта, чтобы смещения влезали в 31 бит.
        val shift = shiftOverride ?: if (total > 0x3FFFFFFFL) 2 else 0
        val align = 1 shl shift
        val index = LongArray(blocks + 1)
        val dataStart = HEADER_SIZE + (blocks + 1) * 4L

        val deflater = Deflater(9, true)
        val raw = ByteArray(BLOCK_SIZE)
        val packed = ByteArray(BLOCK_SIZE * 2)

        try {
            input.inputStream().buffered(1 shl 16).use { src ->
                BufferedOutputStream(output.outputStream(), 1 shl 16).use { out ->
                    out.write(ByteArray(dataStart.toInt()))
                    var pos = dataStart
                    for (i in 0 until blocks) {
                        val pad = ((align - (pos % align)) % align).toInt()
                        if (pad > 0) {
                            out.write(ByteArray(pad))
                            pos += pad
                        }
                        raw.fill(0)
                        readFully(src, raw)

                        deflater.reset()
                        deflater.setInput(raw)
                        deflater.finish()
                        val len = deflater.deflate(packed)
                        val plain = !deflater.finished() || len >= BLOCK_SIZE

                        index[i] = (pos shr shift) or (if (plain) PLAIN_FLAG else 0L)
                        if (plain) {
                            out.write(raw, 0, BLOCK_SIZE)
                            pos += BLOCK_SIZE
                        } else {
                            out.write(packed, 0, len)
                            pos += len
                        }
                        if (i % 256 == 0) onProgress(i.toFloat() / blocks)
                    }
                    // Конечное смещение тоже должно быть выровнено, иначе хвост последнего блока обрежется.
                    val endPad = ((align - (pos % align)) % align).toInt()
                    if (endPad > 0) {
                        out.write(ByteArray(endPad))
                        pos += endPad
                    }
                    index[blocks] = pos shr shift
                }
            }
        } finally {
            deflater.end()
        }

        RandomAccessFile(output, "rw").use { raf ->
            val head = ByteBuffer.allocate(HEADER_SIZE + (blocks + 1) * 4).order(ByteOrder.LITTLE_ENDIAN)
            head.put("CISO".toByteArray(Charsets.US_ASCII))
            head.putInt(HEADER_SIZE)
            head.putLong(total)
            head.putInt(BLOCK_SIZE)
            head.put(1)
            head.put(shift.toByte())
            head.putShort(0)
            for (v in index) head.putInt(v.toInt())
            raf.seek(0)
            raf.write(head.array())
        }
        onProgress(1f)
    }

    fun decompress(input: File, output: File, onProgress: (Float) -> Unit = {}) {
        RandomAccessFile(input, "r").use { raf ->
            val hdr = ByteArray(HEADER_SIZE)
            raf.readFully(hdr)
            val bb = ByteBuffer.wrap(hdr).order(ByteOrder.LITTLE_ENDIAN)
            val magic = ByteArray(4).also { bb.get(it) }
            if (String(magic, Charsets.US_ASCII) != "CISO") throw IOException("Not a CSO file")
            bb.getInt() // header size
            val total = bb.getLong()
            val blockSize = bb.getInt()
            bb.get() // version
            val shift = bb.get().toInt()
            if (blockSize <= 0) throw IOException("Bad CSO block size")

            val blocks = ((total + blockSize - 1) / blockSize).toInt()
            val idxBytes = ByteArray((blocks + 1) * 4)
            raf.readFully(idxBytes)
            val idx = ByteBuffer.wrap(idxBytes).order(ByteOrder.LITTLE_ENDIAN)
            val index = LongArray(blocks + 1) { idx.getInt().toLong() and 0xFFFFFFFFL }

            val inflater = Inflater(true)
            val outBuf = ByteArray(blockSize)
            try {
                BufferedOutputStream(output.outputStream(), 1 shl 16).use { out ->
                    var written = 0L
                    for (i in 0 until blocks) {
                        val plain = index[i] and PLAIN_FLAG != 0L
                        val offset = (index[i] and 0x7FFFFFFFL) shl shift
                        val end = (index[i + 1] and 0x7FFFFFFFL) shl shift
                        val size = (end - offset).toInt()

                        raf.seek(offset)
                        val n: Int
                        if (plain) {
                            raf.readFully(outBuf, 0, blockSize)
                            n = blockSize
                        } else {
                            // +1 байт: Inflater в режиме nowrap иногда требует лишний байт на входе.
                            val comp = ByteArray(size + 1)
                            raf.readFully(comp, 0, size)
                            inflater.reset()
                            inflater.setInput(comp)
                            var got = 0
                            while (got < blockSize) {
                                val r = inflater.inflate(outBuf, got, blockSize - got)
                                if (r == 0 && (inflater.finished() || inflater.needsInput() || inflater.needsDictionary())) break
                                got += r
                            }
                            if (got != blockSize) throw IOException("Corrupt CSO block $i")
                            n = got
                        }
                        val toWrite = minOf(n.toLong(), total - written).toInt()
                        out.write(outBuf, 0, toWrite)
                        written += toWrite
                        if (i % 256 == 0) onProgress(i.toFloat() / blocks)
                    }
                }
            } finally {
                inflater.end()
            }
        }
        onProgress(1f)
    }

    private fun readFully(src: InputStream, buf: ByteArray) {
        var off = 0
        while (off < buf.size) {
            val n = src.read(buf, off, buf.size - off)
            if (n < 0) break
            off += n
        }
    }
}
