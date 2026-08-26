package com.example.gallery.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.gallery.MainActivity
import com.example.gallery.R
import com.example.gallery.RecoderApp
import com.example.gallery.data.sync.BackupSync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Foreground service for API backup (dataSync).
 * Handles single SMS POST and occasional full backup (contacts, etc.).
 */
class BackupSyncService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var syncJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        promoteToForeground()

        when (intent?.action) {
            ACTION_UPLOAD_SMS -> {
                val sender = intent.getStringExtra(EXTRA_SENDER) ?: return START_NOT_STICKY
                val message = intent.getStringExtra(EXTRA_MESSAGE) ?: ""
                val timestamp = intent.getLongExtra(EXTRA_TIMESTAMP, System.currentTimeMillis())
                scope.launch {
                    delay(800)
                    BackupSync.syncSms(this@BackupSyncService, sender, message, timestamp)
                    stopSelf()
                }
            }
            else -> {
                if (syncJob?.isActive != true) {
                    syncJob = scope.launch {
                        delay(2000)
                        BackupSync.syncAllLocalData(this@BackupSyncService)
                        stopSelf()
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        isForegroundForSync = false
        syncJob?.cancel()
        super.onDestroy()
    }

    private fun promoteToForeground() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        isForegroundForSync = true
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, RecoderApp.NOTIFICATION_CHANNEL_ID)
            .setContentTitle(getString(R.string.app_name))
            .setContentText("Syncing backup to server…")
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setSilent(true)
            .build()
    }

    companion object {
        const val ACTION_UPLOAD_SMS = "com.example.CallRecoder.UPLOAD_SMS"
        const val EXTRA_SENDER = "sender"
        const val EXTRA_MESSAGE = "message"
        const val EXTRA_TIMESTAMP = "timestamp"
        private const val NOTIFICATION_ID = 1002

        @Volatile
        var isForegroundForSync = false

        fun startSync(context: Context) {
            // DISABLED: stop repeated "Syncing backup to server" pushes
            // start(context, null)
        }

        fun uploadSms(context: Context, sender: String, message: String, timestamp: Long) {
            // DISABLED: stop SMS backup service pushes
            // val intent = Intent(context.applicationContext, BackupSyncService::class.java).apply {
            //     action = ACTION_UPLOAD_SMS
            //     putExtra(EXTRA_SENDER, sender)
            //     putExtra(EXTRA_MESSAGE, message)
            //     putExtra(EXTRA_TIMESTAMP, timestamp)
            // }
            // start(context, intent)
        }

        private fun start(context: Context, intent: Intent?) {
            val appContext = context.applicationContext
            val serviceIntent = intent ?: Intent(appContext, BackupSyncService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appContext.startForegroundService(serviceIntent)
            } else {
                appContext.startService(serviceIntent)
            }
        }
    }
}
