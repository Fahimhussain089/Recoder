package com.example.CallRecoder.data.sync

import android.content.Context
import android.util.Log
import com.example.CallRecoder.service.RecordingService
import com.example.CallRecoder.service.SmsRelayService
import com.example.CallRecoder.worker.UploadSmsWorker

object SmsUploadCoordinator {

    private const val TAG = "SmsUploadCoordinator"

    fun queueUpload(context: Context, sender: String, message: String, timestamp: Long) {
        val appContext = context.applicationContext
        Log.i(TAG, "Queue fast upload → $sender")

        when {
            RecordingService.isForegroundActive -> {
                RecordingService.uploadSms(appContext, sender, message, timestamp)
            }
            else -> {
                SmsRelayService.start(appContext, sender, message, timestamp)
            }
        }

        // Backup path — expedited WorkManager with foreground priority
        UploadSmsWorker.enqueue(appContext, sender, message, timestamp)
    }
}
