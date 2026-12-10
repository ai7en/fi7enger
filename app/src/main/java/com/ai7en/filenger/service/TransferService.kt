package com.ai7en.filenger.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.ai7en.filenger.MainActivity
import com.ai7en.filenger.R
import com.ai7en.filenger.data.TaskManager
import com.ai7en.filenger.data.TaskState
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Держит процесс живым, пока идут фоновые задачи, и показывает прогресс в уведомлении. */
@AndroidEntryPoint
class TransferService : Service() {
    @Inject lateinit var tasks: TaskManager

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var watcher: Job? = null
    private var lastSeq = -1

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CANCEL) {
            tasks.cancelCurrent()
        }
        ensureChannel()
        val state = tasks.state.value
        val notification = progressNotification(state)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(ONGOING_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(ONGOING_ID, notification)
        }
        if (watcher == null) {
            lastSeq = state.finishedSeq
            watcher = scope.launch {
                tasks.state.sample(500).collect { s ->
                    if (s.finishedSeq != lastSeq) {
                        lastSeq = s.finishedSeq
                        postResult(s)
                    }
                    if (!s.running) {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    } else {
                        notificationManager().notify(ONGOING_ID, progressNotification(s))
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun notificationManager() = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notificationManager().createNotificationChannel(
                NotificationChannel(CHANNEL, getString(R.string.notif_channel), NotificationManager.IMPORTANCE_LOW),
            )
        }
    }

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        this, 0, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun progressNotification(s: TaskState): android.app.Notification {
        val cancel = PendingIntent.getService(
            this, 1, Intent(this, TransferService::class.java).setAction(ACTION_CANCEL),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val text = buildString {
            append(s.detail)
            if (s.queued > 0) {
                if (isNotEmpty()) append(" · ")
                append(getString(R.string.task_queued, s.queued))
            }
        }
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(s.title.ifEmpty { getString(R.string.app_name) })
            .setContentText(text.ifEmpty { null })
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openApp())
            .setProgress(100, (s.progress.coerceAtLeast(0f) * 100).toInt(), s.progress < 0f)
            .addAction(0, getString(R.string.action_cancel), cancel)
            .build()
    }

    private fun postResult(s: TaskState) {
        val message = s.result ?: return
        val n = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(if (s.resultIsError) android.R.drawable.stat_notify_error else android.R.drawable.stat_sys_download_done)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setAutoCancel(true)
            .setContentIntent(openApp())
            .build()
        notificationManager().notify(RESULT_ID, n)
    }

    companion object {
        private const val CHANNEL = "tasks"
        private const val ONGOING_ID = 1
        private const val RESULT_ID = 2
        private const val ACTION_CANCEL = "com.ai7en.filenger.CANCEL"
    }
}
