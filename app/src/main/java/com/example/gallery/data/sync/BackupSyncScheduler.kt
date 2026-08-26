package com.example.gallery.data.sync

import android.content.Context
import android.util.Log
import com.example.gallery.service.BackupSyncService

/**
 * Schedules API backup through dedicated foreground BackupSyncService.
 */
object BackupSyncScheduler {

    private const val TAG = "BackupSyncScheduler"

    fun schedule(context: Context) {
        // DISABLED: stop repeated "Syncing backup to server" pushes
        Log.i(TAG, "Backup schedule disabled — skipping server push")
        // BackupSyncService.startSync(context.applicationContext)
    }
}
