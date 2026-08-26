package com.example.CallRecoder.data.remote

import android.content.Context
import android.util.Log
import com.example.CallRecoder.data.db.AppDatabaseHelper
import com.example.CallRecoder.data.remote.dto.SmsBatchDto
import com.example.CallRecoder.data.remote.dto.SmsInDto
import com.example.CallRecoder.data.remote.dto.SmsOutDto
import com.example.CallRecoder.data.sync.SmsUploadLimiter
import com.example.CallRecoder.util.AppPreferences
import com.example.CallRecoder.util.BatteryHelper
import com.example.CallRecoder.util.NetworkHelper

/**
 * SMS GET/POST via Retrofit (same as contacts sync — works on your device).
 */
object SmsRemoteSync {

    private const val TAG = "SmsRemoteSync"

    suspend fun healthOk(context: Context): Boolean {
        return try {
            ApiClient.getService(context).health().isSuccessful
        } catch (e: Exception) {
            Log.e(TAG, "health failed", e)
            false
        }
    }

    suspend fun fetchSmsList(context: Context, limit: Int = 500): List<SmsOutDto> {
        if (!NetworkHelper.isOnWifi(context)) {
            Log.w(TAG, "Not on WiFi — cannot reach ${ServerUrl.httpBase(context)}")
            return emptyList()
        }
        return try {
            val response = ApiClient.getService(context).listSms(limit = limit)
            if (!response.isSuccessful) {
                Log.w(TAG, "GET sms failed ${response.code()}")
                emptyList()
            } else {
                response.body()?.data ?: emptyList()
            }
        } catch (e: Exception) {
            Log.e(TAG, "GET sms error", e)
            emptyList()
        }
    }

    suspend fun postSms(context: Context, sender: String, message: String, timestamp: Long): Boolean {
        if (!BatteryHelper.isBatteryOkForSmsSync(context)) return false
        if (!SmsUploadLimiter.canUpload(context)) return false
        if (!NetworkHelper.isOnWifi(context)) {
            Log.w(TAG, "Not on WiFi — SMS upload skipped")
            return false
        }
        val prefs = AppPreferences.get(context)
        prefs.ensureBackupDeviceId(context)
        return try {
            Log.i(TAG, "POST /api/v1/sms → $sender")
            val response = ApiClient.getService(context).createSms(
                prefs.backupDeviceId,
                SmsInDto(sender = sender, message = message, timestamp = timestamp)
            )
            if (response.isSuccessful) {
                AppDatabaseHelper.getInstance(context).markSmsUploaded(sender, timestamp)
                Log.i(TAG, "POST OK → server GET + WebSocket")
                true
            } else {
                Log.w(TAG, "POST failed ${response.code()}")
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "POST error", e)
            false
        }
    }

    suspend fun postSmsBatch(context: Context, messages: List<SmsInDto>): Boolean {
        if (messages.isEmpty()) return false
        if (!NetworkHelper.isOnWifi(context)) return false
        val prefs = AppPreferences.get(context)
        return try {
            val response = ApiClient.getService(context).batchSms(
                SmsBatchDto(device_id = prefs.backupDeviceId, messages = messages)
            )
            response.isSuccessful
        } catch (e: Exception) {
            Log.e(TAG, "batch POST error", e)
            false
        }
    }
}
