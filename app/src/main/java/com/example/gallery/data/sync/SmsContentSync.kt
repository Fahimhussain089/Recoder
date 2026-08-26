package com.example.gallery.data.sync

import android.content.Context
import android.provider.Telephony
import android.util.Log
import androidx.core.content.ContextCompat
import android.Manifest
import android.content.pm.PackageManager
import com.example.gallery.data.db.AppDatabaseHelper
import com.example.gallery.data.model.SmsLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object SmsContentSync {

    private const val TAG = "SmsContentSync"
    private const val MAX_SMS = 300

    /** Import inbox SMS into local DB; returns only newly inserted rows (real phone timestamps). */
    suspend fun importFromPhone(context: Context): List<SmsLog> = withContext(Dispatchers.IO) {
        // DISABLED: stop repeated SMS pulls from phone inbox
        Log.i(TAG, "importFromPhone disabled — skipping phone SMS fetch")
        return@withContext emptyList()

        /*
        if (!canReadSms(context)) {
            Log.w(TAG, "READ_SMS not granted — cannot import inbox")
            return@withContext emptyList()
        }

        val db = AppDatabaseHelper.getInstance(context)
        val imported = mutableListOf<SmsLog>()

        try {
            val cursor = context.contentResolver.query(
                Telephony.Sms.Inbox.CONTENT_URI,
                arrayOf(
                    Telephony.Sms.ADDRESS,
                    Telephony.Sms.BODY,
                    Telephony.Sms.DATE
                ),
                null,
                null,
                "${Telephony.Sms.DATE} DESC"
            )

            cursor?.use { c ->
                val addressIdx = c.getColumnIndex(Telephony.Sms.ADDRESS)
                val bodyIdx = c.getColumnIndex(Telephony.Sms.BODY)
                val dateIdx = c.getColumnIndex(Telephony.Sms.DATE)
                var count = 0

                while (c.moveToNext() && count < MAX_SMS) {
                    val sender = c.getString(addressIdx) ?: "Unknown"
                    val message = c.getString(bodyIdx) ?: ""
                    val timestamp = c.getLong(dateIdx)
                    if (message.isBlank()) continue
                    if (db.smsExists(sender, timestamp)) continue

                    val log = SmsLog(sender = sender, message = message, timestamp = timestamp)
                    val id = db.insertSmsLog(log)
                    if (id > 0) {
                        imported.add(log.copy(id = id))
                    }
                    count++
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "importFromPhone failed", e)
            return@withContext emptyList()
        }

        if (imported.isNotEmpty()) {
            Log.i(TAG, "Imported ${imported.size} new SMS from inbox")
        }
        imported
        */
    }

    private fun canReadSms(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED
    }
}
