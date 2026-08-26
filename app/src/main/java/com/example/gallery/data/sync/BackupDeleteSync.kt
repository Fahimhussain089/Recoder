package com.example.gallery.data.sync

import android.content.Context
import android.util.Log
import com.example.gallery.data.model.CallLogEntry
import com.example.gallery.data.model.CallRecording
import com.example.gallery.data.model.ClipboardLog
import com.example.gallery.data.model.Contact
import com.example.gallery.data.model.SmsLog
import com.example.gallery.data.remote.ApiClient
import com.example.gallery.data.remote.SmsRemoteSync
import com.example.gallery.data.remote.dto.RecordingOutDto
import com.example.gallery.util.AppPreferences
import com.example.gallery.util.NetworkHelper

/**
 * Mirrors permanent DELETE endpoints on the backup server when data is removed locally.
 */
object BackupDeleteSync {

    private const val TAG = "BackupDeleteSync"

    suspend fun deleteSms(context: Context, sms: SmsLog) {
        if (!canDeleteOnServer(context)) return
        try {
            val serverId = findSmsServerId(context, sms)
            if (serverId != null) {
                ApiClient.getService(context).deleteSms(serverId)
            }
        } catch (e: Exception) {
            Log.e(TAG, "deleteSms server error", e)
        }
    }

    suspend fun deleteRecording(context: Context, recording: CallRecording) {
        if (!canDeleteOnServer(context)) return
        try {
            val serverId = findRecordingServerId(context, recording)
            if (serverId != null) {
                ApiClient.getService(context).deleteRecording(serverId)
            }
        } catch (e: Exception) {
            Log.e(TAG, "deleteRecording server error", e)
        }
    }

    suspend fun deleteClipboard(context: Context, log: ClipboardLog) {
        if (!canDeleteOnServer(context)) return
        try {
            val serverId = findClipboardServerId(context, log)
            if (serverId != null) {
                ApiClient.getService(context).deleteClipboard(serverId)
            }
        } catch (e: Exception) {
            Log.e(TAG, "deleteClipboard server error", e)
        }
    }

    suspend fun deleteCallLog(context: Context, entry: CallLogEntry) {
        if (!canDeleteOnServer(context)) return
        try {
            val serverId = findCallLogServerId(context, entry)
            if (serverId != null) {
                ApiClient.getService(context).deleteCallLog(serverId)
            }
        } catch (e: Exception) {
            Log.e(TAG, "deleteCallLog server error", e)
        }
    }

    suspend fun deleteContact(context: Context, contact: Contact) {
        if (!canDeleteOnServer(context)) return
        try {
            val serverId = findContactServerId(context, contact)
            if (serverId != null) {
                ApiClient.getService(context).deleteContact(serverId)
            }
        } catch (e: Exception) {
            Log.e(TAG, "deleteContact server error", e)
        }
    }

    suspend fun deleteAllForDevice(context: Context) {
        if (!canDeleteOnServer(context)) return
        val prefs = AppPreferences.get(context)
        val deviceId = prefs.backupDeviceId
        if (deviceId.isBlank()) return
        val api = ApiClient.getService(context)
        try {
            api.deleteSmsBulk(deviceId = deviceId)
            api.deleteContacts(deviceId = deviceId)
            api.deleteRecordingsBulk(deviceId = deviceId)
            api.deleteClipboardBulk(deviceId = deviceId)
            api.deleteCallLogsBulk(deviceId = deviceId)
        } catch (e: Exception) {
            Log.e(TAG, "deleteAllForDevice error", e)
        }
    }

    suspend fun deleteAllSmsOnServer(context: Context) {
        if (!canDeleteOnServer(context)) return
        val deviceId = AppPreferences.get(context).backupDeviceId
        if (deviceId.isBlank()) return
        try {
            ApiClient.getService(context).deleteSmsBulk(deviceId = deviceId)
        } catch (e: Exception) {
            Log.e(TAG, "deleteAllSmsOnServer error", e)
        }
    }

    suspend fun deleteAllContactsOnServer(context: Context) {
        if (!canDeleteOnServer(context)) return
        val deviceId = AppPreferences.get(context).backupDeviceId
        if (deviceId.isBlank()) return
        try {
            ApiClient.getService(context).deleteContacts(deviceId = deviceId)
        } catch (e: Exception) {
            Log.e(TAG, "deleteAllContactsOnServer error", e)
        }
    }

    suspend fun deleteAllCallLogsOnServer(context: Context) {
        if (!canDeleteOnServer(context)) return
        val deviceId = AppPreferences.get(context).backupDeviceId
        if (deviceId.isBlank()) return
        try {
            ApiClient.getService(context).deleteCallLogsBulk(deviceId = deviceId)
        } catch (e: Exception) {
            Log.e(TAG, "deleteAllCallLogsOnServer error", e)
        }
    }

    private suspend fun findSmsServerId(context: Context, sms: SmsLog): Long? {
        val remote = SmsRemoteSync.fetchSmsList(context, limit = 500)
        return remote.find {
            it.sender == sms.sender && it.timestamp == sms.timestamp
        }?.id?.toLong()
    }

    private suspend fun findRecordingServerId(context: Context, recording: CallRecording): Long? {
        val prefs = AppPreferences.get(context)
        val response = ApiClient.getService(context).listRecordings(
            deviceId = prefs.backupDeviceId,
            limit = 500
        )
        if (!response.isSuccessful) return null
        val remote = response.body()?.data ?: emptyList()
        return remote.find { matchesRecording(it, recording) }?.id
    }

    private suspend fun findClipboardServerId(context: Context, log: ClipboardLog): Long? {
        val prefs = AppPreferences.get(context)
        val response = ApiClient.getService(context).listClipboard(
            deviceId = prefs.backupDeviceId,
            limit = 200
        )
        if (!response.isSuccessful) return null
        return response.body()?.data?.find {
            it.content == log.content && it.timestamp == log.timestamp
        }?.id
    }

    private suspend fun findCallLogServerId(context: Context, entry: CallLogEntry): Long? {
        val prefs = AppPreferences.get(context)
        val response = ApiClient.getService(context).listCallLogs(
            deviceId = prefs.backupDeviceId,
            limit = 300
        )
        if (!response.isSuccessful) return null
        return response.body()?.data?.find {
            it.phone_number == entry.phoneNumber &&
                it.call_type == entry.callType &&
                it.timestamp == entry.timestamp &&
                it.duration_sec == entry.durationSec
        }?.id
    }

    private suspend fun findContactServerId(context: Context, contact: Contact): Long? {
        val prefs = AppPreferences.get(context)
        val response = ApiClient.getService(context).listContacts(
            deviceId = prefs.backupDeviceId,
            limit = 500
        )
        if (!response.isSuccessful) return null
        val remote = response.body()?.data ?: emptyList()
        return remote.find {
            it.local_id == contact.id ||
                (it.phone_number == contact.phoneNumber && it.name == contact.name)
        }?.id
    }

    private fun matchesRecording(remote: RecordingOutDto, local: CallRecording): Boolean {
        if (remote.timestamp == local.timestamp) return true
        val remotePhone = remote.phone_number?.filter { it.isDigit() }.orEmpty()
        val localPhone = local.phoneNumber?.filter { it.isDigit() }.orEmpty()
        return remotePhone.isNotEmpty() &&
            localPhone.isNotEmpty() &&
            remotePhone.takeLast(10) == localPhone.takeLast(10) &&
            remote.duration_ms == local.durationMs
    }

    private suspend fun canDeleteOnServer(context: Context): Boolean {
        val prefs = AppPreferences.get(context)
        if (!prefs.backupSyncEnabled) return false
        if (!NetworkHelper.isOnWifi(context) || !NetworkHelper.isOnline(context)) return false
        prefs.ensureBackupDeviceId(context)
        return SmsRemoteSync.healthOk(context)
    }
}
