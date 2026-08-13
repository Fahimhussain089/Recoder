package com.example.CallRecoder.data.sync

import android.content.Context
import android.util.Log
import com.example.CallRecoder.data.model.SmsLog
import com.example.CallRecoder.service.BackupSyncService
import com.example.CallRecoder.worker.UploadSmsWorker

/**
 * Routes SMS to server via foreground service (fast) + WorkManager (reliable fallback).
 */
object SmsUploadCoordinator {

    private const val TAG = "SmsUploadCoordinator"

    fun uploadOne(context: Context, sender: String, message: String, timestamp: Long) {
        Log.i(TAG, "Queue upload → $sender @ $timestamp")
        BackupSyncService.uploadSms(context.applicationContext, sender, message, timestamp)
        UploadSmsWorker.enqueue(context.applicationContext, sender, message, timestamp)
    }

    fun uploadAll(context: Context, logs: List<SmsLog>) {
        logs.forEach { log ->
            uploadOne(context, log.sender, log.message, log.timestamp)
        }
    }
}
