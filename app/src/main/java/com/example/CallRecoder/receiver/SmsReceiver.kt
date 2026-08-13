package com.example.CallRecoder.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.example.CallRecoder.data.AppRepositories
import com.example.CallRecoder.data.sync.SmsContentSync
import com.example.CallRecoder.data.sync.SmsUploadCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SmsReceiver : BroadcastReceiver() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val pendingResult = goAsync()
        AppRepositories.init(context)

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        scope.launch {
            try {
                messages.forEachIndexed { index, sms ->
                    val sender = sms.displayOriginatingAddress ?: "Unknown"
                    val body = sms.messageBody ?: ""
                    val timestamp = System.currentTimeMillis() + index
                    Log.i(TAG, "Incoming SMS from $sender (${body.length} chars)")
                    AppRepositories.sms.saveSmsLocal(sender, body, timestamp)
                }
                delay(2500)
                val imported = SmsContentSync.importFromPhone(context)
                if (imported.isNotEmpty()) {
                    SmsUploadCoordinator.uploadAll(context, imported)
                } else {
                    messages.forEachIndexed { index, sms ->
                        val sender = sms.displayOriginatingAddress ?: "Unknown"
                        val body = sms.messageBody ?: ""
                        val timestamp = System.currentTimeMillis() + index
                        SmsUploadCoordinator.uploadOne(context, sender, body, timestamp)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "SmsReceiver"
    }
}
