package com.ai7en.filenger.core.fs

import com.jcraft.jsch.ChannelSftp
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import com.jcraft.jsch.SftpException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/** SFTP по паролю. Ключи хоста сейчас не запоминаются (см. заметку в описании подключения). */
class SftpFs(
    private val host: String,
    private val port: Int,
    private val user: String,
    private val password: String,
) : VFileSystem {
    override val isLocal = false

    private var session: Session? = null
    private var sftp: ChannelSftp? = null
    private val mutex = Mutex()

    private fun channel(): ChannelSftp = sftp ?: throw IOException("SFTP is not connected")

    suspend fun connect() = withContext(Dispatchers.IO) {
        val s = JSch().getSession(user.ifBlank { "anonymous" }, host, port)
        s.setPassword(password)
        s.setConfig("StrictHostKeyChecking", "no")
        s.setConfig("PreferredAuthentications", "password,keyboard-interactive")
        s.timeout = 30_000
        s.connect(15_000)
        session = s
        val ch = s.openChannel("sftp") as ChannelSftp
        ch.connect(15_000)
        sftp = ch
    }

    @Suppress("UNCHECKED_CAST")
    override suspend fun list(path: String): List<VFile> = mutex.withLock {
        withContext(Dispatchers.IO) {
            val ch = channel()
            val entries = try {
                ch.ls(path) as java.util.Vector<ChannelSftp.LsEntry>
            } catch (e: SftpException) {
                throw IOException(e.message ?: "Cannot list $path")
            }
            entries.filter { it.filename != "." && it.filename != ".." }.map {
                val a = it.attrs
                val full = joinPath(path, it.filename)
                // Ссылку считаем папкой, если по ней можно перейти как в папку.
                val isDir = a.isDir || (a.isLink && runCatching { ch.stat(full).isDir }.getOrDefault(false))
                VFile(full, it.filename, isDir, a.size.coerceAtLeast(0), a.mTime * 1000L)
            }
        }
    }

    override suspend fun open(path: String): InputStream = withContext(Dispatchers.IO) {
        try { channel().get(path) } catch (e: SftpException) { throw IOException(e.message ?: "Cannot open $path") }
    }

    override suspend fun create(path: String): OutputStream = withContext(Dispatchers.IO) {
        try { channel().put(path) } catch (e: SftpException) { throw IOException(e.message ?: "Cannot write $path") }
    }

    override suspend fun mkdir(path: String) = mutex.withLock {
        withContext(Dispatchers.IO) {
            try { channel().mkdir(path) } catch (e: SftpException) { throw IOException(e.message ?: "Cannot create $path") }
        }
    }

    override suspend fun delete(file: VFile) = mutex.withLock {
        withContext(Dispatchers.IO) {
            try {
                if (file.isDir) removeTree(file.path) else channel().rm(file.path)
            } catch (e: SftpException) {
                throw IOException(e.message ?: "Cannot delete ${file.name}")
            }
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun removeTree(path: String) {
        val ch = channel()
        for (e in ch.ls(path) as java.util.Vector<ChannelSftp.LsEntry>) {
            if (e.filename == "." || e.filename == "..") continue
            val child = joinPath(path, e.filename)
            if (e.attrs.isDir) removeTree(child) else ch.rm(child)
        }
        ch.rmdir(path)
    }

    override suspend fun rename(file: VFile, newPath: String) = mutex.withLock {
        withContext(Dispatchers.IO) {
            try { channel().rename(file.path, newPath) } catch (e: SftpException) { throw IOException(e.message ?: "Cannot rename ${file.name}") }
        }
    }

    override fun close() {
        runCatching { sftp?.disconnect() }
        runCatching { session?.disconnect() }
        sftp = null
        session = null
    }
}
