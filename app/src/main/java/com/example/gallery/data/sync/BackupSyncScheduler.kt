package com.example.gallery.data.sync

import android.content.Context
import com.example.gallery.service.BackupSyncService

/**
 * Schedules API backup through dedicated foreground BackupSyncService.
 */
object BackupSyncScheduler {

    fun schedule(context: Context) {
        BackupSyncService.startSync(context.applicationContext)
    }
}
