package com.example.CallRecoder.data.remote

import android.content.Context
import android.util.Log
import com.example.CallRecoder.data.AppRepositories
import com.example.CallRecoder.data.db.AppDatabaseHelper
import com.example.CallRecoder.data.model.SmsLog
import com.example.CallRecoder.util.AppPreferences
import com.example.CallRecoder.util.NetworkHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Polls GET /api/v1/sms via Retrofit (same stack as contacts sync).
 */
object SmsWebSocketManager {

    private const val TAG = "SmsWebSocket"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var appContext: Context? = null
    private var pollJob: Job? = null

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    fun start(context: Context) {
        appContext = context.applicationContext
        _connected.value = false
        startPolling()
    }

    fun stop() {
        pollJob?.cancel()
        pollJob = null
        _connected.value = false
    }

    private fun startPolling() {
        pollJob?.cancel()
        pollJob = scope.launch {
            Log.i(TAG, "SMS monitor started (GET /api/v1/sms every 12s)")
            while (isActive) {
                pollOnce()
                delay(12_000)
            }
        }
    }

    private suspend fun pollOnce() {
        try {
            val ctx = appContext ?: return
            val prefs = AppPreferences.get(ctx)
            if (!prefs.backupSyncEnabled) return

            if (!NetworkHelper.isOnWifi(ctx)) {
                _connected.value = false
                Log.w(TAG, "WiFi required for ${ServerUrl.httpBase(ctx)} — turn on WiFi (same as PC)")
                return
            }

            if (!SmsRemoteSync.healthOk(ctx)) {
                _connected.value = false
                Log.w(TAG, "Server down or wrong IP — check python run.py & 192.168.1.36")
                return
            }

            _connected.value = true
            val remote = SmsRemoteSync.fetchSmsList(ctx, limit = 500)
            Log.i(TAG, "GET sms → ${remote.size} from server")
            if (remote.isEmpty()) return

            AppRepositories.init(ctx)
            val db = AppDatabaseHelper.getInstance(ctx)
            var imported = 0
            for (item in remote) {
                if (!db.smsExists(item.sender, item.timestamp)) {
                    db.insertSmsLog(
                        SmsLog(sender = item.sender, message = item.message, timestamp = item.timestamp)
                    )
                    imported++
                }
            }
            if (imported > 0) {
                AppRepositories.sms.refresh()
                Log.i(TAG, "Imported $imported new SMS from server")
            }
        } catch (e: Exception) {
            Log.e(TAG, "poll failed", e)
            _connected.value = false
        }
    }
}
