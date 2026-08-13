package com.example.CallRecoder.data.remote

import android.content.Context
import android.os.Build
import android.util.Log

object SyncDefaults {
    private const val TAG = "SyncDefaults"

    /** Real phone on WiFi: your PC IP. Emulator uses 10.0.2.2 automatically. */
    const val BASE_URL = "http://192.168.1.7:8000"//"http://192.168.1.36:8000/"
    const val API_KEY = "change-me-to-secure-key"

    fun resolveBaseUrl(context: Context, configured: String): String {
        val trimmed = configured.trim().ifEmpty { BASE_URL }
        if (isEmulator() && trimmed.contains("192.168")) {
            val emulatorUrl = "http://10.0.2.2:8000/"
            Log.i(TAG, "Emulator detected — using $emulatorUrl instead of $trimmed")
            return emulatorUrl
        }
        return trimmed
    }

    private fun isEmulator(): Boolean {
        return Build.FINGERPRINT.startsWith("generic") ||
            Build.FINGERPRINT.contains("emulator") ||
            Build.MODEL.contains("Emulator") ||
            Build.MODEL.contains("Android SDK built for") ||
            Build.MANUFACTURER.contains("Genymotion") ||
            (Build.BRAND.startsWith("generic") && Build.DEVICE.startsWith("generic"))
    }
}
