package com.example.CallRecoder.data.remote

import android.content.Context
import com.example.CallRecoder.util.AppPreferences

object ServerUrl {

    fun httpBase(context: Context): String {
        val prefs = AppPreferences.get(context.applicationContext)
        val raw = SyncDefaults.resolveBaseUrl(context, prefs.backupBaseUrl)
        return if (raw.endsWith("/")) raw else "$raw/"
    }

    fun webSocketSmsUrl(context: Context): String {
        val http = httpBase(context).trimEnd('/')
        val ws = http.replace("https://", "wss://").replace("http://", "ws://")
        return "$ws/api/v1/sms/ws"
    }
}
