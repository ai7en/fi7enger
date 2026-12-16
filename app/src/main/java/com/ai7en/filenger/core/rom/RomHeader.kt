package com.ai7en.filenger.core.rom

import java.io.File
import java.io.RandomAccessFile

enum class RomRegion { Japan, Usa, Europe, World, Korea, China, Other }

/** Что удалось прочитать из заголовка образа. Пустые поля у конкретной системы просто отсутствуют. */
class RomInfo(
    val system: String,
    val title: String? = null,
    val code: String? = null,
    val region: RomRegion? = null,
    val version: String? = null,
    val hardware: String? = null,
    /** Размер образа, который заявлен в заголовке (байт), если он там есть. */
    val declaredSize: Long? = null,
    /** Контрольная сумма заголовка сошлась? null — в этом формате её нет. */
    val headerOk: Boolean? = null,
)

/** Чтение заголовков GB/GBC, GBA, NES (iNES), SNES (SMC/SFC) и Mega Drive/Genesis. Ничего не скачивает и не пишет. */
object RomHeader {
    val extensions = setOf("gb", "gbc", "gba", "nes", "smc", "sfc", "gen", "md", "smd")

    fun read(file: File): RomInfo? {
        val ext = file.name.substringAfterLast('.', "").lowercase()
        if (ext !in extensions || !file.isFile) return null
        return runCatching {
            RandomAccessFile(file, "r").use { f ->
                when (ext) {
                    "gb", "gbc" -> gameBoy(f)
                    "gba" -> gba(f)
                    "nes" -> nes(f)
                    "smc", "sfc" -> snes(f, file.length())
                    else -> genesis(f, file.length())
                }
            }
        }.getOrNull()
    }

    private fun RandomAccessFile.bytes(pos: Long, n: Int): ByteArray? {
        if (pos < 0 || pos + n > length()) return null
        seek(pos)
        return ByteArray(n).also { readFully(it) }
    }

    private fun ascii(b: ByteArray, from: Int = 0, to: Int = b.size): String {
        val sb = StringBuilder()
        for (i in from until to) {
            val c = b[i].toInt() and 0xFF
            if (c == 0) break
            sb.append(if (c in 32..126) c.toChar() else '?')
        }
        return sb.toString().trim()
    }

    private fun u8(b: ByteArray, i: Int) = b[i].toInt() and 0xFF
    private fun u16le(b: ByteArray, i: Int) = u8(b, i) or (u8(b, i + 1) shl 8)
    private fun u16be(b: ByteArray, i: Int) = (u8(b, i) shl 8) or u8(b, i + 1)

    // ---------- Game Boy / Game Boy Color ----------
    private fun gameBoy(f: RandomAccessFile): RomInfo? {
        val h = f.bytes(0x100, 0x50) ?: return null
        val cgb = u8(h, 0x43)
        val system = when {
            cgb == 0xC0 -> "Game Boy Color"
            cgb == 0x80 -> "Game Boy / Game Boy Color"
            else -> "Game Boy"
        }
        // В цветных образах последние байты названия заняты кодом производителя и флагом.
        val title = ascii(h, 0x34, if (cgb == 0x80 || cgb == 0xC0) 0x43 else 0x44)
        var sum = 0
        for (i in 0x34..0x4C) sum = (sum - u8(h, i) - 1) and 0xFF
        val type = u8(h, 0x47)
        val size = 32L * 1024 shl u8(h, 0x48).coerceAtMost(8)
        return RomInfo(
            system = system,
            title = title.ifEmpty { null },
            region = if (u8(h, 0x4A) == 0) RomRegion.Japan else RomRegion.World,
            version = "1.${u8(h, 0x4C)}".takeIf { u8(h, 0x4C) != 0 },
            hardware = gbCartridge(type),
            declaredSize = size,
            headerOk = sum == u8(h, 0x4D),
        )
    }

    private fun gbCartridge(t: Int): String = when (t) {
        0x00 -> "ROM"
        0x01 -> "MBC1"
        0x02 -> "MBC1 + RAM"
        0x03 -> "MBC1 + RAM + Battery"
        0x05 -> "MBC2"
        0x06 -> "MBC2 + Battery"
        0x08 -> "ROM + RAM"
        0x09 -> "ROM + RAM + Battery"
        0x0F -> "MBC3 + Timer + Battery"
        0x10 -> "MBC3 + Timer + RAM + Battery"
        0x11 -> "MBC3"
        0x12 -> "MBC3 + RAM"
        0x13 -> "MBC3 + RAM + Battery"
        0x19 -> "MBC5"
        0x1A -> "MBC5 + RAM"
        0x1B -> "MBC5 + RAM + Battery"
        0x1C -> "MBC5 + Rumble"
        0x1D -> "MBC5 + Rumble + RAM"
        0x1E -> "MBC5 + Rumble + RAM + Battery"
        0x20 -> "MBC6"
        0x22 -> "MBC7 + Sensor + Rumble"
        0xFC -> "Pocket Camera"
        0xFD -> "Bandai TAMA5"
        0xFE -> "HuC3"
        0xFF -> "HuC1 + RAM + Battery"
        else -> "0x%02X".format(t)
    }

    // ---------- Game Boy Advance ----------
    private fun gba(f: RandomAccessFile): RomInfo? {
        val h = f.bytes(0, 0xC0) ?: return null
        val code = ascii(h, 0xAC, 0xB0)
        var sum = 0
        for (i in 0xA0..0xBC) sum -= u8(h, i)
        sum = (sum - 0x19) and 0xFF
        val region = when (code.getOrNull(3)) {
            'J' -> RomRegion.Japan
            'E' -> RomRegion.Usa
            'P', 'D', 'F', 'I', 'S', 'H', 'X', 'Y', 'Z' -> RomRegion.Europe
            'K' -> RomRegion.Korea
            'C' -> RomRegion.China
            else -> RomRegion.Other
        }
        return RomInfo(
            system = "Game Boy Advance",
            title = ascii(h, 0xA0, 0xAC).ifEmpty { null },
            code = code.ifEmpty { null },
            region = if (code.length == 4) region else null,
            version = "1.${u8(h, 0xBC)}".takeIf { u8(h, 0xBC) != 0 },
            headerOk = u8(h, 0xB2) == 0x96 && sum == u8(h, 0xBD),
        )
    }

    // ---------- NES (iNES / NES 2.0) ----------
    private fun nes(f: RandomAccessFile): RomInfo? {
        val h = f.bytes(0, 16) ?: return null
        if (!(h[0] == 'N'.code.toByte() && h[1] == 'E'.code.toByte() && h[2] == 'S'.code.toByte() && u8(h, 3) == 0x1A)) return null
        val f6 = u8(h, 6)
        val f7 = u8(h, 7)
        val v2 = (f7 and 0x0C) == 0x08
        val mapper = (f7 and 0xF0) or (f6 shr 4)
        val prg = u8(h, 4).toLong() * 16 * 1024
        val chr = u8(h, 5).toLong() * 8 * 1024
        val trainer = if (f6 and 4 != 0) 512L else 0L
        val flags = buildList {
            add(if (f6 and 1 != 0) "V-mirroring" else "H-mirroring")
            if (f6 and 2 != 0) add("Battery")
            if (f6 and 4 != 0) add("Trainer")
            if (f6 and 8 != 0) add("4-screen")
        }
        val declared = 16 + trainer + prg + chr
        return RomInfo(
            system = if (v2) "NES (NES 2.0)" else "NES (iNES)",
            region = if (!v2 && u8(h, 9) and 1 != 0) RomRegion.Europe else null,
            hardware = "Mapper $mapper · PRG ${prg / 1024} KB · CHR ${chr / 1024} KB · " + flags.joinToString(", "),
            declaredSize = declared,
        )
    }

    // ---------- SNES (SMC/SFC) ----------
    private fun snes(f: RandomAccessFile, length: Long): RomInfo? {
        val copier = if (length % 1024 == 512L) 512L else 0L
        var best: ByteArray? = null
        var bestScore = -1
        for (base in longArrayOf(0x7FC0, 0xFFC0, 0x40FFC0)) {
            val h = f.bytes(copier + base, 32) ?: continue
            var score = 0
            if ((u16le(h, 0x1C) + u16le(h, 0x1E)) and 0xFFFF == 0xFFFF) score += 4
            val map = u8(h, 0x15)
            if (map and 0xE0 == 0x20) score += 2
            val expect = when (base) { 0x7FC0L -> 0; 0xFFC0L -> 1; else -> 5 }
            if (map and 0x0F == expect) score += 2
            if (ascii(h, 0, 21).length >= 3) score += 1
            if (score > bestScore) { bestScore = score; best = h }
        }
        val h = best ?: return null
        val map = u8(h, 0x15)
        val romType = when (map and 0x0F) {
            0 -> "LoROM"
            1 -> "HiROM"
            5 -> "ExHiROM"
            else -> "map 0x%02X".format(map)
        } + if (map and 0x10 != 0) " (FastROM)" else ""
        val country = u8(h, 0x19)
        val region = when (country) {
            0 -> RomRegion.Japan
            1 -> RomRegion.Usa
            2, 3, 4, 5, 6, 7, 8, 9, 0x0A, 0x0B -> RomRegion.Europe
            0x0D -> RomRegion.Korea
            0x0C -> RomRegion.China
            else -> RomRegion.Other
        }
        val ok = (u16le(h, 0x1C) + u16le(h, 0x1E)) and 0xFFFF == 0xFFFF
        return RomInfo(
            system = "Super Nintendo",
            title = ascii(h, 0, 21).ifEmpty { null },
            region = region,
            version = "1.${u8(h, 0x1B)}".takeIf { u8(h, 0x1B) != 0 },
            hardware = romType + if (copier != 0L) " · SMC header" else "",
            declaredSize = 1024L shl u8(h, 0x17).coerceAtMost(14),
            headerOk = ok,
        )
    }

    // ---------- Mega Drive / Genesis ----------
    private fun genesis(f: RandomAccessFile, length: Long): RomInfo? {
        val h = f.bytes(0x100, 0x100) ?: return null
        val console = ascii(h, 0, 16)
        if (!console.startsWith("SEGA")) return null
        val overseas = ascii(h, 0x50, 0x80)
        val domestic = ascii(h, 0x20, 0x50)
        val regionField = ascii(h, 0xF0, 0xF3).uppercase()
        val region = when {
            regionField.contains('J') && (regionField.contains('U') || regionField.contains('E')) -> RomRegion.World
            regionField.contains('U') && regionField.contains('E') -> RomRegion.World
            regionField.contains('J') -> RomRegion.Japan
            regionField.contains('U') -> RomRegion.Usa
            regionField.contains('E') -> RomRegion.Europe
            regionField.isEmpty() -> null
            else -> RomRegion.Other
        }
        val romEnd = (((u8(h, 0xA4).toLong() shl 24) or (u8(h, 0xA5).toLong() shl 16) or (u8(h, 0xA6).toLong() shl 8) or u8(h, 0xA7).toLong())) + 1
        val declaredChecksum = u16be(h, 0x8E)
        // Контрольная сумма Mega Drive — сумма 16-битных слов от 0x200 до конца образа.
        var sum = 0
        f.seek(0x200)
        val buf = ByteArray(1 shl 16)
        var carry = -1
        while (true) {
            val n = f.read(buf)
            if (n < 0) break
            var i = 0
            if (carry >= 0 && n > 0) { sum = (sum + ((carry shl 8) or u8(buf, 0))) and 0xFFFF; i = 1; carry = -1 }
            while (i + 1 < n) { sum = (sum + ((u8(buf, i) shl 8) or u8(buf, i + 1))) and 0xFFFF; i += 2 }
            if (i < n) carry = u8(buf, i)
        }
        return RomInfo(
            system = if (console.contains("32X")) "Sega 32X" else "Mega Drive / Genesis",
            title = overseas.ifEmpty { domestic }.ifEmpty { null },
            code = ascii(h, 0x80, 0x8E).ifEmpty { null },
            region = region,
            declaredSize = romEnd.takeIf { it in 1..(64L shl 20) },
            headerOk = sum == declaredChecksum,
        )
    }
}
