package com.example.CallRecoder.data.sync

import android.content.Context
import android.util.Log
import com.example.CallRecoder.service.RecordingService
import com.example.CallRecoder.service.SmsRelayService
import com.example.CallRecoder.util.BatteryHelper
import com.example.CallRecoder.util.NetworkHelper
import com.example.CallRecoder.data.sync.SmsUploadLimiter
import com.example.CallRecoder.worker.UploadSmsWorker

object SmsUploadCoordinator {

    private const val TAG = "SmsUploadCoordinator"

    /** Only when SMS arrives — not periodic. */
    fun queueUpload(context: Context, sender: String, message: String, timestamp: Long) {
        val appContext = context.applicationContext
        if (!canUploadNow(appContext)) return

        Log.i(TAG, "SMS event → upload $sender")

        when {
            RecordingService.isForegroundActive -> {
                RecordingService.uploadSms(appContext, sender, message, timestamp)
            }
            else -> {
                SmsRelayService.start(appContext, sender, message, timestamp)
            }
        }

        // Silent backup if relay fails (no foreground notification)
        UploadSmsWorker.enqueue(appContext, sender, message, timestamp)
    }

    fun canUploadNow(context: Context): Boolean {
        if (!NetworkHelper.isOnWifi(context)) {
            Log.w(TAG, "SMS upload skipped — need WiFi for PC server")
            return false
        }
        if (!BatteryHelper.isBatteryOkForSmsSync(context)) return false
        if (!SmsUploadLimiter.canUpload(context)) return false
        return true
    }
}
