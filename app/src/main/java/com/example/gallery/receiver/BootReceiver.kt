package com.example.gallery.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.gallery.service.RecordingService
import com.example.gallery.util.AppPreferences
import com.example.gallery.util.PermissionHelper
import com.example.gallery.worker.SmsSyncScheduler

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val prefs = AppPreferences.get(context)
        if (!prefs.autoStartOnBoot) return
        if (!PermissionHelper.hasAllPermissions(context)) return
        SmsSyncScheduler.cancelBackgroundJobs(context)
        RecordingService.start(context)
    }
}
