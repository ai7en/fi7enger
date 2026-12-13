package com.ai7en.filenger.core.fs

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.FilterInputStream
import java.io.FilterOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

/** WebDAV (Nextcloud, ownCloud, Яндекс.Диск, обычные серверы): адрес — полный URL корня. */
class WebDavFs(
    url: String,
    private val user: String,
    private val password: String,
) : VFileSystem {
    override val isLocal = false

    private val base: String = (if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url").trimEnd('/')
    private val basePath: String = URI(base).rawPath.orEmpty().trimEnd('/')
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private fun urlOf(path: String): String {
        val encoded = path.split('/').filter { it.isNotEmpty() }.joinToString("/") {
            URLEncoder.encode(it, "UTF-8").replace("+", "%20")
        }
        return if (encoded.isEmpty()) "$base/" else "$base/$encoded"
    }

    private fun request(path: String): Request.Builder {
        val b = Request.Builder().url(urlOf(path))
        if (user.isNotBlank()) b.header("Authorization", Credentials.basic(user, password, Charsets.UTF_8))
        return b
    }

    private fun check(r: Response, what: String): Response {
        if (!r.isSuccessful && r.code != 207) {
            val code = r.code
            r.close()
            throw IOException("WebDAV $what: HTTP $code")
        }
        return r
    }

    suspend fun connect() = withContext(Dispatchers.IO) { propfind("/", 0); Unit }

    private fun propfind(path: String, depth: Int): List<VFile> {
        val body = """<?xml version="1.0" encoding="utf-8"?><d:propfind xmlns:d="DAV:"><d:prop><d:resourcetype/><d:getcontentlength/><d:getlastmodified/></d:prop></d:propfind>"""
        val req = request(path)
            .method("PROPFIND", body.toRequestBody("application/xml".toMediaType()))
            .header("Depth", depth.toString())
            .build()
        check(http.newCall(req).execute(), "PROPFIND").use { r ->
            return parse(r.body?.byteStream() ?: throw IOException("Empty response"))
        }
    }

    private fun parse(input: InputStream): List<VFile> {
        val parser = XmlPullParserFactory.newInstance().newPullParser()
        parser.setInput(input, null)
        val out = ArrayList<VFile>()
        var href = ""
        var isDir = false
        var size = 0L
        var modified = 0L
        var inResponse = false
        var text = ""
        val fmt = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US)
        var ev = parser.eventType
        while (ev != XmlPullParser.END_DOCUMENT) {
            when (ev) {
                XmlPullParser.START_TAG -> {
                    val n = parser.name.substringAfter(':')
                    when (n) {
                        "response" -> { inResponse = true; href = ""; isDir = false; size = 0; modified = 0 }
                        "collection" -> isDir = true
                    }
                    text = ""
                }
                XmlPullParser.TEXT -> text += parser.text
                XmlPullParser.END_TAG -> {
                    when (parser.name.substringAfter(':')) {
                        "href" -> if (inResponse) href = text.trim()
                        "getcontentlength" -> size = text.trim().toLongOrNull() ?: 0L
                        "getlastmodified" -> modified = runCatching { fmt.parse(text.trim())?.time }.getOrNull() ?: 0L
                        "response" -> {
                            inResponse = false
                            val rel = relative(href)
                            out.add(VFile(rel, rel.trimEnd('/').substringAfterLast('/'), isDir, size, modified))
                        }
                    }
                    text = ""
                }
            }
            ev = parser.next()
        }
        return out
    }

    /** Путь внутри корня: убираем адрес сервера и путь базового URL, раскодируем %-последовательности. */
    private fun relative(href: String): String {
        val raw = if (href.startsWith("http")) URI(href).rawPath.orEmpty() else href
        val cut = if (basePath.isNotEmpty() && raw.startsWith(basePath)) raw.substring(basePath.length) else raw
        val decoded = URLDecoder.decode(cut.replace("+", "%2B"), "UTF-8")
        val p = "/" + decoded.trim('/')
        return p
    }

    override suspend fun list(path: String): List<VFile> = withContext(Dispatchers.IO) {
        val self = "/" + path.trim('/')
        propfind(path, 1)
            .filter { it.path.trimEnd('/').ifEmpty { "/" } != self.trimEnd('/').ifEmpty { "/" } }
            .map { it.copy(path = joinPath(path, it.name)) }
    }

    override suspend fun open(path: String): InputStream = withContext(Dispatchers.IO) {
        val r = check(http.newCall(request(path).get().build()).execute(), "GET")
        val body = r.body ?: throw IOException("Empty response")
        object : FilterInputStream(body.byteStream()) {
            override fun close() { super.close(); r.close() }
        }
    }

    /** Запись идёт во временный файл и уходит на сервер одним PUT при закрытии потока. */
    override suspend fun create(path: String): OutputStream = withContext(Dispatchers.IO) {
        val tmp = File.createTempFile("webdav", ".upload")
        object : FilterOutputStream(tmp.outputStream().buffered()) {
            override fun write(b: ByteArray, off: Int, len: Int) = out.write(b, off, len)
            override fun close() {
                try {
                    super.close()
                    val body: RequestBody = tmp.asRequestBody("application/octet-stream".toMediaType())
                    check(http.newCall(request(path).put(body).build()).execute(), "PUT").close()
                } finally {
                    tmp.delete()
                }
            }
        }
    }

    override suspend fun mkdir(path: String) = withContext(Dispatchers.IO) {
        check(http.newCall(request(path).method("MKCOL", null).build()).execute(), "MKCOL").close()
    }

    override suspend fun delete(file: VFile) = withContext(Dispatchers.IO) {
        check(http.newCall(request(file.path).delete().build()).execute(), "DELETE").close()
    }

    override suspend fun rename(file: VFile, newPath: String) = withContext(Dispatchers.IO) {
        val req = request(file.path)
            .method("MOVE", null)
            .header("Destination", urlOf(newPath))
            .header("Overwrite", "F")
            .build()
        check(http.newCall(req).execute(), "MOVE").close()
    }

    override fun close() {
        http.dispatcher.executorService.shutdown()
        http.connectionPool.evictAll()
    }
}
