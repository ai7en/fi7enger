package com.ai7en.filenger.data

import android.content.Context
import com.ai7en.filenger.R
import com.ai7en.filenger.core.fs.VFile
import com.ai7en.filenger.core.fs.VFileSystem
import com.ai7en.filenger.core.fs.joinPath
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

enum class DiffKind { OnlyLeft, OnlyRight, Different }

/** [rel] — путь относительно сравниваемых папок. Одинаковые файлы в список не попадают. */
data class DiffEntry(val rel: String, val kind: DiffKind, val left: VFile?, val right: VFile?)

data class DiffResult(val entries: List<DiffEntry>, val same: Int, val truncated: Boolean)

private const val DIFF_LIMIT = 5000

/** Сравнение двух папок (в том числе на разных носителях и по FTP/SMB) и односторонняя синхронизация. */
@Singleton
class FolderCompare @Inject constructor(
    private val tasks: TaskManager,
    @ApplicationContext private val context: Context,
) {
    suspend fun compare(lfs: VFileSystem, lpath: String, rfs: VFileSystem, rpath: String): DiffResult {
        val out = ArrayList<DiffEntry>()
        var same = 0
        var truncated = false
        val ctx = currentCoroutineContext()

        suspend fun walk(l: String, r: String, rel: String) {
            ctx.ensureActive()
            val left = lfs.list(l).associateBy { it.name }
            val right = rfs.list(r).associateBy { it.name }
            for (name in (left.keys + right.keys).sortedBy { it.lowercase() }) {
                if (out.size >= DIFF_LIMIT) { truncated = true; return }
                val a = left[name]
                val b = right[name]
                val relPath = if (rel.isEmpty()) name else "$rel/$name"
                when {
                    b == null -> out += DiffEntry(relPath, DiffKind.OnlyLeft, a, null)
                    a == null -> out += DiffEntry(relPath, DiffKind.OnlyRight, null, b)
                    a.isDir && b.isDir -> walk(a.path, b.path, relPath)
                    a.isDir != b.isDir -> out += DiffEntry(relPath, DiffKind.Different, a, b)
                    // У FTP время округлено до минут, поэтому допуск 2 минуты.
                    a.size != b.size || (a.modified > 0 && b.modified > 0 && abs(a.modified - b.modified) > 120_000) ->
                        out += DiffEntry(relPath, DiffKind.Different, a, b)
                    else -> same++
                }
            }
        }
        walk(lpath, rpath, "")
        return DiffResult(out, same, truncated)
    }

    /** Копирует «только слева» и «отличается» слева направо в фоновой задаче. Лишнее справа не удаляется. */
    fun sync(lfs: VFileSystem, rfs: VFileSystem, rpath: String, entries: List<DiffEntry>) {
        if (entries.none { it.kind != DiffKind.OnlyRight && it.left != null }) return
        tasks.submit(context.getString(R.string.task_sync)) {
            copyDiffs(lfs, rfs, rpath, entries, { detail(it) }, { progress(it) })
        }
    }

    /** Само копирование; возвращает число скопированных элементов верхнего уровня. Используется и фоновой синхронизацией. */
    suspend fun copyDiffs(
        lfs: VFileSystem,
        rfs: VFileSystem,
        rpath: String,
        entries: List<DiffEntry>,
        onDetail: (String) -> Unit,
        onProgress: (Float) -> Unit,
    ): Int {
        val todo = entries.filter { it.kind != DiffKind.OnlyRight && it.left != null }
        if (todo.isEmpty()) return 0
        val ctx = currentCoroutineContext()
        var done = 0

        suspend fun copyFile(f: VFile, target: String) {
            onDetail(f.name)
            lfs.open(f.path).use { i ->
                rfs.create(target).use { o ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        ctx.ensureActive()
                        val n = i.read(buf)
                        if (n < 0) break
                        o.write(buf, 0, n)
                    }
                }
            }
        }

        suspend fun copyTree(f: VFile, target: String) {
            ctx.ensureActive()
            if (f.isDir) {
                rfs.mkdir(target)
                for (c in lfs.list(f.path)) copyTree(c, joinPath(target, c.name))
            } else copyFile(f, target)
        }

        for (e in todo) {
            val f = e.left!!
            val target = joinPath(rpath, e.rel)
            val old = e.right
            // Файл поверх файла просто перезаписывается; удаляем только при смене типа (папка ↔ файл).
            if (old != null && old.isDir != f.isDir) rfs.delete(old)
            copyTree(f, target)
            done++
            onProgress(done.toFloat() / todo.size)
        }
        return done
    }
}
