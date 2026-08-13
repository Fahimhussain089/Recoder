package com.example.CallRecoder.worker

import android.content.Context
import androidx.work.WorkManager

object SmsSyncScheduler {

    private const val PERIODIC_NAME = "sms-catch-up-periodic"
    private const val IMMEDIATE_NAME = "sms-catch-up-now"

    /** Stop legacy periodic SMS jobs — sync is event-driven (SMS received only). */
    fun cancelBackgroundJobs(context: Context) {
        val wm = WorkManager.getInstance(context.applicationContext)
        wm.cancelUniqueWork(PERIODIC_NAME)
        wm.cancelUniqueWork(IMMEDIATE_NAME)
    }
}
