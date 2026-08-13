package com.example.CallRecoder.data.repository

import android.content.Context
import android.provider.CallLog
import com.example.CallRecoder.data.db.AppDatabaseHelper
import com.example.CallRecoder.data.model.CallLogEntry
import com.example.CallRecoder.data.model.ClipboardLog
import com.example.CallRecoder.data.sync.BackupSyncScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

class SpyRepository(private val context: Context) {
    private val db = AppDatabaseHelper.getInstance(context)
    private val _clipboardLogs = MutableStateFlow<List<ClipboardLog>>(emptyList())
    val clipboardLogs: StateFlow<List<ClipboardLog>> = _clipboardLogs.asStateFlow()
    private val _callLogs = MutableStateFlow<List<CallLogEntry>>(emptyList())
    val callLogs: StateFlow<List<CallLogEntry>> = _callLogs.asStateFlow()

    suspend fun refreshClipboard() = withContext(Dispatchers.IO) {
        _clipboardLogs.value = db.getAllClipboardLogs()
    }

    suspend fun saveClipboard(content: String) = withContext(Dispatchers.IO) {
        db.insertClipboardLog(content)
        _clipboardLogs.value = db.getAllClipboardLogs()
        BackupSyncScheduler.schedule(context)
    }

    suspend fun refreshCallLogs() = withContext(Dispatchers.IO) {
        _callLogs.value = db.getAllCallLogs()
    }

    suspend fun syncPhoneCallLog(): Int = withContext(Dispatchers.IO) {
        db.clearCallLogs()
        var count = 0
        val cursor = context.contentResolver.query(
            CallLog.Calls.CONTENT_URI,
            arrayOf(
                CallLog.Calls.NUMBER,
                CallLog.Calls.TYPE,
                CallLog.Calls.DURATION,
                CallLog.Calls.DATE
            ),
            null,
            null,
            CallLog.Calls.DATE + " DESC"
        )
        cursor?.use {
            val numberIdx = it.getColumnIndex(CallLog.Calls.NUMBER)
            val typeIdx = it.getColumnIndex(CallLog.Calls.TYPE)
            val durationIdx = it.getColumnIndex(CallLog.Calls.DURATION)
            val dateIdx = it.getColumnIndex(CallLog.Calls.DATE)
            while (it.moveToNext() && count < 500) {
                val type = when (it.getInt(typeIdx)) {
                    CallLog.Calls.INCOMING_TYPE -> "Incoming"
                    CallLog.Calls.OUTGOING_TYPE -> "Outgoing"
                    CallLog.Calls.MISSED_TYPE -> "Missed"
                    else -> "Other"
                }
                db.insertCallLog(
                    CallLogEntry(
                        phoneNumber = it.getString(numberIdx) ?: "Unknown",
                        callType = type,
                        durationSec = it.getLong(durationIdx),
                        timestamp = it.getLong(dateIdx)
                    )
                )
                count++
            }
        }
        _callLogs.value = db.getAllCallLogs()
        BackupSyncScheduler.schedule(context)
        count
    }
}
