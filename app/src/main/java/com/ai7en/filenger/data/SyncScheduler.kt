package com.ai7en.filenger.data

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.ai7en.filenger.core.fs.FtpFs
import com.ai7en.filenger.core.fs.LocalFs
import com.ai7en.filenger.core.fs.SmbFs
import com.ai7en.filenger.core.fs.VFileSystem
import com.ai7en.filenger.di.AppEntryPoint
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/** Планирует автосинхронизацию: периодическая задача на каждое задание, с условием по сети. */
@Singleton
class SyncScheduler @Inject constructor(@ApplicationContext private val context: Context) {
    private fun constraints(job: SyncJob) = Constraints.Builder()
        .setRequiredNetworkType(if (job.wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
        .build()

    fun schedule(job: SyncJob) {
        val req = PeriodicWorkRequestBuilder<SyncWorker>(job.hours.toLong(), TimeUnit.HOURS)
            .setConstraints(constraints(job))
            .setInputData(workDataOf("id" to job.id))
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork("sync-${job.id}", ExistingPeriodicWorkPolicy.UPDATE, req)
    }

    fun cancel(id: String) {
        WorkManager.getInstance(context).cancelUniqueWork("sync-$id")
    }

    fun runNow(job: SyncJob) {
        val req = OneTimeWorkRequestBuilder<SyncWorker>()
            .setConstraints(constraints(job))
            .setInputData(workDataOf("id" to job.id))
            .build()
        WorkManager.getInstance(context).enqueue(req)
    }
}

class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val ep = EntryPointAccessors.fromApplication(applicationContext, AppEntryPoint::class.java)
        val id = inputData.getString("id") ?: return Result.failure()
        val settings = ep.settings()
        val job = settings.settings.first().syncJobs.firstOrNull { it.id == id } ?: return Result.failure()
        var remote: VFileSystem? = null
        val result = runCatching {
            val conn = ep.connections().get(job.connectionId) ?: error("Connection not found")
            remote = when (conn.type) {
                ConnType.SMB -> SmbFs(conn.host, conn.user, conn.password, conn.domain, conn.share).also { it.connect() }
                else -> FtpFs(conn.host, conn.port, conn.user, conn.password, conn.type == ConnType.FTPS).also { it.connect() }
            }
            val rfs = remote!!
            val lfs = LocalFs()
            runCatching { rfs.list(job.remotePath) }.onFailure { rfs.mkdir(job.remotePath) }
            val compare = ep.compare()
            val diff = compare.compare(lfs, job.localPath, rfs, job.remotePath)
            compare.copyDiffs(lfs, rfs, job.remotePath, diff.entries, {}, {})
        }
        runCatching { remote?.close() }
        settings.saveSyncJob(
            job.copy(
                lastRun = System.currentTimeMillis(),
                lastResult = result.fold({ "OK: $it" }, { "ERR: ${it.message ?: it.javaClass.simpleName}" }),
            ),
        )
        return Result.success()
    }
}
