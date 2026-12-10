package com.ai7en.filenger.core.convert

/** Дорожка из CUE: файл, тип, с какого кадра файла начинается и сколько кадров занимает. */
data class CueTrack(val fileName: String, val type: Int, val offsetFrames: Int, val frameCount: Int)

class CueException(message: String) : Exception(message)

/**
 * Разбор CUE для сырых образов (секторы по 2352 байта): MODE1/2352, MODE2/2352, AUDIO.
 * Пре-гэп (INDEX 00), если он лежит в файле, остаётся в данных своей дорожки — ни один сектор не теряется.
 */
object CueSheet {
    private val fileRe = Regex("""^FILE\s+(?:"(.*)"|(\S+))\s+\S+\s*$""", RegexOption.IGNORE_CASE)
    private val trackRe = Regex("""^TRACK\s+(\d+)\s+(\S+)\s*$""", RegexOption.IGNORE_CASE)
    private val indexRe = Regex("""^INDEX\s+(\d+)\s+(\d+):(\d+):(\d+)\s*$""", RegexOption.IGNORE_CASE)

    private class Raw(val file: String, val type: Int, var index0: Int? = null, var index1: Int? = null)

    /** [framesOf] — число кадров по 2352 байта в файле (исключение, если файла нет). */
    fun parse(text: String, framesOf: (String) -> Int): List<CueTrack> {
        val raws = mutableListOf<Raw>()
        var file: String? = null
        for (line in text.lineSequence()) {
            val l = line.trim().removePrefix("\uFEFF")
            if (l.isEmpty()) continue
            fileRe.matchEntire(l)?.let { m ->
                file = m.groupValues[1].ifEmpty { m.groupValues[2] }
                return@let
            }
            trackRe.matchEntire(l)?.let { m ->
                val f = file ?: throw CueException("TRACK before FILE")
                val type = when (m.groupValues[2].uppercase()) {
                    "AUDIO" -> ChdNative.TRACK_AUDIO
                    "MODE1/2352" -> ChdNative.TRACK_MODE1_RAW
                    "MODE2/2352" -> ChdNative.TRACK_MODE2_RAW
                    else -> throw CueException("Unsupported track mode: ${m.groupValues[2]}")
                }
                raws += Raw(f, type)
                return@let
            }
            indexRe.matchEntire(l)?.let { m ->
                val cur = raws.lastOrNull() ?: throw CueException("INDEX before TRACK")
                val frames = (m.groupValues[2].toInt() * 60 + m.groupValues[3].toInt()) * 75 + m.groupValues[4].toInt()
                when (m.groupValues[1].toInt()) {
                    0 -> cur.index0 = frames
                    1 -> cur.index1 = frames
                }
            }
        }
        if (raws.isEmpty()) throw CueException("No tracks")

        val result = mutableListOf<CueTrack>()
        for ((i, r) in raws.withIndex()) {
            val total = framesOf(r.file)
            val prevSame = raws.getOrNull(i - 1)?.takeIf { it.file == r.file }
            val nextSame = raws.getOrNull(i + 1)?.takeIf { it.file == r.file }
            val start = if (prevSame == null) 0 else (r.index0 ?: r.index1 ?: throw CueException("No INDEX for track ${i + 1}"))
            val end = if (nextSame == null) total else (nextSame.index0 ?: nextSame.index1 ?: throw CueException("No INDEX for track ${i + 2}"))
            if (start < 0 || end > total || end <= start) throw CueException("Track ${i + 1} is outside of ${r.file}")
            result += CueTrack(r.file, r.type, start, end - start)
        }
        return result
    }
}
