package com.example.CallRecoder.data.sync

import android.content.Context
import com.example.CallRecoder.service.BackupSyncService

/**
 * Schedules API backup through dedicated foreground BackupSyncService.
 */
object BackupSyncScheduler {

    fun schedule(context: Context) {
        BackupSyncService.startSync(context.applicationContext)
    }
}
