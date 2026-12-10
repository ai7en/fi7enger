package com.ai7en.filenger.core.convert

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CueSheetTest {

    @Test
    fun singleBinWithPregap() {
        val cue = """
            FILE "game.bin" BINARY
              TRACK 01 MODE2/2352
                INDEX 01 00:00:00
              TRACK 02 AUDIO
                INDEX 00 00:10:00
                INDEX 01 00:12:00
              TRACK 03 AUDIO
                INDEX 01 00:20:00
        """.trimIndent()
        val t = CueSheet.parse(cue) { 3000 }
        assertEquals(
            listOf(
                CueTrack("game.bin", ChdNative.TRACK_MODE2_RAW, 0, 750),
                CueTrack("game.bin", ChdNative.TRACK_AUDIO, 750, 750),
                CueTrack("game.bin", ChdNative.TRACK_AUDIO, 1500, 1500),
            ),
            t,
        )
    }

    @Test
    fun separateFiles() {
        val cue = """
            FILE "a.bin" BINARY
              TRACK 01 MODE1/2352
                INDEX 01 00:00:00
            FILE b.bin BINARY
              TRACK 02 AUDIO
                INDEX 00 00:00:00
                INDEX 01 00:02:00
        """.trimIndent()
        val t = CueSheet.parse(cue) { if (it == "a.bin") 100 else 400 }
        assertEquals(CueTrack("a.bin", ChdNative.TRACK_MODE1_RAW, 0, 100), t[0])
        assertEquals(CueTrack("b.bin", ChdNative.TRACK_AUDIO, 0, 400), t[1])
    }

    @Test
    fun cookedModeRejected() {
        val cue = "FILE \"a.bin\" BINARY\nTRACK 01 MODE1/2048\nINDEX 01 00:00:00"
        assertThrows(CueException::class.java) { CueSheet.parse(cue) { 10 } }
    }
}
