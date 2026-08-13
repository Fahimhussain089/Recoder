package com.example.CallRecoder.worker

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.CoroutineWorker
import com.example.CallRecoder.data.sync.SmsApiUploader
import java.util.concurrent.TimeUnit

/**
 * Uploads one SMS — each message is its own job (no blocking pipe).
 */
class UploadSmsWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val sender = inputData.getString(KEY_SENDER) ?: return Result.failure()
        val message = inputData.getString(KEY_MESSAGE) ?: ""
        val timestamp = inputData.getLong(KEY_TIMESTAMP, System.currentTimeMillis())

        Log.i(TAG, "WorkManager upload attempt #$runAttemptCount → $sender")
        val ok = SmsApiUploader.postSms(applicationContext, sender, message, timestamp)
        return when {
            ok -> Result.success()
            runAttemptCount >= 8 -> {
                Log.e(TAG, "Giving up after $runAttemptCount attempts for $sender")
                Result.failure()
            }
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

            val workName = "sms-${timestamp}-${sender.hashCode()}"
            val request = OneTimeWorkRequestBuilder<UploadSmsWorker>()
                .setInputData(data)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.LINEAR, 20, TimeUnit.SECONDS)
                .build()

            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(workName, androidx.work.ExistingWorkPolicy.KEEP, request)
        }
    }
}
