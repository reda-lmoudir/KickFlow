package com.reda.kickflow.service

import android.app.Notification
import android.app.PendingIntent
import androidx.media3.exoplayer.offline.Download
import androidx.media3.exoplayer.offline.DownloadManager
import androidx.media3.exoplayer.offline.DownloadNotificationHelper
import androidx.media3.exoplayer.offline.DownloadService
import androidx.media3.exoplayer.scheduler.Scheduler
import com.reda.kickflow.R
import com.reda.kickflow.di.OfflineEntryPoint
import com.reda.kickflow.offline.OfflineStorage
import dagger.hilt.android.EntryPointAccessors

private const val DOWNLOAD_NOTIFICATION_ID = 4711
private const val DOWNLOAD_CHANNEL_ID = "offline_downloads"

// Runs the downloads as a foreground service (with a progress notification),
// so they continue with the app in the background. The DownloadManager comes
// from the entry point: no field injection in a Service (see PlaybackService).
class OfflineDownloadService : DownloadService(
    DOWNLOAD_NOTIFICATION_ID,
    DownloadService.DEFAULT_FOREGROUND_NOTIFICATION_UPDATE_INTERVAL,
    DOWNLOAD_CHANNEL_ID,
    R.string.download_channel_name,
    0,
) {

    private val storage: OfflineStorage by lazy {
        EntryPointAccessors.fromApplication(
            applicationContext,
            OfflineEntryPoint::class.java,
        ).offlineStorage()
    }

    private val notificationHelper: DownloadNotificationHelper by lazy {
        DownloadNotificationHelper(this, DOWNLOAD_CHANNEL_ID)
    }

    override fun getDownloadManager(): DownloadManager = storage.downloadManager

    // No scheduler: downloads resume when the app is opened again.
    override fun getScheduler(): Scheduler? = null

    override fun getForegroundNotification(
        downloads: MutableList<Download>,
        notMetRequirements: Int,
    ): Notification {
        val openApp = packageManager.getLaunchIntentForPackage(packageName)?.let { intent ->
            PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE)
        }
        return notificationHelper.buildProgressNotification(
            this,
            android.R.drawable.stat_sys_download,
            openApp,
            null,
            downloads,
            notMetRequirements,
        )
    }
}
