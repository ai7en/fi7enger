package com.ai7en.filenger.core.patch

import java.io.File
import java.io.RandomAccessFile
import java.util.zip.CRC32

enum class PatchError { Unsupported, Corrupt, WrongRom, BadResult }

class PatchException(val error: PatchError) : Exception(error.name)

/**
 * Применение патчей к образам игр старых консолей: IPS (и IPS32), UPS, BPS и PPF (1.0–3.0).
 * Исходный образ не меняется: результат пишется в новый файл. Файлы читаются и пишутся потоково,
 * поэтому большие образы (PS1 BIN) не занимают память.
 */
object RomPatcher {
    val extensions = setOf("ips", "ups", "bps", "ppf")

    fun isPatch(name: String) = name.substringAfterLast('.', "").lowercase() in extensions

    private const val MAX_PATCH = 256L * 1024 * 1024

    fun apply(patch: File, rom: File, out: File, progress: (Float) -> Unit = {}) {
        if (patch.length() > MAX_PATCH) throw PatchException(PatchError.Corrupt)
        val p = patch.readBytes()
        try {
            when {
                p.starts("PATCH") -> ips(p, rom, out, progress, wide = false)
                p.starts("IPS32") -> ips(p, rom, out, progress, wide = true)
                p.starts("UPS1") -> ups(p, rom, out, progress)
                p.starts("BPS1") -> bps(p, rom, out, progress)
                p.starts("PPF") -> ppf(p, rom, out, progress)
                else -> throw PatchException(PatchError.Unsupported)
            }
        } catch (e: IndexOutOfBoundsException) {
            throw PatchException(PatchError.Corrupt)
        }
    }

    // ---------- IPS ----------

    private fun ips(p: ByteArray, rom: File, out: File, progress: (Float) -> Unit, wide: Boolean) {
        copyFile(rom, out) { progress(it * 0.6f) }
        val eof = if (wide) "EEOF" else "EOF"
        val c = Cursor(p, 5)
        RandomAccessFile(out, "rw").use { raf ->
            while (c.pos < p.size) {
                if (p.matchesAt(c.pos, eof)) {
                    c.pos += eof.length
                    // После маркера конца может стоять новая длина файла (расширение «усечение»).
                    val tail = if (wide) 4 else 3
                    if (p.size - c.pos >= tail) raf.setLength(if (wide) c.u32be() else c.u24be())
                    break
                }
                val offset = if (wide) c.u32be() else c.u24be()
                val size = c.u16be()
                if (size == 0) {
                    val n = c.u16be()
                    val v = c.u8().toByte()
                    raf.seek(offset)
                    val block = ByteArray(minOf(n, 65536)) { v }
                    var left = n
                    while (left > 0) {
                        val k = minOf(left, block.size)
                        raf.write(block, 0, k)
                        left -= k
                    }
                } else {
                    if (c.pos + size > p.size) throw PatchException(PatchError.Corrupt)
                    raf.seek(offset)
                    raf.write(p, c.pos, size)
                    c.pos += size
                }
                progress(0.6f + 0.4f * c.pos / p.size)
            }
        }
    }

    // ---------- UPS ----------

    private fun ups(p: ByteArray, rom: File, out: File, progress: (Float) -> Unit) {
        if (p.size < 4 + 3 + 12) throw PatchException(PatchError.Corrupt)
        val end = p.size - 12
        val crcIn = le32(p, end)
        val crcOut = le32(p, end + 4)
        val crcPatch = le32(p, end + 8)
        if (crc32(p, 0, p.size - 4) != crcPatch) throw PatchException(PatchError.Corrupt)
        val c = Cursor(p, 4)
        val inSize = c.vlq()
        val outSize = c.vlq()
        val romCrc = crc32(rom)
        // UPS обратим: патч можно применить и к уже пропатченному образу, получив оригинал.
        val (target, expected) = when {
            rom.length() == inSize && romCrc == crcIn -> outSize to crcOut
            rom.length() == outSize && romCrc == crcOut -> inSize to crcIn
            else -> throw PatchException(PatchError.WrongRom)
        }
        copyFile(rom, out) { progress(it * 0.5f) }
        RandomAccessFile(out, "rw").use { raf ->
            raf.setLength(target)
            var pos = 0L
            while (c.pos < end) {
                pos += c.vlq()
                var stop = c.pos
                while (stop < end && p[stop] != 0.toByte()) stop++
                if (stop >= end) throw PatchException(PatchError.Corrupt)
                val runLen = stop - c.pos + 1 // вместе с завершающим нулём
                val usable = minOf(runLen.toLong(), maxOf(0L, target - pos)).toInt()
                if (usable > 0) {
                    val buf = ByteArray(usable)
                    raf.seek(pos)
                    raf.readFully(buf)
                    for (i in 0 until usable) buf[i] = (buf[i].toInt() xor p[c.pos + i].toInt()).toByte()
                    raf.seek(pos)
                    raf.write(buf)
                }
                pos += runLen
                c.pos = stop + 1
                progress(0.5f + 0.4f * c.pos / p.size)
            }
        }
        if (crc32(out) != expected) throw PatchException(PatchError.BadResult)
        progress(1f)
    }

    // ---------- BPS ----------

    private fun bps(p: ByteArray, rom: File, out: File, progress: (Float) -> Unit) {
        if (p.size < 4 + 3 + 12) throw PatchException(PatchError.Corrupt)
        val end = p.size - 12
        val srcCrc = le32(p, end)
        val tgtCrc = le32(p, end + 4)
        val patchCrc = le32(p, end + 8)
        if (crc32(p, 0, p.size - 4) != patchCrc) throw PatchException(PatchError.Corrupt)
        val c = Cursor(p, 4)
        val srcSize = c.vlq()
        val tgtSize = c.vlq()
        val meta = c.vlq()
        c.pos += meta.toInt()
        if (rom.length() != srcSize || crc32(rom) != srcCrc) throw PatchException(PatchError.WrongRom)

        out.delete()
        val buf = ByteArray(64 * 1024)
        RandomAccessFile(rom, "r").use { src ->
            RandomAccessFile(out, "rw").use { dst ->
                var outPos = 0L
                var srcRel = 0L
                var tgtRel = 0L
                while (c.pos < end) {
                    val data = c.vlq()
                    val cmd = (data and 3).toInt()
                    val len = (data shr 2) + 1
                    if (outPos + len > tgtSize) throw PatchException(PatchError.Corrupt)
                    when (cmd) {
                        0 -> copyBetween(src, outPos, dst, outPos, len, buf)
                        1 -> {
                            if (c.pos + len > end) throw PatchException(PatchError.Corrupt)
                            dst.seek(outPos)
                            dst.write(p, c.pos, len.toInt())
                            c.pos += len.toInt()
                        }
                        2 -> {
                            val d = c.vlq()
                            srcRel += if (d and 1L != 0L) -(d shr 1) else (d shr 1)
                            if (srcRel < 0 || srcRel + len > srcSize) throw PatchException(PatchError.Corrupt)
                            copyBetween(src, srcRel, dst, outPos, len, buf)
                            srcRel += len
                        }
                        else -> {
                            val d = c.vlq()
                            tgtRel += if (d and 1L != 0L) -(d shr 1) else (d shr 1)
                            if (tgtRel < 0 || tgtRel >= outPos) throw PatchException(PatchError.Corrupt)
                            copyWithin(dst, tgtRel, outPos, len, buf)
                            tgtRel += len
                        }
                    }
                    outPos += len
                    progress(0.9f * c.pos / p.size)
                }
                if (outPos != tgtSize) throw PatchException(PatchError.Corrupt)
            }
        }
        if (crc32(out) != tgtCrc) throw PatchException(PatchError.BadResult)
        progress(1f)
    }

    // ---------- PPF ----------

    private fun ppf(p: ByteArray, rom: File, out: File, progress: (Float) -> Unit) {
        if (p.size < 56) throw PatchException(PatchError.Corrupt)
        val version = p[3].toInt() - '0'.code
        if (version !in 1..3) throw PatchException(PatchError.Unsupported)
        var end = p.size
        val diz = p.indexOf("@BEGIN_FILE_ID.DIZ", 56)
        if (diz > 0) end = diz

        var pos: Int
        val wideOffset = version == 3
        var undo = false
        when (version) {
            1 -> pos = 56
            2 -> {
                if (p.size < 1084) throw PatchException(PatchError.Corrupt)
                if (le32(p, 56) != rom.length()) throw PatchException(PatchError.WrongRom)
                checkBlock(rom, p, 60, 0x9320L)
                pos = 1084
            }
            else -> {
                if (p.size < 60) throw PatchException(PatchError.Corrupt)
                val imageType = p[56].toInt()
                val blockCheck = p[57].toInt() != 0
                undo = p[58].toInt() != 0
                pos = 60
                if (blockCheck) {
                    if (p.size < 60 + 1024) throw PatchException(PatchError.Corrupt)
                    checkBlock(rom, p, 60, if (imageType == 1) 0x80A0L else 0x9320L)
                    pos = 60 + 1024
                }
            }
        }
        copyFile(rom, out) { progress(it * 0.7f) }
        val c = Cursor(p, pos)
        RandomAccessFile(out, "rw").use { raf ->
            val head = if (wideOffset) 9 else 5
            while (c.pos + head <= end) {
                val offset = if (wideOffset) c.u64le() else c.u32le()
                val n = c.u8()
                if (c.pos + n > end) throw PatchException(PatchError.Corrupt)
                raf.seek(offset)
                raf.write(p, c.pos, n)
                c.pos += n
                if (undo) c.pos += n
                progress(0.7f + 0.3f * c.pos / p.size)
            }
        }
    }

    private fun checkBlock(rom: File, p: ByteArray, at: Int, romOffset: Long) {
        if (rom.length() < romOffset + 1024) throw PatchException(PatchError.WrongRom)
        val buf = ByteArray(1024)
        RandomAccessFile(rom, "r").use { it.seek(romOffset); it.readFully(buf) }
        for (i in 0 until 1024) if (buf[i] != p[at + i]) throw PatchException(PatchError.WrongRom)
    }

    // ---------- вспомогательное ----------

    private class Cursor(val b: ByteArray, var pos: Int) {
        fun u8(): Int = b[pos++].toInt() and 0xFF
        fun u16be(): Int = (u8() shl 8) or u8()
        fun u24be(): Long = (u8().toLong() shl 16) or (u8().toLong() shl 8) or u8().toLong()
        fun u32be(): Long = (u24be() shl 8) or u8().toLong()
        fun u32le(): Long { var v = 0L; for (i in 0 until 4) v = v or (u8().toLong() shl (8 * i)); return v }
        fun u64le(): Long { var v = 0L; for (i in 0 until 8) v = v or (u8().toLong() shl (8 * i)); return v }

        /** Число переменной длины, общее для UPS и BPS. */
        fun vlq(): Long {
            var data = 0L
            var shift = 1L
            while (true) {
                val x = u8()
                data += (x and 0x7F).toLong() * shift
                if (x and 0x80 != 0) break
                shift = shift shl 7
                data += shift
                if (shift < 0) throw PatchException(PatchError.Corrupt)
            }
            return data
        }
    }

    private fun ByteArray.starts(s: String) = size >= s.length && s.indices.all { this[it] == s[it].code.toByte() }
    private fun ByteArray.matchesAt(at: Int, s: String) = at + s.length <= size && s.indices.all { this[at + it] == s[it].code.toByte() }
    private fun ByteArray.indexOf(s: String, from: Int): Int {
        for (i in from..size - s.length) if (matchesAt(i, s)) return i
        return -1
    }

    private fun le32(b: ByteArray, at: Int): Long =
        (b[at].toLong() and 0xFF) or ((b[at + 1].toLong() and 0xFF) shl 8) or
            ((b[at + 2].toLong() and 0xFF) shl 16) or ((b[at + 3].toLong() and 0xFF) shl 24)

    private fun crc32(b: ByteArray, from: Int, to: Int): Long = CRC32().apply { update(b, from, to - from) }.value

    private fun crc32(f: File): Long {
        val crc = CRC32()
        val buf = ByteArray(1 shl 20)
        f.inputStream().use { input ->
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                crc.update(buf, 0, n)
            }
        }
        return crc.value
    }

    private fun copyFile(src: File, dst: File, progress: (Float) -> Unit) {
        val total = src.length().coerceAtLeast(1)
        var done = 0L
        val buf = ByteArray(1 shl 20)
        src.inputStream().use { input ->
            dst.outputStream().use { output ->
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    output.write(buf, 0, n)
                    done += n
                    progress(done.toFloat() / total)
                }
            }
        }
    }

    private fun copyBetween(src: RandomAccessFile, from: Long, dst: RandomAccessFile, to: Long, len: Long, buf: ByteArray) {
        var done = 0L
        while (done < len) {
            val k = minOf(len - done, buf.size.toLong()).toInt()
            src.seek(from + done)
            src.readFully(buf, 0, k)
            dst.seek(to + done)
            dst.write(buf, 0, k)
            done += k
        }
    }

    /** Копирование внутри одного файла; куски не длиннее расстояния, поэтому перекрытие даёт верный повтор. */
    private fun copyWithin(f: RandomAccessFile, from: Long, to: Long, len: Long, buf: ByteArray) {
        val dist = to - from
        var done = 0L
        while (done < len) {
            val k = minOf(len - done, dist, buf.size.toLong()).toInt()
            f.seek(from + done)
            f.readFully(buf, 0, k)
            f.seek(to + done)
            f.write(buf, 0, k)
            done += k
        }
    }
}
