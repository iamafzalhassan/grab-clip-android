package com.example.grabclip.app

import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.annotation.StringRes
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.grabclip.GrabClipApplication
import com.example.grabclip.MainActivity
import com.example.grabclip.R
import com.example.grabclip.domain.download.DownloadState
import com.example.grabclip.domain.trim.TrimState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private data class ReadyNotice(val title: String, @param:StringRes val titleRes: Int)

private data class WorkProgress(val percent: Int, @param:StringRes val titleRes: Int)

class DownloadService : Service() {
    companion object {
        private const val NOTIFICATION_ID: Int = 1
        private const val PERCENT_SCALE: Int = 100
        private const val READY_NOTIFICATION_ID: Int = 2

        private const val CHANNEL_ID: String = "downloads"
        private const val READY_CHANNEL_ID: String = "ready"

        fun clearReady(context: Context) = context.getSystemService(NotificationManager::class.java).cancel(READY_NOTIFICATION_ID)

        fun start(context: Context) {
            try {
                ContextCompat.startForegroundService(context, Intent(context, DownloadService::class.java))
            } catch (exception: IllegalStateException) {
                return
            }
        }
    }

    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val notifications: NotificationManager by lazy { getSystemService(NotificationManager::class.java) }

    private var watchJob: Job? = null

    private var lastProgress: WorkProgress? = null

    private fun watchDownload() {
        if (watchJob != null) return
        val repository = (application as GrabClipApplication).graph.videoRepository
        watchJob = scope.launch {
            combine(repository.download, repository.trim) { download, trim -> toProgress(download = download, trim = trim) }
                .distinctUntilChanged()
                .collect { progress ->
                    if (progress == null) {
                        announceReady(download = repository.download.value, trim = repository.trim.value)
                        finish()
                    } else {
                        notifications.notify(NOTIFICATION_ID, buildNotification(progress))
                    }
                    lastProgress = progress
                }
        }
    }

    private fun toProgress(download: DownloadState, trim: TrimState): WorkProgress? = when {
        download is DownloadState.Running -> WorkProgress(percent = (download.fraction * PERCENT_SCALE).toInt(), titleRes = R.string.notification_downloading_title)
        trim is TrimState.Running -> WorkProgress(percent = (trim.fraction * PERCENT_SCALE).toInt(), titleRes = R.string.notification_trimming_title)
        else -> null
    }

    private fun announceReady(download: DownloadState, trim: TrimState) {
        val notice = toNotice(download = download, trim = trim) ?: return
        if (isAppVisible()) return
        val notification = NotificationCompat.Builder(this, READY_CHANNEL_ID)
            .setAutoCancel(true)
            .setColor(ContextCompat.getColor(this, R.color.brand_ink))
            .setContentIntent(openApp())
            .setContentText(notice.title)
            .setContentTitle(getString(notice.titleRes))
            .setSmallIcon(R.drawable.ic_notification)
            .build()
        notifications.notify(READY_NOTIFICATION_ID, notification)
    }

    private fun toNotice(download: DownloadState, trim: TrimState): ReadyNotice? = when (lastProgress?.titleRes) {
        R.string.notification_downloading_title -> (download as? DownloadState.Completed)?.let { completed -> ReadyNotice(title = completed.video.title, titleRes = R.string.notification_ready_title) }
        R.string.notification_trimming_title -> (trim as? TrimState.Ready)?.let { ready -> ReadyNotice(title = ready.clip.title, titleRes = R.string.notification_clip_ready_title) }
        else -> null
    }

    private fun isAppVisible(): Boolean {
        val process = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(process)
        return process.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
    }

    private fun finish() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildNotification(progress: WorkProgress): Notification = NotificationCompat.Builder(this, CHANNEL_ID)
        .setColor(ContextCompat.getColor(this, R.color.brand_ink))
        .setContentIntent(openApp())
        .setContentText(getString(R.string.progress_percent, progress.percent))
        .setContentTitle(getString(progress.titleRes))
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setProgress(PERCENT_SCALE, progress.percent, false)
        .setSilent(true)
        .setSmallIcon(R.drawable.ic_notification)
        .build()

    private fun openApp(): PendingIntent = PendingIntent.getActivity(this, 0, MainActivity.launchIntent(this), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        notifications.createNotificationChannel(NotificationChannel(CHANNEL_ID, getString(R.string.notification_channel_downloads), NotificationManager.IMPORTANCE_LOW))
        notifications.createNotificationChannel(NotificationChannel(READY_CHANNEL_ID, getString(R.string.notification_channel_ready), NotificationManager.IMPORTANCE_DEFAULT))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC else 0
        val repository = (application as GrabClipApplication).graph.videoRepository
        val progress = toProgress(download = repository.download.value, trim = repository.trim.value) ?: WorkProgress(percent = 0, titleRes = R.string.notification_downloading_title)
        ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(progress), type)
        watchDownload()
        return START_NOT_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        finish()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
