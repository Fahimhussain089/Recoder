package com.example.CallRecoder.util

import android.app.ActivityManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.CallRecoder.service.BackupSyncService
import com.example.CallRecoder.service.RecordingService

object NetworkHelper {

    private const val TAG = "NetworkHelper"

    fun isOnline(context: Context): Boolean {
        val cm = context.applicationContext.getSystemService(ConnectivityManager::class.java)
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        val hasTransport = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        return hasTransport && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /** Local PC server (192.168.x.x) only reachable on WiFi, not mobile data. */
    fun isOnWifi(context: Context): Boolean {
        val cm = context.applicationContext.getSystemService(ConnectivityManager::class.java)
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    fun isVpnActive(context: Context): Boolean {
        val cm = context.applicationContext.getSystemService(ConnectivityManager::class.java)
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
    }

    fun isAppInForeground(context: Context): Boolean {
        val am = context.applicationContext.getSystemService(ActivityManager::class.java)
            ?: return false
        val pkg = context.packageName
        return am.runningAppProcesses?.any { process ->
            process.processName == pkg &&
                process.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
        } == true
    }

    fun canUseNetwork(context: Context): Boolean {
        if (!isOnline(context)) return false
        return RecordingService.isForegroundActive ||
            BackupSyncService.isForegroundForSync ||
            isAppInForeground(context)
    }

    fun logNetworkState(context: Context) {
        val cm = context.applicationContext.getSystemService(ConnectivityManager::class.java)
        val network = cm?.activeNetwork
        val caps = network?.let { cm.getNetworkCapabilities(it) }
        Log.i(
            TAG,
            "network=$network online=${isOnline(context)} wifi=${isOnWifi(context)} " +
                "vpn=${isVpnActive(context)} recordingFg=${RecordingService.isForegroundActive} " +
                "syncFg=${BackupSyncService.isForegroundForSync} appFg=${isAppInForeground(context)}"
        )
        if (isVpnActive(context)) {
            Log.w(TAG, "VPN active — local server 192.168.x.x often fails. Turn off VPN for backup.")
        }
        if (!isOnWifi(context)) {
            Log.w(TAG, "Not on WiFi — phone cannot reach PC at 192.168.1.36 on mobile data.")
        }
    }
}
