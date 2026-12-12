package com.ai7en.filenger.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.media.ThumbnailUtils
import android.os.Build
import android.util.Size
import android.webkit.MimeTypeMap
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.fetch.DrawableResult
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.key.Keyer
import coil.request.Options
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.Path.Companion.toOkioPath
import java.io.File
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/** Модель для Coil: миниатюра локального изображения или видео, которая хранится на диске. */
data class ThumbRequest(val file: File, val modified: Long)

/**
 * Дисковый кеш миниатюр (WebP, до 320 px по длинной стороне). Повторное открытие папки с фото и видео
 * читает готовые маленькие файлы, а не декодирует оригиналы заново. Кеш можно очистить в настройках.
 */
@Singleton
class ThumbnailCache @Inject constructor(@ApplicationContext private val context: Context) {
    private val dir = File(context.cacheDir, "thumbs").apply { mkdirs() }

    private fun fileFor(req: ThumbRequest): File {
        val raw = "${req.file.path}|${req.modified}|${req.file.length()}"
        val hash = MessageDigest.getInstance("SHA-1").digest(raw.toByteArray()).joinToString("") { "%02x".format(it) }
        return File(dir, "$hash.webp")
    }

    /** Миниатюра из кеша или свежесозданная; null, если создать не удалось (тогда загрузка идёт обычным путём). */
    suspend fun get(req: ThumbRequest): File? = withContext(Dispatchers.IO) {
        val cached = fileFor(req)
        if (cached.exists() && cached.length() > 0) {
            cached.setLastModified(System.currentTimeMillis())
            return@withContext cached
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@withContext null
        val bmp = runCatching {
            val ext = req.file.extension.lowercase()
            val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext).orEmpty()
            if (mime.startsWith("video/")) ThumbnailUtils.createVideoThumbnail(req.file, Size(MAX, MAX), null)
            else ThumbnailUtils.createImageThumbnail(req.file, Size(MAX, MAX), null)
        }.getOrNull() ?: return@withContext null
        val tmp = File(dir, cached.name + ".tmp")
        val ok = runCatching {
            tmp.outputStream().use { bmp.compress(Bitmap.CompressFormat.WEBP_LOSSY, 82, it) } && tmp.renameTo(cached)
        }.getOrDefault(false)
        if (!ok) tmp.delete()
        trimIfNeeded()
        if (ok) cached else null
    }

    private var writes = 0
    private fun trimIfNeeded() {
        if (++writes % 40 != 0) return
        val files = dir.listFiles()?.sortedBy { it.lastModified() } ?: return
        var total = files.sumOf { it.length() }
        for (f in files) {
            if (total <= LIMIT) break
            total -= f.length()
            f.delete()
        }
    }

    suspend fun size(): Long = withContext(Dispatchers.IO) { dir.listFiles()?.sumOf { it.length() } ?: 0L }

    suspend fun clear() = withContext(Dispatchers.IO) { dir.listFiles()?.forEach { it.delete() } }

    private companion object {
        const val MAX = 320
        const val LIMIT = 256L * 1024 * 1024
    }
}

class ThumbKeyer : Keyer<ThumbRequest> {
    override fun key(data: ThumbRequest, options: Options) = "thumb:${data.file.path}:${data.modified}"
}

class ThumbFetcher(
    private val data: ThumbRequest,
    private val options: Options,
    private val cache: ThumbnailCache,
) : Fetcher {
    override suspend fun fetch(): FetchResult {
        val thumb = cache.get(data)
        if (thumb != null) {
            val bmp = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(thumb.path) }
            if (bmp != null) return DrawableResult(BitmapDrawable(options.context.resources, bmp), isSampled = true, dataSource = DataSource.DISK)
        }
        // Запасной путь: обычная загрузка оригинала (Android 8–9 или файл, из которого не вышла миниатюра).
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(data.file.extension.lowercase())
        return SourceResult(ImageSource(data.file.toOkioPath(), options.context), mime, DataSource.DISK)
    }

    class Factory(private val cache: ThumbnailCache) : Fetcher.Factory<ThumbRequest> {
        override fun create(data: ThumbRequest, options: Options, imageLoader: coil.ImageLoader): Fetcher =
            ThumbFetcher(data, options, cache)
    }
}
