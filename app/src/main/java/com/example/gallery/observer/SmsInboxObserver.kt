package com.example.gallery.observer

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Telephony
import android.util.Log
import com.example.gallery.data.sync.SmsContentSync
import com.example.gallery.data.sync.SmsUploadCoordinator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Watches SMS inbox — imports new messages and uploads each new row to backend.
 */
class SmsInboxObserver(
    private val context: Context
) : ContentObserver(Handler(Looper.getMainLooper())) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var lastSyncAt = 0L

    override fun onChange(selfChange: Boolean, uri: Uri?) {
        // DISABLED: stop repeated SMS inbox pulls
        return
        /*
        val now = System.currentTimeMillis()
        if (now - lastSyncAt < 2000L) return
        lastSyncAt = now

        Log.i(TAG, "SMS inbox changed — import + upload")
        scope.launch {
            val imported = SmsContentSync.importFromPhone(context)
            if (imported.isNotEmpty()) {
                imported.forEach { log ->
                    SmsUploadCoordinator.queueUpload(context, log.sender, log.message, log.timestamp)
                }
            }
        }
        */
    }

    fun register() {
        // DISABLED: stop repeated SMS inbox pulls
        // context.contentResolver.registerContentObserver(
        //     Telephony.Sms.CONTENT_URI,
        //     true,
        //     this
        // )
        Log.i(TAG, "SMS inbox observer NOT registered (disabled)")
    }

    fun unregister() {
        context.contentResolver.unregisterContentObserver(this)
    }

    companion object {
        private const val TAG = "SmsInboxObserver"
    }
}
