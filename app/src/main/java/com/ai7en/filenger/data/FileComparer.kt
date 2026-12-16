package com.ai7en.filenger.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.util.zip.CRC32
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class LineDiffKind { Same, Added, Removed, Skipped }

/** Для [LineDiffKind.Skipped] в [text] лежит число свёрнутых одинаковых строк. */
data class DiffLine(val kind: LineDiffKind, val text: String)

class FileCompareResult(
    val sizeA: Long,
    val sizeB: Long,
    val identical: Boolean,
    /** Смещение первого отличающегося байта, -1 если различий нет. */
    val firstDiff: Long,
    val differingBytes: Long,
    val crcA: String,
    val crcB: String,
    val diff: List<DiffLine>?,
    val diffTruncated: Boolean,
)

object FileComparer {
    private const val TEXT_LIMIT = 1L shl 20
    private const val LCS_LIMIT = 4_000_000L
    private const val OUT_LIMIT = 600

    suspend fun compare(a: File, b: File, onProgress: (Float) -> Unit): FileCompareResult = withContext(Dispatchers.IO) {
        val ctx = currentCoroutineContext()
        val crcA = CRC32()
        val crcB = CRC32()
        var first = -1L
        var differing = 0L
        var pos = 0L
        val total = max(a.length(), b.length()).coerceAtLeast(1)
        val ba = ByteArray(256 * 1024)
        val bb = ByteArray(256 * 1024)
        a.inputStream().use { ia ->
            b.inputStream().use { ib ->
                while (true) {
                    ctx.ensureActive()
                    val na = fill(ia, ba)
                    val nb = fill(ib, bb)
                    if (na == 0 && nb == 0) break
                    crcA.update(ba, 0, na)
                    crcB.update(bb, 0, nb)
                    val m = min(na, nb)
                    for (k in 0 until m) if (ba[k] != bb[k]) {
                        if (first < 0) first = pos + k
                        differing++
                    }
                    if (na != nb) {
                        if (first < 0) first = pos + m
                        differing += abs(na - nb)
                    }
                    pos += max(na, nb)
                    onProgress((pos.toFloat() / total).coerceAtMost(1f))
                }
            }
        }
        val identical = first < 0
        var diff: List<DiffLine>? = null
        var truncated = false
        if (!identical && a.length() <= TEXT_LIMIT && b.length() <= TEXT_LIMIT && looksText(a) && looksText(b)) {
            val r = lineDiff(a.readLines(), b.readLines())
            diff = r?.first
            truncated = r?.second ?: false
        }
        FileCompareResult(a.length(), b.length(), identical, first, differing, "%08x".format(crcA.value), "%08x".format(crcB.value), diff, truncated)
    }

    private fun fill(i: InputStream, buf: ByteArray): Int {
        var n = 0
        while (n < buf.size) {
            val r = i.read(buf, n, buf.size - n)
            if (r < 0) break
            n += r
        }
        return n
    }

    private fun looksText(f: File): Boolean = f.inputStream().use { i ->
        val head = ByteArray(8192)
        val n = fill(i, head)
        (0 until n).none { head[it].toInt() == 0 }
    }

    /** Построчная разница с двумя строками контекста; null, если файлы слишком разные для точного сравнения. */
    private fun lineDiff(a: List<String>, b: List<String>): Pair<List<DiffLine>, Boolean>? {
        var start = 0
        while (start < a.size && start < b.size && a[start] == b[start]) start++
        var endA = a.size
        var endB = b.size
        while (endA > start && endB > start && a[endA - 1] == b[endB - 1]) { endA--; endB-- }
        val ma = a.subList(start, endA)
        val mb = b.subList(start, endB)
        if (ma.size.toLong() * mb.size > LCS_LIMIT) return null
        val n = ma.size
        val m = mb.size
        val t = Array(n + 1) { IntArray(m + 1) }
        for (i in n - 1 downTo 0) for (j in m - 1 downTo 0) {
            t[i][j] = if (ma[i] == mb[j]) t[i + 1][j + 1] + 1 else max(t[i + 1][j], t[i][j + 1])
        }
        val ops = ArrayList<DiffLine>()
        for (i in 0 until start) ops += DiffLine(LineDiffKind.Same, a[i])
        var i = 0
        var j = 0
        while (i < n && j < m) {
            when {
                ma[i] == mb[j] -> { ops += DiffLine(LineDiffKind.Same, ma[i]); i++; j++ }
                t[i + 1][j] >= t[i][j + 1] -> { ops += DiffLine(LineDiffKind.Removed, ma[i]); i++ }
                else -> { ops += DiffLine(LineDiffKind.Added, mb[j]); j++ }
            }
        }
        while (i < n) { ops += DiffLine(LineDiffKind.Removed, ma[i]); i++ }
        while (j < m) { ops += DiffLine(LineDiffKind.Added, mb[j]); j++ }
        for (k in endA until a.size) ops += DiffLine(LineDiffKind.Same, a[k])

        // Оставляем изменения и по две строки вокруг; остальное сворачиваем.
        val keep = BooleanArray(ops.size)
        for (k in ops.indices) if (ops[k].kind != LineDiffKind.Same) {
            for (d in -2..2) ops.getOrNull(k + d)?.let { keep[k + d] = true }
        }
        val out = ArrayList<DiffLine>()
        var skipped = 0
        for (k in ops.indices) {
            if (keep[k]) {
                if (skipped > 0) { out += DiffLine(LineDiffKind.Skipped, skipped.toString()); skipped = 0 }
                out += ops[k]
            } else skipped++
            if (out.size >= OUT_LIMIT) return out to true
        }
        if (skipped > 0) out += DiffLine(LineDiffKind.Skipped, skipped.toString())
        return out to false
    }
}
