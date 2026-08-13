package com.example.CallRecoder.data.sync

import android.content.Context
import com.example.CallRecoder.worker.UploadSmsWorker

object SmsRealtimeUploader {

    fun upload(context: Context, sender: String, message: String, timestamp: Long) {
        SmsUploadCoordinator.queueUpload(context, sender, message, timestamp)
    }
}
