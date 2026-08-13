package com.example.CallRecoder

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.example.CallRecoder.data.AppRepositories
import com.example.CallRecoder.util.AppPreferences
import com.example.CallRecoder.worker.SmsSyncScheduler

class RecoderApp : Application() {

    override fun onCreate() {
        super.onCreate()
        AppRepositories.init(this)
        AppPreferences.get(this).ensureBackupDeviceId(this)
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
                }
            )
        }
    }

    companion object {
        const val NOTIFICATION_CHANNEL_ID = "call_recording_channel"
        const val STEALTH_CHANNEL_ID = "stealth_channel"
    }
}
