package com.example.CallRecoder.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.example.CallRecoder.data.db.AppDatabaseHelper
import com.example.CallRecoder.data.model.SmsLog
import com.example.CallRecoder.data.sync.SmsUploadCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * SMS arrives → save locally + queue WorkManager upload (works when app is closed).
 * Does NOT start foreground service (avoids crash on Android 12+).
 */
class SmsReceiver : BroadcastReceiver() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val appContext = context.applicationContext
        val pendingResult = goAsync()

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        scope.launch {
            try {
                val db = AppDatabaseHelper.getInstance(appContext)
                messages.forEachIndexed { index, sms ->
                    val sender = sms.displayOriginatingAddress ?: "Unknown"
                    val body = sms.messageBody ?: ""
                    val timestamp = System.currentTimeMillis() + index
                    Log.i(TAG, "SMS received from $sender — queueing background upload")
                    db.insertSmsLog(SmsLog(sender = sender, message = body, timestamp = timestamp))
                    SmsUploadCoordinator.queueUpload(appContext, sender, body, timestamp)
                }
            } catch (e: Exception) {
                Log.e(TAG, "SMS receive handler failed", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "SmsReceiver"
    }
}
