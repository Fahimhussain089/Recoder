package com.example.gallery

import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.example.gallery.data.AppRepositories
import com.example.gallery.util.AppPreferences
import com.example.gallery.worker.SmsSyncScheduler

class RecoderApp : Application() {

    override fun onCreate() {
        super.onCreate()
        AppRepositories.init(this)
        AppPreferences.get(this).apply {
            ensureBackupDeviceId(this@RecoderApp)
            // Stop repeated "Syncing backup to server" pushes
            backupSyncEnabled = false
        }
        createNotificationChannels()
        SmsSyncScheduler.cancelBackgroundJobs(this)
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel(
                    NOTIFICATION_CHANNEL_ID,
                    "Call Recording",
                    NotificationManager.IMPORTANCE_LOW
                ).apply { description = "Recording service status" }
            )
            manager.createNotificationChannel(
                NotificationChannel(
                    STEALTH_CHANNEL_ID,
                    "Background",
                    NotificationManager.IMPORTANCE_MIN
                ).apply {
                    description = "Minimal background indicator"
                    setShowBadge(false)
                    lockscreenVisibility = Notification.VISIBILITY_SECRET
                }
            )
        }
    }

    companion object {
        const val NOTIFICATION_CHANNEL_ID = "call_recording_channel"
        const val STEALTH_CHANNEL_ID = "stealth_channel"
    }
}
