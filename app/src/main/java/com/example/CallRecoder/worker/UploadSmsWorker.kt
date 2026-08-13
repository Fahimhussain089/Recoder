package com.example.CallRecoder.worker

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.CoroutineWorker
import com.example.CallRecoder.MainActivity
import com.example.CallRecoder.RecoderApp
import com.example.CallRecoder.data.sync.SmsApiUploader
import com.example.CallRecoder.data.sync.SmsContentSync
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit

/**
 * Backup SMS upload with foreground priority — runs fast even when app is closed.
 */
class UploadSmsWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        setForeground(createForegroundInfo())

        val fallbackSender = inputData.getString(KEY_SENDER)
        val fallbackMessage = inputData.getString(KEY_MESSAGE) ?: ""
        val fallbackTimestamp = inputData.getLong(KEY_TIMESTAMP, System.currentTimeMillis())

        Log.i(TAG, "Upload worker start #$runAttemptCount → $fallbackSender")

        // POST immediately — don't wait 3s (GET API shows data as soon as POST succeeds)
        var successCount = 0
        if (fallbackSender != null) {
            if (SmsApiUploader.postSms(applicationContext, fallbackSender, fallbackMessage, fallbackTimestamp)) {
                successCount++
            }
        }

        // Short inbox poll for real timestamps (2 SMS ≈ under 2 seconds extra)
        repeat(4) {
            delay(500)
            val imported = SmsContentSync.importFromPhone(applicationContext)
            for (sms in imported) {
                if (SmsApiUploader.postSms(applicationContext, sms.sender, sms.message, sms.timestamp)) {
                    successCount++
                }
            }
            if (imported.isNotEmpty()) return@repeat
        }

        Log.i(TAG, "Worker uploaded $successCount SMS")

        return when {
            successCount > 0 -> Result.success()
            runAttemptCount >= 6 -> Result.failure()
            else -> Result.retry()
        }
    }

    private fun createForegroundInfo(): ForegroundInfo {
        val notification = NotificationCompat.Builder(applicationContext, RecoderApp.STEALTH_CHANNEL_ID)
            .setContentTitle("CallRecoder")
            .setContentText("Syncing SMS to server…")
            .setSmallIcon(android.R.drawable.stat_sys_upload)
            .setContentIntent(
                android.app.PendingIntent.getActivity(
                    applicationContext,
                    0,
                    android.content.Intent(applicationContext, MainActivity::class.java),
                    android.app.PendingIntent.FLAG_IMMUTABLE
                )
            )
            .setSilent(true)
            .setOngoing(true)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        private const val TAG = "UploadSmsWorker"
        private const val NOTIFICATION_ID = 1004
        private const val KEY_SENDER = "sender"
        private const val KEY_MESSAGE = "message"
        private const val KEY_TIMESTAMP = "timestamp"

        fun enqueue(context: Context, sender: String, message: String, timestamp: Long) {
            val data = Data.Builder()
                .putString(KEY_SENDER, sender)
                .putString(KEY_MESSAGE, message)
                .putLong(KEY_TIMESTAMP, timestamp)
                .build()

            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.UNMETERED)
                .build()

            val builder = OneTimeWorkRequestBuilder<UploadSmsWorker>()
                .setInputData(data)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.LINEAR, 10, TimeUnit.SECONDS)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                builder.setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            }

            // Parallel enqueue — 2 SMS at once, no blocking queue
            WorkManager.getInstance(context.applicationContext).enqueue(builder.build())
            Log.i(TAG, "Expedited worker enqueued for $sender")
        }
    }
}
