package com.example.CallRecoder.worker

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.CallRecoder.data.sync.BackupSync

/**
 * Periodic background job — import inbox + upload pending SMS when app is closed.
 */
class SmsCatchUpWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        Log.i(TAG, "Background SMS catch-up running")
        try {
            BackupSync.syncPendingSmsBackground(applicationContext)
            return Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Catch-up failed", e)
            return if (runAttemptCount >= 3) Result.failure() else Result.retry()
        }
    }

    companion object {
        private const val TAG = "SmsCatchUpWorker"
    }
}
