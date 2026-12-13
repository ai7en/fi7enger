package com.ai7en.filenger.core.patch

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.CRC32

class RomPatcherTest {
    private fun dir() = java.nio.file.Files.createTempDirectory("patch").toFile()

    private fun run(rom: ByteArray, patch: ByteArray, name: String): ByteArray {
        val d = dir()
        try {
            val r = File(d, "r.bin").apply { writeBytes(rom) }
            val p = File(d, name).apply { writeBytes(patch) }
            val o = File(d, "o.bin")
            RomPatcher.apply(p, r, o)
            return o.readBytes()
        } finally {
            d.deleteRecursively()
        }
    }

    private fun crc(b: ByteArray) = CRC32().apply { update(b) }.value
    private fun le32(v: Long) = ByteArray(4) { ((v shr (8 * it)) and 0xFF).toByte() }

    private fun vlq(n0: Long): ByteArray {
        var n = n0
        val o = ByteArrayOutputStream()
        while (true) {
            val x = (n and 0x7F).toInt()
            n = n shr 7
            if (n == 0L) { o.write(0x80 or x); break }
            o.write(x)
            n--
        }
        return o.toByteArray()
    }

    private fun withCrc(body: ByteArray, srcCrc: Long, tgtCrc: Long): ByteArray {
        val head = body + le32(srcCrc) + le32(tgtCrc)
        return head + le32(crc(head))
    }

    @Test
    fun ipsPatchesAndRle() {
        val rom = ByteArray(10) { it.toByte() }
        val patch = "PATCH".toByteArray() +
            byteArrayOf(0, 0, 2, 0, 2, 0xAA.toByte(), 0xBB.toByte()) +
            byteArrayOf(0, 0, 6, 0, 0, 0, 3, 0xFF.toByte()) +
            "EOF".toByteArray()
        val expected = byteArrayOf(0, 1, 0xAA.toByte(), 0xBB.toByte(), 4, 5, 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 9)
        assertArrayEquals(expected, run(rom, patch, "a.ips"))
    }

    @Test
    fun ipsExtendsFile() {
        val rom = ByteArray(4) { 1 }
        val patch = "PATCH".toByteArray() + byteArrayOf(0, 0, 6, 0, 1, 7) + "EOF".toByteArray()
        assertArrayEquals(byteArrayOf(1, 1, 1, 1, 0, 0, 7), run(rom, patch, "a.ips"))
    }

    @Test
    fun bpsAllCommands() {
        val src = "ABCDEFGH".toByteArray()
        val tgt = "ABCDxyzCDABC".toByteArray()
        val body = ByteArrayOutputStream().apply {
            write("BPS1".toByteArray())
            write(vlq(src.size.toLong())); write(vlq(tgt.size.toLong())); write(vlq(0))
            write(vlq(((4L - 1) shl 2) or 0))           // SourceRead 4
            write(vlq(((3L - 1) shl 2) or 1)); write("xyz".toByteArray()) // TargetRead 3
            write(vlq(((2L - 1) shl 2) or 2)); write(vlq(2L shl 1))        // SourceCopy 2 from +2
            write(vlq(((3L - 1) shl 2) or 3)); write(vlq(0))               // TargetCopy 3 from 0
        }.toByteArray()
        assertArrayEquals(tgt, run(src, withCrc(body, crc(src), crc(tgt)), "a.bps"))
    }

    @Test
    fun bpsWrongRomIsRejected() {
        val src = "ABCDEFGH".toByteArray()
        val tgt = "ABCD".toByteArray()
        val body = ByteArrayOutputStream().apply {
            write("BPS1".toByteArray())
            write(vlq(src.size.toLong())); write(vlq(tgt.size.toLong())); write(vlq(0))
            write(vlq(((4L - 1) shl 2) or 0))
        }.toByteArray()
        try {
            run("XXXXXXXX".toByteArray(), withCrc(body, crc(src), crc(tgt)), "a.bps")
            fail("ожидалась ошибка")
        } catch (e: PatchException) {
            assertEquals(PatchError.WrongRom, e.error)
        }
    }

    @Test
    fun upsForwardAndBackward() {
        val src = "ABCD".toByteArray()
        val tgt = "ABXD".toByteArray()
        val body = ByteArrayOutputStream().apply {
            write("UPS1".toByteArray())
            write(vlq(4)); write(vlq(4))
            write(vlq(2))
            write(byteArrayOf(('C'.code xor 'X'.code).toByte(), 0))
        }.toByteArray()
        val patch = withCrc(body, crc(src), crc(tgt))
        assertArrayEquals(tgt, run(src, patch, "a.ups"))
        assertArrayEquals(src, run(tgt, patch, "a.ups"))
    }

    @Test
    fun ppf3() {
        val rom = ByteArray(8)
        val patch = "PPF30".toByteArray() + byteArrayOf(2) + ByteArray(50) + byteArrayOf(0, 0, 0, 0) +
            byteArrayOf(1, 0, 0, 0, 0, 0, 0, 0, 2, 0x11, 0x22)
        assertArrayEquals(byteArrayOf(0, 0x11, 0x22, 0, 0, 0, 0, 0), run(rom, patch, "a.ppf"))
    }

    @Test
    fun unknownFormatIsRejected() {
        try {
            run(ByteArray(4), "NOPE".toByteArray(), "a.ips")
            fail("ожидалась ошибка")
        } catch (e: PatchException) {
            assertEquals(PatchError.Unsupported, e.error)
        }
    }

    @Test
    fun xdeltaCopyAndAdd() {
        val src = "ABCDEFGH".toByteArray()
        val patch = byteArrayOf(0xD6.toByte(), 0xC3.toByte(), 0xC4.toByte(), 0, 0) +
            byteArrayOf(0x01, 8, 0) +                       // окно с источником: размер 8, позиция 0
            byteArrayOf(11) +                               // длина дельты
            byteArrayOf(7, 0, 3, 2, 1) +                    // длина цели, индикатор, data, inst, addr
            "xyz".toByteArray() + byteArrayOf(20, 4) + byteArrayOf(0) // COPY 4 из 0, потом ADD 3
        assertArrayEquals("ABCDxyz".toByteArray(), run(src, patch, "a.xdelta"))
    }

    @Test
    fun xdeltaRunAndHere() {
        // RUN 5 байт 'Z' (размер 5 в потоке инструкций), затем COPY 4 в режиме HERE: адрес 5 - 5 = 0.
        val body = byteArrayOf(9, 0, 1, 3, 1) + byteArrayOf('Z'.code.toByte()) + byteArrayOf(0, 5, 36) + byteArrayOf(5)
        val full = byteArrayOf(0xD6.toByte(), 0xC3.toByte(), 0xC4.toByte(), 0, 0, 0x00, body.size.toByte()) + body
        assertArrayEquals("ZZZZZZZZZ".toByteArray(), run(ByteArray(0), full, "a.xdelta"))
    }

    @Test
    fun apsSimple() {
        val rom = ByteArray(4)
        val patch = "APS10".toByteArray() + byteArrayOf(0, 0) + ByteArray(50) + le32(4) +
            byteArrayOf(1, 0, 0, 0, 2, 0xAA.toByte(), 0xBB.toByte())
        assertArrayEquals(byteArrayOf(0, 0xAA.toByte(), 0xBB.toByte(), 0), run(rom, patch, "a.aps"))
    }
}
