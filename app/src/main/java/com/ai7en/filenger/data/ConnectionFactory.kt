package com.ai7en.filenger.data

import com.ai7en.filenger.core.fs.FtpFs
import com.ai7en.filenger.core.fs.SftpFs
import com.ai7en.filenger.core.fs.SmbFs
import com.ai7en.filenger.core.fs.VFileSystem
import com.ai7en.filenger.core.fs.WebDavFs

/** Открывает сохранённое подключение любого типа и сразу проверяет его. */
object ConnectionFactory {
    suspend fun open(c: ConnectionEntity): VFileSystem = when (c.type) {
        ConnType.SMB -> SmbFs(c.host, c.user, c.password, c.domain, c.share).also { it.connect() }
        ConnType.SFTP -> SftpFs(c.host, c.port, c.user, c.password).also { fs ->
            try { fs.connect() } catch (e: Throwable) { fs.close(); throw e }
        }
        ConnType.WEBDAV -> WebDavFs(c.host, c.user, c.password).also { fs ->
            try { fs.connect() } catch (e: Throwable) { fs.close(); throw e }
        }
        else -> FtpFs(c.host, c.port, c.user, c.password, c.type == ConnType.FTPS).also { it.connect() }
    }
}
