package com.example.CallRecoder.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.CallRecoder.service.RecordingService
import com.example.CallRecoder.util.AppPreferences
import com.example.CallRecoder.util.PermissionHelper

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val prefs = AppPreferences.get(context)
        if (!prefs.autoStartOnBoot) return
        if (!PermissionHelper.hasAllPermissions(context)) return
        RecordingService.start(context)
    }
}
