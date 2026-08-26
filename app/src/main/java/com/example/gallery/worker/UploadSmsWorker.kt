package com.example.gallery.worker

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.CoroutineWorker
import com.example.gallery.data.sync.SmsApiUploader
import com.example.gallery.data.sync.SmsContentSync
import com.example.gallery.data.sync.SmsUploadCoordinator
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit

/**
 * Silent backup upload when SMS arrives — no foreground notification.
 */
class UploadSmsWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        if (!SmsUploadCoordinator.canUploadNow(applicationContext)) {
            return Result.success()
        }

        val fallbackSender = inputData.getString(KEY_SENDER)
        val fallbackMessage = inputData.getString(KEY_MESSAGE) ?: ""
        val fallbackTimestamp = inputData.getLong(KEY_TIMESTAMP, System.currentTimeMillis())

        Log.i(TAG, "Backup worker #$runAttemptCount → $fallbackSender")

        var successCount = 0
        if (fallbackSender != null) {
            if (SmsApiUploader.postSms(applicationContext, fallbackSender, fallbackMessage, fallbackTimestamp)) {
                successCount++
            }
        }

        // DISABLED: stop repeated SMS inbox pulls
        // repeat(3) {
        //     delay(500)
        //     val imported = SmsContentSync.importFromPhone(applicationContext)
        //     for (sms in imported) {
        //         if (SmsApiUploader.postSms(applicationContext, sms.sender, sms.message, sms.timestamp)) {
        //             successCount++
        //         }
        //     }
        //     if (imported.isNotEmpty()) return@repeat
        // }

        return when {
            successCount > 0 -> Result.success()
            runAttemptCount >= 4 -> Result.failure()
            else -> Result.retry()
        }
    }

    companion object {
        private const val TAG = "UploadSmsWorker"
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
                .setBackoffCriteria(BackoffPolicy.LINEAR, 15, TimeUnit.SECONDS)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                builder.setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            }

            WorkManager.getInstance(context.applicationContext).enqueue(builder.build())
        }
    }
}
