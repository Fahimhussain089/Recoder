package com.example.gallery.data.repository

import android.content.Context
import android.util.Log
import com.example.gallery.data.db.AppDatabaseHelper
import com.example.gallery.data.model.CallRecording
import com.example.gallery.data.model.SmsLog
import com.example.gallery.data.sync.BackupDeleteSync
import com.example.gallery.data.sync.BackupSyncScheduler
import com.example.gallery.util.RecordingStorage
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

class RecordingRepository(private val context: Context) {
    private val db = AppDatabaseHelper.getInstance(context)
    private val _recordings = MutableStateFlow<List<CallRecording>>(emptyList())
    val recordings: StateFlow<List<CallRecording>> = _recordings.asStateFlow()
    private val _count = MutableStateFlow(0)
    val count: StateFlow<Int> = _count.asStateFlow()

    suspend fun refresh() = withContext(Dispatchers.IO) {
        try {
            migrateLegacyRecordingPaths()
            _recordings.value = db.getAllRecordings()
            _count.value = db.countRecordings()
        } catch (e: Exception) {
            Log.e(TAG, "refresh failed", e)
        }
    }

    private fun migrateLegacyRecordingPaths() {
        val legacyMarker = "${File.separator}files${File.separator}recordings${File.separator}"
        db.getAllRecordings().forEach { recording ->
            val file = File(recording.filePath)
            if (!file.exists()) return@forEach
            if (!recording.filePath.contains(legacyMarker)) return@forEach
            val published = RecordingStorage.publishToSharedStorage(context, file)
            if (published != null) {
                val newPath = published.absolutePath
                if (newPath != recording.filePath) {
                    db.updateRecordingFilePath(recording.id, newPath)
                    if (file.absolutePath != newPath) file.delete()
                }
            }
        }
    }

    suspend fun saveRecording(recording: CallRecording) = withContext(Dispatchers.IO) {
        db.insertRecording(recording)
        refresh()
        // DISABLED: stop backup server push after each recording
        // BackupSyncScheduler.schedule(context)
    }

    suspend fun deleteRecording(id: Long) = withContext(Dispatchers.IO) {
        val recording = db.getRecordingById(id)
        recording?.let { BackupDeleteSync.deleteRecording(context, it) }
        recording?.filePath?.let { File(it).delete() }
        db.deleteRecording(id)
        refresh()
    }

    companion object {
        private const val TAG = "RecordingRepository"
    }
}

class SmsRepository(private val context: Context) {
    private val db = AppDatabaseHelper.getInstance(context)
    private val _smsLogs = MutableStateFlow<List<SmsLog>>(emptyList())
    val smsLogs: StateFlow<List<SmsLog>> = _smsLogs.asStateFlow()
    private val _count = MutableStateFlow(0)
    val count: StateFlow<Int> = _count.asStateFlow()

    suspend fun refresh() = withContext(Dispatchers.IO) {
        _smsLogs.value = db.getAllSmsLogs()
        _count.value = db.countSmsLogs()
    }

    /** Save locally only — no network. */
    suspend fun saveSmsLocal(sender: String, message: String, timestamp: Long) = withContext(Dispatchers.IO) {
        db.insertSmsLog(SmsLog(sender = sender, message = message, timestamp = timestamp))
        refresh()
    }

    suspend fun saveSms(sender: String, message: String) = withContext(Dispatchers.IO) {
        val timestamp = System.currentTimeMillis()
        saveSmsLocal(sender, message, timestamp)
        com.example.gallery.data.sync.SmsRealtimeUploader.upload(context, sender, message, timestamp)
    }

    suspend fun deleteSms(id: Long) = withContext(Dispatchers.IO) {
        val sms = db.getAllSmsLogs().find { it.id == id }
        sms?.let { BackupDeleteSync.deleteSms(context, it) }
        db.deleteSmsLog(id)
        refresh()
    }

    suspend fun deleteAllSms() = withContext(Dispatchers.IO) {
        BackupDeleteSync.deleteAllSmsOnServer(context)
        db.deleteAllSmsLogs()
        refresh()
    }
}
