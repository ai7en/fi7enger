package com.ai7en.filenger.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File

enum class CleanupKind { Junk, Empty, Apk, OldDownloads, Large }

data class CleanupItem(val path: String, val name: String, val size: Long, val isDir: Boolean)

/**
 * Ищет на внутренней памяти то, что обычно можно убрать: временные файлы, пустые папки,
 * установщики APK, старые загрузки и крупные файлы. Ничего не удаляет: решает пользователь.
 */
class CleanupScanner {
    private val junkExt = setOf("tmp", "temp", "bak", "crdownload", "part", "partial", "chk", "old", "dmp")
    private val standardDirs = setOf(
        "DCIM", "Download", "Pictures", "Music", "Movies", "Documents", "Alarms", "Notifications",
        "Ringtones", "Podcasts", "Audiobooks", "Recordings", "Screenshots",
    )

    suspend fun scan(
        root: File,
        trashRoot: File?,
        skipDirs: Set<String>,
        onCount: (Int) -> Unit,
    ): Map<CleanupKind, List<CleanupItem>> = withContext(Dispatchers.IO) {
        val junk = ArrayList<CleanupItem>()
        val apk = ArrayList<CleanupItem>()
        val old = ArrayList<CleanupItem>()
        val large = ArrayList<CleanupItem>()
        val emptyDirs = HashSet<String>()
        val now = System.currentTimeMillis()
        val download = File(root, "Download").path
        val androidDir = File(root, "Android").path
        var seen = 0

        fun skip(d: File) = d.path == androidDir || d.path == trashRoot?.path ||
            skipDirs.any { d.path == it || d.path.startsWith("$it/") }

        fun dirSize(d: File): Long = d.listFiles()?.sumOf { if (it.isDirectory) dirSize(it) else it.length() } ?: 0L

        suspend fun walk(dir: File): Boolean {
            val children = dir.listFiles() ?: return false
            var onlyEmpty = true
            for (c in children) {
                currentCoroutineContext().ensureActive()
                if (c.isDirectory) {
                    if (c.name == ".thumbnails") {
                        junk += CleanupItem(c.path, c.name, dirSize(c), true)
                        onlyEmpty = false
                        continue
                    }
                    if (c.name.startsWith(".") || skip(c)) { onlyEmpty = false; continue }
                    if (walk(c)) emptyDirs += c.path else onlyEmpty = false
                } else {
                    onlyEmpty = false
                    if (++seen % 500 == 0) onCount(seen)
                    val ext = c.name.substringAfterLast('.', "").lowercase()
                    val size = c.length()
                    val item = CleanupItem(c.path, c.name, size, false)
                    when {
                        ext == "apk" -> apk += item
                        ext in junkExt -> junk += item
                        size >= LARGE -> large += item
                        c.path.startsWith("$download/") && size > 0 && now - c.lastModified() > OLD_MS -> old += item
                    }
                }
            }
            return onlyEmpty
        }
        walk(root)
        onCount(seen)

        val reportable = emptyDirs.filter { File(it).let { f -> !(f.parent == root.path && f.name in standardDirs) } }.toSet()
        val empty = reportable
            .filter { File(it).parent !in reportable }
            .map { CleanupItem(it, File(it).name, 0L, true) }

        fun top(l: List<CleanupItem>, n: Int) = l.sortedByDescending { it.size }.take(n)
        mapOf(
            CleanupKind.Junk to top(junk, 200),
            CleanupKind.Empty to empty.sortedBy { it.path }.take(200),
            CleanupKind.Apk to top(apk, 200),
            CleanupKind.OldDownloads to top(old, 200),
            CleanupKind.Large to top(large, 30),
        ).filterValues { it.isNotEmpty() }
    }

    private companion object {
        const val LARGE = 200L * 1024 * 1024
        const val OLD_MS = 90L * 24 * 3600 * 1000
    }
}
