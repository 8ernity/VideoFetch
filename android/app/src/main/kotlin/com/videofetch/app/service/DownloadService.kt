package com.videofetch.app.service

import android.app.Notification
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.videofetch.app.R
import com.videofetch.app.VideoFetchApp

/**
 * Keeps active yt-dlp/FFmpeg downloads alive when the user leaves the app.
 */
class DownloadService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "Downloading…"
                val progress = intent.getIntExtra(EXTRA_PROGRESS, 0)
                startForeground(NOTIFICATION_ID, buildNotification(title, progress, ongoing = true))
            }
            ACTION_PROGRESS -> {
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "Downloading…"
                val progress = intent.getIntExtra(EXTRA_PROGRESS, 0)
                val nm = getSystemService(NotificationManager::class.java)
                nm?.notify(NOTIFICATION_ID, buildNotification(title, progress, ongoing = true))
            }
            ACTION_FINISH -> {
                val title = intent.getStringExtra(EXTRA_TITLE) ?: "Download finished"
                val nm = getSystemService(NotificationManager::class.java)
                nm?.notify(NOTIFICATION_ID, buildNotification(title, 100, ongoing = false))
                stopForeground(STOP_FOREGROUND_DETACH)
                stopSelf()
            }
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun buildNotification(title: String, progress: Int, ongoing: Boolean): Notification {
        return NotificationCompat.Builder(this, VideoFetchApp.DOWNLOAD_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(if (ongoing) "VideoFetch · Downloading" else "VideoFetch")
            .setContentText(title)
            .setOngoing(ongoing)
            .setOnlyAlertOnce(true)
            .setProgress(if (ongoing) 100 else 0, progress.coerceIn(0, 100), ongoing && progress <= 0)
            .build()
    }

    companion object {
        private const val NOTIFICATION_ID = 4201
        private const val ACTION_START = "com.videofetch.action.START"
        private const val ACTION_PROGRESS = "com.videofetch.action.PROGRESS"
        private const val ACTION_FINISH = "com.videofetch.action.FINISH"
        private const val ACTION_STOP = "com.videofetch.action.STOP"
        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_PROGRESS = "extra_progress"

        fun start(context: Context, title: String) {
            val intent = Intent(context, DownloadService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_PROGRESS, 0)
            }
            runCatching { context.startForegroundService(intent) }
        }

        fun update(context: Context, title: String, progress: Int) {
            val intent = Intent(context, DownloadService::class.java).apply {
                action = ACTION_PROGRESS
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_PROGRESS, progress)
            }
            runCatching { context.startService(intent) }
        }

        fun finish(context: Context, message: String) {
            val intent = Intent(context, DownloadService::class.java).apply {
                action = ACTION_FINISH
                putExtra(EXTRA_TITLE, message)
            }
            runCatching { context.startService(intent) }
        }

        fun stop(context: Context) {
            val intent = Intent(context, DownloadService::class.java).apply { action = ACTION_STOP }
            runCatching { context.startService(intent) }
        }
    }
}
