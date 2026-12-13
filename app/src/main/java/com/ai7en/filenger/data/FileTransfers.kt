package com.ai7en.filenger.data

import android.content.Context
import com.ai7en.filenger.R
import com.ai7en.filenger.core.fs.VFile
import com.ai7en.filenger.core.fs.VFileSystem
import com.ai7en.filenger.core.fs.joinPath
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class Clip(val fs: VFileSystem, val files: List<VFile>, val move: Boolean)

/** Буфер обмена файлов и вставка между любыми вкладками (локальная память, FTP, SMB, архивы). */
@Singleton
class FileTransfers @Inject constructor(
    private val tasks: TaskManager,
    private val journal: OperationJournal,
    private val conflicts: ConflictCoordinator,
    @ApplicationContext private val context: Context,
) {
    private val _clip = MutableStateFlow<Clip?>(null)
    val clip: StateFlow<Clip?> = _clip.asStateFlow()

    fun set(fs: VFileSystem, files: List<VFile>, move: Boolean) {
        _clip.value = if (files.isEmpty()) null else Clip(fs, files, move)
    }

    fun clear() {
        _clip.value = null
    }

    fun paste(dest: VFileSystem, dir: String) {
        val clip = _clip.value ?: return
        if (clip.move) _clip.value = null
        val title = context.getString(if (clip.move) R.string.task_move else R.string.task_copy)
        tasks.submit(title) { run(clip, dest, dir) }
    }

    private suspend fun TaskScope.run(clip: Clip, dest: VFileSystem, dir: String) {
        val ts = this
        val src = clip.fs
        val ctx = currentCoroutineContext()
        val session = ConflictSession(conflicts) { name -> ts.detail(context.getString(R.string.conflict_waiting, name)) }
        val existing = dest.list(dir).associateBy { it.name }
        val taken = existing.keys.toMutableSet()

        suspend fun size(f: VFile): Long =
            if (f.isDir) src.list(f.path).sumOf { size(it) } else f.size
        detail(context.getString(R.string.task_scanning))
        val total = clip.files.sumOf { size(it) }.coerceAtLeast(1)
        var done = 0L
        val undoSteps = mutableListOf<OperationJournal.Step>()

        suspend fun copyFile(f: VFile, target: String) {
            val sameConnection = src === dest && !dest.isLocal
            var temp: File? = null
            try {
                // Две передачи по одному FTP-соединению одновременно не получатся: идём через временный файл.
                if (sameConnection) {
                    temp = File.createTempFile("xfer", ".tmp", context.cacheDir)
                    src.open(f.path).use { i -> temp.outputStream().use { o -> i.copyTo(o) } }
                }
                val input = temp?.inputStream() ?: src.open(f.path)
                input.use { i ->
                    dest.create(target).use { o ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            ctx.ensureActive()
                            val n = i.read(buf)
                            if (n < 0) break
                            o.write(buf, 0, n)
                            done += n
                            progress((done.toDouble() / total).toFloat().coerceAtMost(1f))
                        }
                    }
                }
            } finally {
                temp?.delete()
            }
        }

        // copyTree и place рекурсивно вызывают друг друга, поэтому живут в маленьком объекте.
        class Worker {
            /** true, если скопировано всё; false, если что-то пропущено (тогда источник при перемещении не удаляется). */
            suspend fun copyTree(f: VFile, target: String, exists: Boolean): Boolean {
                ctx.ensureActive()
                if (!f.isDir) {
                    detail(f.name)
                    copyFile(f, target)
                    return true
                }
                val kids = if (exists) dest.list(target).associateBy { it.name } else emptyMap()
                if (!exists) dest.mkdir(target)
                val inner = kids.keys.toMutableSet()
                var all = true
                for (child in src.list(f.path)) {
                    if (!place(child, target, kids[child.name], inner)) all = false
                }
                return all
            }

            suspend fun place(f: VFile, dirTarget: String, ex: VFile?, names: MutableSet<String>): Boolean {
                ctx.ensureActive()
                if (ex == null) {
                    names += f.name
                    return copyTree(f, joinPath(dirTarget, f.name), false)
                }
                var choice = if (src === dest && ex.path.trimEnd('/') == f.path.trimEnd('/')) ConflictChoice.KeepBoth
                else session.decide(ConflictInfo(f.name, f.isDir, ex.size, ex.modified, f.size, f.modified))
                if (ex.isDir != f.isDir && (choice == ConflictChoice.Replace || choice == ConflictChoice.IfNewer)) choice = ConflictChoice.KeepBoth
                if (f.isDir && choice == ConflictChoice.IfNewer) choice = ConflictChoice.Replace
                if (choice == ConflictChoice.IfNewer && !(f.modified > ex.modified)) choice = ConflictChoice.Skip
                return when (choice) {
                    ConflictChoice.Skip, ConflictChoice.Cancel -> {
                        done += size(f)
                        progress((done.toDouble() / total).toFloat().coerceAtMost(1f))
                        false
                    }
                    ConflictChoice.KeepBoth -> {
                        val name = uniqueName(names, f.name)
                        names += name
                        copyTree(f, joinPath(dirTarget, name), false)
                    }
                    ConflictChoice.Replace, ConflictChoice.IfNewer -> copyTree(f, joinPath(dirTarget, ex.name), ex.isDir)
                }
            }
        }
        val worker = Worker()

        try {
        for (f in clip.files) {
            ctx.ensureActive()
            val base = f.path.trimEnd('/')
            if (f.isDir && src === dest && (dir.trimEnd('/') == base || dir.startsWith("$base/"))) {
                throw IllegalArgumentException(context.getString(R.string.task_into_itself, f.name))
            }
            val ex = existing[f.name]
            if (clip.move && src === dest && dest.isLocal && ex == null) {
                // Внутри одной локальной памяти перемещение — это переименование, копировать не нужно.
                val target = joinPath(dir, f.name)
                runCatching { dest.rename(f, target) }.onSuccess {
                    undoSteps += OperationJournal.Step.Rename(dest, f.path, target, f.isDir)
                    done += size(f)
                    taken += f.name
                    continue
                }
            }
            val all = worker.place(f, dir, ex, taken)
            if (clip.move && all) src.delete(f)
        }
        } finally {
            if (undoSteps.isNotEmpty()) journal.record(context.getString(R.string.journal_move, undoSteps.size), undoSteps)
        }
    }

    private fun uniqueName(taken: Set<String>, name: String): String {
        if (name !in taken) return name
        val dot = name.lastIndexOf('.').takeIf { it > 0 }
        val stem = dot?.let { name.substring(0, it) } ?: name
        val ext = dot?.let { name.substring(it) } ?: ""
        var n = 1
        while ("$stem ($n)$ext" in taken) n++
        return "$stem ($n)$ext"
    }
}
