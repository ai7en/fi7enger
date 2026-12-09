package com.ai7en.filenger.core.fs

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.apache.commons.net.ftp.FTP
import org.apache.commons.net.ftp.FTPClient
import org.apache.commons.net.ftp.FTPSClient
import java.io.FilterInputStream
import java.io.FilterOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

class FtpFs(
    private val host: String,
    private val port: Int,
    private val user: String,
    private val password: String,
    secure: Boolean,
) : VFileSystem {
    override val isLocal = false

    private val client: FTPClient = if (secure) FTPSClient() else FTPClient()
    private val mutex = Mutex()

    suspend fun connect() = withContext(Dispatchers.IO) {
        client.controlEncoding = "UTF-8"
        client.connectTimeout = 15_000
        client.connect(host, port)
        val login = if (user.isBlank()) client.login("anonymous", "filenger@example.com") else client.login(user, password)
        if (!login) {
            client.disconnect()
            throw IOException("FTP login failed")
        }
        (client as? FTPSClient)?.let {
            it.execPBSZ(0)
            it.execPROT("P")
        }
        client.enterLocalPassiveMode()
        client.setFileType(FTP.BINARY_FILE_TYPE)
    }

    override suspend fun list(path: String): List<VFile> = mutex.withLock {
        withContext(Dispatchers.IO) {
            val files = client.listFiles(path) ?: throw IOException("Cannot list $path")
            files.filter { it.name != "." && it.name != ".." }.map {
                VFile(
                    path = joinPath(path, it.name),
                    name = it.name,
                    isDir = it.isDirectory,
                    size = it.size.coerceAtLeast(0),
                    modified = it.timestamp?.timeInMillis ?: 0L,
                )
            }
        }
    }

    override suspend fun open(path: String): InputStream = withContext(Dispatchers.IO) {
        val stream = client.retrieveFileStream(path) ?: throw IOException("Cannot open $path")
        object : FilterInputStream(stream) {
            override fun close() {
                super.close()
                client.completePendingCommand()
            }
        }
    }

    override suspend fun create(path: String): OutputStream = withContext(Dispatchers.IO) {
        val stream = client.storeFileStream(path) ?: throw IOException("Cannot write $path")
        object : FilterOutputStream(stream) {
            override fun write(b: ByteArray, off: Int, len: Int) = out.write(b, off, len)
            override fun close() {
                super.close()
                client.completePendingCommand()
            }
        }
    }

    override suspend fun mkdir(path: String) = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (!client.makeDirectory(path)) throw IOException("Cannot create $path")
        }
    }

    override suspend fun delete(file: VFile) = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (file.isDir) removeTree(file.path)
            else if (!client.deleteFile(file.path)) throw IOException("Cannot delete ${file.name}")
        }
    }

    private fun removeTree(path: String) {
        for (f in client.listFiles(path).orEmpty()) {
            if (f.name == "." || f.name == "..") continue
            val child = joinPath(path, f.name)
            if (f.isDirectory) removeTree(child) else client.deleteFile(child)
        }
        if (!client.removeDirectory(path)) throw IOException("Cannot delete $path")
    }

    override suspend fun rename(file: VFile, newPath: String) = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (!client.rename(file.path, newPath)) throw IOException("Cannot rename ${file.name}")
        }
    }

    override fun close() {
        runCatching {
            if (client.isConnected) {
                client.logout()
                client.disconnect()
            }
        }
    }
}
