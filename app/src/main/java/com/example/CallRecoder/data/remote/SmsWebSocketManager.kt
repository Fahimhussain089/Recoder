package com.example.CallRecoder.data.remote

import android.content.Context
import android.util.Log
import com.example.CallRecoder.data.AppRepositories
import com.example.CallRecoder.data.db.AppDatabaseHelper
import com.example.CallRecoder.data.model.SmsLog
import com.example.CallRecoder.util.AppPreferences
import com.example.CallRecoder.util.BatteryHelper
import com.example.CallRecoder.util.NetworkHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Pulls server SMS into local DB only when app UI is open — no background polling.
 */
object SmsWebSocketManager {

    private const val TAG = "SmsWebSocket"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var appContext: Context? = null
    private var pollJob: Job? = null

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    /** One-time fetch when app opens — not a background loop. */
    fun start(context: Context) {
        appContext = context.applicationContext
        pollJob?.cancel()
        pollJob = scope.launch {
            pollOnce()
        }
    }

    fun stop() {
        pollJob?.cancel()
        pollJob = null
        _connected.value = false
    }

    fun refresh() {
        val ctx = appContext
        if (ctx == null) return
        scope.launch { pollOnce() }
    }

    private suspend fun pollOnce() {
        try {
            val ctx = appContext ?: return
            val prefs = AppPreferences.get(ctx)
            if (!prefs.backupSyncEnabled) return
            if (!BatteryHelper.isBatteryOkForSmsSync(ctx)) return

            if (!NetworkHelper.isOnWifi(ctx)) {
                _connected.value = false
                return
            }

            if (!SmsRemoteSync.healthOk(ctx)) {
                _connected.value = false
                return
            }

            _connected.value = true
            val remote = SmsRemoteSync.fetchSmsList(ctx, limit = 100)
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
                Log.i(TAG, "UI refresh: $imported SMS from server")
            }
        } catch (e: Exception) {
            Log.e(TAG, "poll failed", e)
            _connected.value = false
        }
    }
}
