package com.example.gallery.data.sync

import android.content.Context

object SmsRealtimeUploader {

    fun upload(context: Context, sender: String, message: String, timestamp: Long) {
        SmsUploadCoordinator.queueUpload(context, sender, message, timestamp)
    }
}
