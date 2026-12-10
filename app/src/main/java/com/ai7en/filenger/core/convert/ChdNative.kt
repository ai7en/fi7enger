package com.ai7en.filenger.core.convert

/** Возвращает false, чтобы отменить операцию. */
fun interface ChdProgress {
    fun onProgress(done: Long, total: Long): Boolean
}

/** Мост к нативному энкодеру CHD v5 (app/src/main/cpp). Все вызовы блокирующие — запускать вне главного потока. */
object ChdNative {
    const val OK = 0
    const val ERR_IO = -1
    const val ERR_ARGS = -2
    const val ERR_MEMORY = -3
    const val ERR_ZLIB = -4
    const val ERR_CANCELLED = -5
    const val ERR_FORMAT = -6

    const val TRACK_AUDIO = 0
    const val TRACK_MODE1_RAW = 1
    const val TRACK_MODE2_RAW = 2

    init {
        System.loadLibrary("filenger_chd")
    }

    /** ISO (размер кратен 2048) → CHD. */
    external fun createDvd(iso: String, chd: String, listener: ChdProgress?): Int

    /** Дорожки по 2352 байта → CD CHD. offsets/counts — в кадрах, count = 0 означает «до конца файла». */
    external fun createCd(
        paths: Array<String>,
        types: IntArray,
        offsets: IntArray,
        counts: IntArray,
        chd: String,
        listener: ChdProgress?,
    ): Int
}
