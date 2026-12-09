package com.ai7en.filenger.core.convert

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.util.Random

class CsoCodecTest {

    private fun roundTrip(size: Int, shift: Int? = null) {
        val dir = java.nio.file.Files.createTempDirectory("cso").toFile()
        try {
            val iso = File(dir, "a.iso")
            // Смесь сжимаемых и случайных (несжимаемых) блоков.
            val data = ByteArray(size)
            val rnd = Random(42)
            for (i in data.indices) {
                data[i] = if ((i / 4096) % 2 == 0) (i % 7).toByte() else rnd.nextInt(256).toByte()
            }
            iso.writeBytes(data)

            val cso = File(dir, "a.cso")
            val back = File(dir, "b.iso")
            CsoCodec.compress(iso, cso, shiftOverride = shift)
            CsoCodec.decompress(cso, back)

            assertEquals(size.toLong(), back.length())
            assertArrayEquals(data, back.readBytes())
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test fun roundTripAlignedSize() = roundTrip(2048 * 100)

    @Test fun roundTripUnalignedSize() = roundTrip(2048 * 37 + 513)

    @Test fun roundTripTiny() = roundTrip(10)

    @Test fun roundTripAligned4() = roundTrip(2048 * 64 + 7, shift = 2)
}
