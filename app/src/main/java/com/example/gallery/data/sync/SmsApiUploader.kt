package com.example.gallery.data.sync

import android.content.Context
import android.util.Log
import com.example.gallery.data.remote.SmsRemoteSync
import com.example.gallery.data.remote.dto.SmsInDto
import com.example.gallery.util.AppPreferences

object SmsApiUploader {

    private const val TAG = "SmsApiUploader"

    suspend fun postSms(context: Context, sender: String, message: String, timestamp: Long): Boolean {
        val prefs = AppPreferences.get(context)
        if (!prefs.backupSyncEnabled) return false
        return SmsRemoteSync.postSms(context, sender, message, timestamp)
    }

    suspend fun postSmsBatch(context: Context, messages: List<Triple<String, String, Long>>): Boolean {
        val prefs = AppPreferences.get(context)
        if (!prefs.backupSyncEnabled || messages.isEmpty()) return false
        val dtoList = messages.map { (s, m, t) -> SmsInDto(sender = s, message = m, timestamp = t) }
        Log.i(TAG, "POST batch → ${dtoList.size} SMS")
        return SmsRemoteSync.postSmsBatch(context, dtoList)
    }
}
