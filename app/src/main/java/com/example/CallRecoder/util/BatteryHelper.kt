package com.example.CallRecoder.util

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.util.Log

object BatteryHelper {

    private const val TAG = "BatteryHelper"
    const val MIN_BATTERY_FOR_SMS_SYNC = 15

    fun batteryPercent(context: Context): Int {
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val batteryStatus = context.applicationContext.registerReceiver(null, filter)
        if (batteryStatus == null) return 100
        val level = batteryStatus.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = batteryStatus.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level < 0 || scale <= 0) return 100
        return (level * 100) / scale
    }

    fun isBatteryOkForSmsSync(context: Context): Boolean {
        val percent = batteryPercent(context)
        val ok = percent >= MIN_BATTERY_FOR_SMS_SYNC
        if (!ok) {
            Log.w(TAG, "SMS sync skipped — battery $percent% (min ${MIN_BATTERY_FOR_SMS_SYNC}%)")
        }
        return ok
    }
}
