package com.example.CallRecoder.data.sync

import android.content.Context
import com.example.CallRecoder.worker.UploadSmsWorker

/**
 * Queue SMS upload via WorkManager (reliable network on Android 10+).
 */
object SmsRealtimeUploader {

    fun upload(context: Context, sender: String, message: String, timestamp: Long) {
        SmsUploadCoordinator.uploadOne(context, sender, message, timestamp)
    }
}
