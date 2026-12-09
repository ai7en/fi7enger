package com.ai7en.filenger.core.fs

import com.hierynomus.msdtyp.AccessMask
import com.hierynomus.msfscc.FileAttributes
import com.hierynomus.mssmb2.SMB2CreateDisposition
import com.hierynomus.mssmb2.SMB2CreateOptions
import com.hierynomus.mssmb2.SMB2ShareAccess
import com.hierynomus.protocol.commons.EnumWithValue
import com.hierynomus.smbj.SMBClient
import com.hierynomus.smbj.auth.AuthenticationContext
import com.hierynomus.smbj.connection.Connection
import com.hierynomus.smbj.session.Session
import com.hierynomus.smbj.share.DiskShare
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

class SmbFs(
    private val host: String,
    private val user: String,
    private val password: String,
    private val domain: String,
    private val shareName: String,
) : VFileSystem {
    override val isLocal = false

    private var client: SMBClient? = null
    private var connection: Connection? = null
    private var session: Session? = null
    private var share: DiskShare? = null

    suspend fun connect() = withContext(Dispatchers.IO) {
        val c = SMBClient()
        client = c
        val conn = c.connect(host)
        connection = conn
        val auth = if (user.isBlank()) AuthenticationContext.guest()
        else AuthenticationContext(user, password.toCharArray(), domain)
        val s = conn.authenticate(auth)
        session = s
        share = s.connectShare(shareName) as? DiskShare ?: throw IOException("$shareName is not a disk share")
    }

    private fun share(): DiskShare = share ?: throw IOException("Not connected")

    private fun norm(path: String) = path.trim('/').replace('/', '\\')

    override suspend fun list(path: String): List<VFile> = withContext(Dispatchers.IO) {
        share().list(norm(path)).filter { it.fileName != "." && it.fileName != ".." }.map {
            VFile(
                path = joinPath(path, it.fileName),
                name = it.fileName,
                isDir = EnumWithValue.EnumUtils.isSet(it.fileAttributes, FileAttributes.FILE_ATTRIBUTE_DIRECTORY),
                size = it.endOfFile,
                modified = it.lastWriteTime.toEpochMillis(),
            )
        }
    }

    override suspend fun open(path: String): InputStream = withContext(Dispatchers.IO) {
        share().openFile(
            norm(path),
            setOf(AccessMask.GENERIC_READ),
            null,
            SMB2ShareAccess.ALL,
            SMB2CreateDisposition.FILE_OPEN,
            null,
        ).inputStream
    }

    override suspend fun create(path: String): OutputStream = withContext(Dispatchers.IO) {
        share().openFile(
            norm(path),
            setOf(AccessMask.GENERIC_WRITE),
            setOf(FileAttributes.FILE_ATTRIBUTE_NORMAL),
            SMB2ShareAccess.ALL,
            SMB2CreateDisposition.FILE_OVERWRITE_IF,
            null,
        ).outputStream
    }

    override suspend fun mkdir(path: String) = withContext(Dispatchers.IO) {
        share().mkdir(norm(path))
    }

    override suspend fun delete(file: VFile) = withContext(Dispatchers.IO) {
        if (file.isDir) share().rmdir(norm(file.path), true) else share().rm(norm(file.path))
    }

    override suspend fun rename(file: VFile, newPath: String) = withContext(Dispatchers.IO) {
        val options = if (file.isDir) setOf(SMB2CreateOptions.FILE_DIRECTORY_FILE) else null
        share().open(
            norm(file.path),
            setOf(AccessMask.MAXIMUM_ALLOWED),
            null,
            SMB2ShareAccess.ALL,
            SMB2CreateDisposition.FILE_OPEN,
            options,
        ).use { it.rename(norm(newPath)) }
    }

    override fun close() {
        runCatching { share?.close() }
        runCatching { session?.close() }
        runCatching { connection?.close() }
        runCatching { client?.close() }
    }
}
