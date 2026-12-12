package com.ai7en.filenger.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import java.io.IOException
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** Подбор цветовой гаммы по картинке: k-means по уменьшенной копии, без внешних библиотек. */
object ImagePalette {
    /** Декодирует картинку в небольшой размер (экономит память на больших фото). */
    fun decode(context: Context, uri: Uri, maxSide: Int = 96): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("Cannot read image")
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            ?: throw IOException("Cannot read image")
    }

    /** Возвращает до [k] цветов (ARGB), самые массовые идут первыми. */
    fun extract(bitmap: Bitmap, k: Int = 8): List<Int> {
        val w = bitmap.width
        val h = bitmap.height
        val px = IntArray(w * h)
        bitmap.getPixels(px, 0, w, 0, 0, w, h)
        val step = max(1, px.size / 4000)
        val pts = ArrayList<FloatArray>()
        var i = 0
        while (i < px.size) {
            val c = px[i]
            if ((c ushr 24) > 200) pts += floatArrayOf(((c shr 16) and 0xFF).toFloat(), ((c shr 8) and 0xFF).toFloat(), (c and 0xFF).toFloat())
            i += step
        }
        if (pts.isEmpty()) throw IOException("Empty image")
        val kk = min(k, pts.size)
        // Начальные центры: первый — средний цвет, дальше берём самую далёкую от выбранных точку.
        val centers = ArrayList<FloatArray>()
        centers += pts[pts.size / 2].copyOf()
        while (centers.size < kk) {
            val far = pts.maxByOrNull { p -> centers.minOf { dist(p, it) } }!!
            centers += far.copyOf()
        }
        val owner = IntArray(pts.size)
        repeat(10) {
            for (n in pts.indices) owner[n] = centers.indices.minByOrNull { dist(pts[n], centers[it]) }!!
            for (c in centers.indices) {
                var cnt = 0
                val sum = FloatArray(3)
                for (n in pts.indices) if (owner[n] == c) {
                    cnt++
                    for (d in 0..2) sum[d] += pts[n][d]
                }
                if (cnt > 0) for (d in 0..2) centers[c][d] = sum[d] / cnt
            }
        }
        val counts = IntArray(centers.size)
        owner.forEach { counts[it]++ }
        return centers.indices
            .filter { counts[it] > 0 }
            .sortedByDescending { counts[it] }
            .map { c -> (0xFF shl 24) or (centers[c][0].toInt() shl 16) or (centers[c][1].toInt() shl 8) or centers[c][2].toInt() }
    }

    private fun dist(a: FloatArray, b: FloatArray): Float {
        val x = a[0] - b[0]
        val y = a[1] - b[1]
        val z = a[2] - b[2]
        return x * x + y * y + z * z
    }

    /** Из найденных цветов выбирает четыре для гаммы: два самых ярких разных оттенка и два самых массовых. */
    fun pickFour(colors: List<Int>): List<Int> {
        if (colors.size <= 4) return colors
        val hsv = colors.map { c -> FloatArray(3).also { android.graphics.Color.colorToHSV(c, it) } }
        val order = colors.indices.sortedByDescending { hsv[it][1] * hsv[it][2] }
        val picked = ArrayList<Int>()
        for (idx in order) {
            if (picked.size == 2) break
            if (picked.none { hueGap(hsv[it][0], hsv[idx][0]) < 30f } && hsv[idx][2] > 0.25f) picked += idx
        }
        for (idx in colors.indices) if (picked.size < 4 && idx !in picked) picked += idx
        return picked.map { colors[it] }
    }

    private fun hueGap(a: Float, b: Float): Float {
        val d = abs(a - b)
        return min(d, 360f - d)
    }
}

private fun hsv(h: Float, s: Float, v: Float) = Color(android.graphics.Color.HSVToColor(floatArrayOf(h, s.coerceIn(0f, 1f), v.coerceIn(0f, 1f))))

private fun contrast(a: Color, b: Color): Float {
    val l1 = a.luminance() + 0.05f
    val l2 = b.luminance() + 0.05f
    return max(l1, l2) / min(l1, l2)
}

private fun hsvOf(c: Int) = FloatArray(3).also { android.graphics.Color.colorToHSV(c, it) }

/** Строит гамму приложения из найденных цветов: акценты проверены на контраст с фоном обеих тем. */
fun paletteFromColors(colors: List<Int>): PaletteSpec {
    val four = if (colors.size >= 4) colors.take(4) else (colors + List(4 - colors.size) { colors.firstOrNull() ?: 0xFF4C6FFF.toInt() })
    val p = hsvOf(four[0])
    val s = hsvOf(four[1])
    val bgDark = hsv(p[0], 0.45f, 0.09f)
    val bgLight = hsv(p[0], 0.07f, 0.98f)
    val primaryDark = hsv(p[0], p[1].coerceIn(0.35f, 0.85f), 0.96f)
    val secondaryDark = hsv(s[0], s[1].coerceIn(0.35f, 0.85f), 0.96f)
    fun darkenFor(bg: Color, h: Float, sat: Float): Color {
        var v = 0.75f
        var c = hsv(h, sat.coerceIn(0.5f, 0.95f), v)
        while (contrast(c, bg) < 4.5f && v > 0.2f) {
            v -= 0.05f
            c = hsv(h, sat.coerceIn(0.5f, 0.95f), v)
        }
        return c
    }
    fun blobDark(c: Int): Color { val h = hsvOf(c); return hsv(h[0], max(h[1], 0.5f), max(h[2], 0.6f)) }
    fun blobLight(c: Int): Color = androidx.compose.ui.graphics.lerp(Color(c), Color.White, 0.45f)
    return PaletteSpec(
        primaryDark = primaryDark,
        primaryLight = darkenFor(bgLight, p[0], p[1]),
        secondaryDark = secondaryDark,
        secondaryLight = darkenFor(bgLight, s[0], s[1]),
        blobsDark = four.take(3).map(::blobDark),
        blobsLight = four.take(3).map(::blobLight),
        bgDark = bgDark,
        bgLight = bgLight,
    )
}
