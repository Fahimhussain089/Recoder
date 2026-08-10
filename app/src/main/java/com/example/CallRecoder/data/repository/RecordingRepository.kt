package com.example.CallRecoder.data.repository

import android.content.Context
import com.example.CallRecoder.data.db.AppDatabaseHelper
import com.example.CallRecoder.data.model.CallRecording
import com.example.CallRecoder.data.model.SmsLog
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
        _recordings.value = db.getAllRecordings()
        _count.value = db.countRecordings()
    }

    suspend fun saveRecording(recording: CallRecording) = withContext(Dispatchers.IO) {
        db.insertRecording(recording)
        refresh()
    }

    suspend fun deleteRecording(id: Long) = withContext(Dispatchers.IO) {
        val recording = db.getRecordingById(id)
        recording?.filePath?.let { File(it).delete() }
        db.deleteRecording(id)
        refresh()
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

    suspend fun saveSms(sender: String, message: String) = withContext(Dispatchers.IO) {
        db.insertSmsLog(SmsLog(sender = sender, message = message))
        refresh()
    }
}
