package com.ai7en.filenger.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File

enum class RomConsole(val label: String, val exts: Set<String>) {
    Gb("GB", setOf("gb")),
    Gbc("GBC", setOf("gbc")),
    Gba("GBA", setOf("gba")),
    Nes("NES", setOf("nes")),
    Snes("SNES", setOf("smc", "sfc")),
    Genesis("Genesis", setOf("gen", "md", "smd")),
    ;

    companion object {
        private val byExt = entries.flatMap { c -> c.exts.map { it to c } }.toMap()
        fun of(ext: String): RomConsole? = byExt[ext]
    }
}

data class RomEntry(val path: String, val name: String, val size: Long, val modified: Long, val console: RomConsole)

data class RomLibState(
    val entries: List<RomEntry> = emptyList(),
    val scanning: Boolean = false,
    val dirs: Int = 0,
    /** Когда собран сохранённый список (0 — ещё не сканировали). */
    val scannedAt: Long = 0,
)

/**
 * Находит образы игр по всей внутренней памяти. Результат сохраняется в файл, поэтому при следующем
 * открытии список виден сразу, а фоновое сканирование только обновляет его.
 */
class RomLibrary(private val cacheFile: File) {

    fun readCache(): Pair<Long, List<RomEntry>>? = runCatching {
        val lines = cacheFile.readLines()
        val at = lines.firstOrNull()?.toLongOrNull() ?: return null
        val list = lines.drop(1).mapNotNull { line ->
            val p = line.split('\t')
            if (p.size != 4) return@mapNotNull null
            val name = p[0].substringAfterLast('/')
            val console = RomConsole.of(name.substringAfterLast('.', "").lowercase()) ?: return@mapNotNull null
            RomEntry(p[0], name, p[1].toLongOrNull() ?: 0, p[2].toLongOrNull() ?: 0, console)
        }
        at to list
    }.getOrNull()

    fun writeCache(entries: List<RomEntry>, at: Long) {
        runCatching {
            cacheFile.bufferedWriter().use { w ->
                w.write(at.toString()); w.newLine()
                for (e in entries) {
                    if (e.path.contains('\t') || e.path.contains('\n')) continue
                    w.write("${e.path}\t${e.size}\t${e.modified}\t"); w.newLine()
                }
            }
        }
    }

    suspend fun scan(
        root: File,
        trashRoot: File?,
        isProtected: (String) -> Boolean,
        onProgress: (dirs: Int, found: List<RomEntry>) -> Unit,
    ): List<RomEntry> = withContext(Dispatchers.IO) {
        val ctx = currentCoroutineContext()
        val found = ArrayList<RomEntry>()
        val androidDir = File(root, "Android").path
        val stack = ArrayDeque<File>().apply { add(root) }
        var dirs = 0
        var last = 0L
        while (stack.isNotEmpty()) {
            ctx.ensureActive()
            val dir = stack.removeLast()
            val children = dir.listFiles() ?: continue
            dirs++
            for (c in children) {
                if (c.isDirectory) {
                    if (c.name.startsWith(".") || c.path == androidDir || c.path == trashRoot?.path || isProtected(c.path)) continue
                    stack.add(c)
                } else {
                    val console = RomConsole.of(c.extension.lowercase()) ?: continue
                    found += RomEntry(c.path, c.name, c.length(), c.lastModified(), console)
                }
            }
            val now = System.currentTimeMillis()
            if (now - last > 400) {
                last = now
                onProgress(dirs, found.toList())
            }
        }
        found.sortedBy { it.name.lowercase() }
    }
}
