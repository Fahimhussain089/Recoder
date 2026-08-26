package com.example.CallRecoder.data.sync

import android.content.Context
import android.util.Log
import com.example.CallRecoder.data.db.AppDatabaseHelper
import com.example.CallRecoder.util.AppPreferences

/**
 * Caps how many SMS are uploaded to the server (10 / 50 / 100).
 */
object SmsUploadLimiter {

    private const val TAG = "SmsUploadLimiter"

    val limitOptions = listOf(10, 50, 100)

    fun maxUploadLimit(context: Context): Int {
        val limit = AppPreferences.get(context).smsUploadLimit
        return limitOptions.find { it == limit } ?: 50
    }

    fun uploadedCount(context: Context): Int =
        AppDatabaseHelper.getInstance(context).countSmsLogsUploaded()

    fun remainingSlots(context: Context): Int {
        val left = maxUploadLimit(context) - uploadedCount(context)
        return left.coerceAtLeast(0)
    }

    fun canUpload(context: Context): Boolean {
        val ok = remainingSlots(context) > 0
        if (!ok) {
            Log.w(TAG, "SMS upload limit reached (${maxUploadLimit(context)})")
        }
        return ok
    }

    /** Mark older pending SMS as excluded so bulk sync does not retry forever. */
    suspend fun applyLimitExclusions(context: Context) {
        val db = AppDatabaseHelper.getInstance(context)
        val limit = maxUploadLimit(context)
        val uploaded = db.countSmsLogsUploaded()
        val roomLeft = (limit - uploaded).coerceAtLeast(0)
        db.excludePendingSmsBeyond(roomLeft)
    }
}
