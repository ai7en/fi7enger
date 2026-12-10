package com.ai7en.filenger.core.fs

import java.io.InputStream
import java.io.OutputStream

data class VFile(
    val path: String,
    val name: String,
    val isDir: Boolean,
    val size: Long,
    val modified: Long,
)

/** Единый интерфейс для локальной памяти, FTP и SMB. */
interface VFileSystem {
    val isLocal: Boolean

    /** true для архивов: просмотр и открытие файлов есть, изменение — нет. */
    val isReadOnly: Boolean get() = false

    suspend fun list(path: String): List<VFile>
    suspend fun open(path: String): InputStream
    suspend fun create(path: String): OutputStream
    suspend fun mkdir(path: String)
    suspend fun delete(file: VFile)
    suspend fun rename(file: VFile, newPath: String)
    fun close()
}

fun parentOf(path: String): String {
    val trimmed = path.trimEnd('/')
    val i = trimmed.lastIndexOf('/')
    return if (i <= 0) "/" else trimmed.substring(0, i)
}

fun joinPath(dir: String, name: String): String =
    if (dir.endsWith("/")) dir + name else "$dir/$name"

enum class FileKind { Folder, Text, Audio, Video, Image, Pdf, Archive, Disc, Other }

private val textExt = setOf(
    "txt", "md", "log", "json", "xml", "yml", "yaml", "ini", "cfg", "conf", "csv",
    "kt", "kts", "java", "py", "js", "ts", "html", "css", "sh", "properties", "gradle", "toml",
)
private val audioExt = setOf("mp3", "flac", "ogg", "opus", "wav", "m4a", "aac")
private val videoExt = setOf("mp4", "mkv", "webm", "avi", "mov", "3gp")
private val imageExt = setOf("png", "jpg", "jpeg", "gif", "webp", "bmp")
private val archiveExt = setOf("zip", "7z", "rar", "tar", "tgz", "gz")
private val discExt = setOf("iso", "cso", "chd", "cue")

fun VFile.extension(): String = name.substringAfterLast('.', "").lowercase()

fun VFile.kind(): FileKind {
    if (isDir) return FileKind.Folder
    val e = extension()
    return when (e) {
        in textExt -> FileKind.Text
        in audioExt -> FileKind.Audio
        in videoExt -> FileKind.Video
        in imageExt -> FileKind.Image
        "pdf" -> FileKind.Pdf
        in archiveExt -> FileKind.Archive
        in discExt -> FileKind.Disc
        else -> FileKind.Other
    }
}
