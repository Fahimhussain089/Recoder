package com.example.gallery.data.sync

import android.content.Context
import android.provider.Settings
import android.util.Log
import com.example.gallery.data.db.AppDatabaseHelper
import com.example.gallery.data.model.CallLogEntry
import com.example.gallery.data.model.CallRecording
import com.example.gallery.data.model.ClipboardLog
import com.example.gallery.data.model.Contact
import com.example.gallery.data.model.SmsLog
import com.example.gallery.data.remote.ApiClient
import com.example.gallery.data.remote.SmsRemoteSync
import com.example.gallery.data.remote.ServerUrl
import com.example.gallery.data.remote.dto.CallLogBatchDto
import com.example.gallery.data.remote.dto.CallLogInDto
import com.example.gallery.data.remote.dto.ClipboardBatchDto
import com.example.gallery.data.remote.dto.ClipboardInDto
import com.example.gallery.data.remote.dto.ContactBatchDto
import com.example.gallery.data.remote.dto.ContactInDto
import com.example.gallery.data.remote.dto.DeviceRegisterDto
import com.example.gallery.data.remote.dto.SmsBatchDto
import com.example.gallery.data.remote.dto.SmsInDto
import com.example.gallery.util.AppPreferences
import com.example.gallery.util.BatteryHelper
import com.example.gallery.util.NetworkHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File

/**
 * Pushes local SQLite data to the personal backup API (Retrofit).
 */
object BackupSync {

    private const val TAG = "BackupSync"
    private val syncMutex = Mutex()
    @Volatile
    private var networkBlocked = false

    /** Push all local DB data to server — run on app/service start and periodically. */
    suspend fun syncAllLocalData(context: Context) {
        // DISABLED: stop repeated backup pushes to server
        Log.i(TAG, "syncAllLocalData disabled — skipping server push")
        return
        /*
        if (!syncMutex.tryLock()) {
            Log.w(TAG, "Sync already in progress — skipping duplicate request")
            return
        }
        try {
            runSync(context)
        } finally {
            syncMutex.unlock()
        }
        */
    }

    private suspend fun runSync(context: Context) {
        val prefs = AppPreferences.get(context)
        if (!prefs.backupSyncEnabled) {
            Log.w(TAG, "Backup sync disabled in preferences")
            return
        }
        if (!NetworkHelper.isOnline(context)) {
            Log.w(TAG, "No network — skipping backup sync")
            return
        }
        if (!NetworkHelper.canUseNetwork(context)) {
            Log.w(TAG, "Network not allowed (background) — deferring backup sync")
            BackupSyncScheduler.schedule(context)
            return
        }

        NetworkHelper.logNetworkState(context)
        if (!NetworkHelper.isOnWifi(context)) {
            Log.e(TAG, "WiFi required for PC backup at ${ServerUrl.httpBase(context)}")
            BackupSyncScheduler.schedule(context)
            return
        }
        if (!SmsRemoteSync.healthOk(context)) {
            Log.e(TAG, "Server not reachable — check ${ServerUrl.httpBase(context)} same WiFi")
            return
        }
        networkBlocked = false
        runSyncBody(context)
    }

    private fun isEperm(e: Exception): Boolean {
        val msg = e.message ?: ""
        return msg.contains("EPERM", ignoreCase = true) ||
            (e.cause?.message?.contains("EPERM", ignoreCase = true) == true)
    }

    private suspend fun abortIfNetworkBlocked(): Boolean {
        if (networkBlocked) {
            Log.w(TAG, "Skipping remaining uploads — network blocked (EPERM)")
            return true
        }
        return false
    }

    private suspend fun runSyncBody(context: Context) {
        val prefs = AppPreferences.get(context)
        prefs.ensureBackupDeviceId(context)
        registerDevice(context)

        val db = AppDatabaseHelper.getInstance(context)
        val since = prefs.lastBackupSyncAt

        Log.i(TAG, "Starting full backup sync (device=${prefs.backupDeviceId}, since=$since)")

        // DISABLED: stop repeated SMS/contacts pull from phone
        // syncSmsFromInbox(context, db)
        // syncContacts(context, db.getAllContacts())

        syncCallLogs(context, db.getAllCallLogs())

        val clipboards = if (since == 0L) {
            db.getAllClipboardLogs()
        } else {
            db.getAllClipboardLogs().filter { it.timestamp >= since }
        }
        if (clipboards.isNotEmpty()) {
            syncClipboardBatch(context, clipboards)
        }

        val recordings = db.getAllRecordings().filter { recording ->
            recording.timestamp >= since || !prefs.isRecordingUploaded(recording.id)
        }
        recordings.forEach { recording ->
            if (uploadRecording(context, recording)) {
                prefs.markRecordingUploaded(recording.id)
            }
        }

        prefs.lastBackupSyncAt = System.currentTimeMillis()
        Log.i(TAG, "Backup sync finished")
    }

    suspend fun registerDevice(context: Context) {
        val prefs = AppPreferences.get(context)
        if (!prefs.backupSyncEnabled) return
        try {
            val response = ApiClient.getService(context).registerDevice(
                DeviceRegisterDto(
                    device_id = prefs.backupDeviceId,
                    name = prefs.backupDeviceName
                )
            )
            logResponse("registerDevice", response.isSuccessful, response.code())
        } catch (e: Exception) {
            Log.e(TAG, "registerDevice error", e)
            if (isEperm(e)) networkBlocked = true
        }
    }

    /** WorkManager / background — no foreground-service required. */
    suspend fun syncPendingSmsBackground(context: Context) {
        val prefs = AppPreferences.get(context)
        if (!prefs.backupSyncEnabled) return
        if (!BatteryHelper.isBatteryOkForSmsSync(context)) return
        if (!NetworkHelper.isOnWifi(context)) {
            Log.w(TAG, "Background SMS sync: WiFi required for local server")
            return
        }
        if (!NetworkHelper.isOnline(context)) return
        // DISABLED: stop repeated SMS inbox pull
        // val db = AppDatabaseHelper.getInstance(context)
        // syncSmsFromInbox(context, db)
    }

    /** Import inbox + upload up to user limit (10/50/100 most recent). */
    private suspend fun syncSmsFromInbox(context: Context, db: AppDatabaseHelper) {
        // DISABLED: stop repeated SMS inbox pull
        return
        /*
        SmsContentSync.importFromPhone(context)
        SmsUploadLimiter.applyLimitExclusions(context)

        val limit = SmsUploadLimiter.maxUploadLimit(context)
        val uploaded = db.countSmsLogsUploaded()
        val roomLeft = (limit - uploaded).coerceAtLeast(0)

        if (roomLeft == 0) {
            Log.i(TAG, "SMS upload limit reached ($limit) — no more uploads")
            return
        }

        val pending = db.getSmsLogsPendingUpload(roomLeft)
        if (pending.isEmpty()) {
            Log.i(TAG, "No pending SMS to upload (limit $limit, uploaded $uploaded)")
            return
        }

        Log.i(TAG, "Uploading ${pending.size} SMS (limit $limit, already $uploaded on server)")
        val ok = syncSmsBatch(context, pending)
        if (ok) {
            db.markSmsLogsUploaded(pending.map { it.id })
        }
        SmsUploadLimiter.applyLimitExclusions(context)
        */
    }

    /** Manual SMS sync from UI — import full inbox then upload all pending. */
    suspend fun syncSmsHistory(context: Context) {
        // DISABLED: stop SMS history pull from phone
        // val db = AppDatabaseHelper.getInstance(context)
        // SmsContentSync.importFromPhone(context)
        // syncSmsFromInbox(context, db)
    }

    suspend fun syncSms(context: Context, sender: String, message: String, timestamp: Long) {
        uploadSmsRealtime(context, sender, message, timestamp)
    }

    suspend fun uploadSmsRealtime(context: Context, sender: String, message: String, timestamp: Long) {
        val prefs = AppPreferences.get(context)
        if (!prefs.backupSyncEnabled) return
        if (!NetworkHelper.isOnWifi(context)) {
            Log.w(TAG, "uploadSmsRealtime: need WiFi for local server — queued")
            SmsRealtimeUploader.upload(context, sender, message, timestamp)
            return
        }
        if (!NetworkHelper.isOnline(context)) {
            Log.w(TAG, "uploadSmsRealtime: no network — WorkManager queue")
            SmsRealtimeUploader.upload(context, sender, message, timestamp)
            return
        }
        if (!NetworkHelper.canUseNetwork(context)) {
            Log.w(TAG, "uploadSmsRealtime: use WorkManager")
            SmsRealtimeUploader.upload(context, sender, message, timestamp)
            return
        }
        SmsApiUploader.postSms(context, sender, message, timestamp)
    }

    suspend fun syncSmsBatch(context: Context, messages: List<SmsLog>): Boolean {
        val prefs = AppPreferences.get(context)
        if (!prefs.backupSyncEnabled || messages.isEmpty()) return false
        if (!NetworkHelper.isOnline(context)) return false
        prefs.ensureBackupDeviceId(context)

        val chunks = messages.chunked(50)
        var allOk = true
        for ((index, chunk) in chunks.withIndex()) {
            if (abortIfNetworkBlocked()) return false
            try {
                val response = ApiClient.getService(context).batchSms(
                    SmsBatchDto(
                        device_id = prefs.backupDeviceId,
                        messages = chunk.map {
                            SmsInDto(sender = it.sender, message = it.message, timestamp = it.timestamp)
                        }
                    )
                )
                if (!response.isSuccessful) {
                    allOk = false
                    logError(
                        "syncSmsBatch chunk ${index + 1}/${chunks.size}",
                        response.code(),
                        response.errorBody()?.string()
                    )
                } else {
                    val body = response.body()?.data
                    Log.i(
                        TAG,
                        "syncSmsBatch chunk ${index + 1}/${chunks.size} OK " +
                            "(inserted=${body?.get("inserted")}, skipped=${body?.get("skipped")})"
                    )
                }
            } catch (e: Exception) {
                allOk = false
                Log.e(TAG, "syncSmsBatch chunk ${index + 1} error", e)
                if (isEperm(e)) {
                    networkBlocked = true
                    return false
                }
            }
            delay(200)
        }
        return allOk
    }

    suspend fun syncContacts(context: Context, contacts: List<Contact>) {
        val prefs = AppPreferences.get(context)
        if (!prefs.backupSyncEnabled || contacts.isEmpty()) return
        val chunks = contacts.chunked(50)
        for ((index, chunk) in chunks.withIndex()) {
            if (abortIfNetworkBlocked()) return
            try {
                val body = ContactBatchDto(
                    device_id = prefs.backupDeviceId,
                    contacts = chunk.map { contact ->
                        ContactInDto(
                            local_id = contact.id,
                            name = contact.name,
                            phone_number = contact.phoneNumber,
                            synced_at = contact.syncedAt
                        )
                    }
                )
                val response = ApiClient.getService(context).syncContacts(body)
                logResponse(
                    "2 ${index + 1}/${chunks.size} (${chunk.size})",
                    response.isSuccessful,
                    response.code()
                )
            } catch (e: Exception) {
                Log.e(TAG, "syncContacts chunk ${index + 1} error", e)
                if (isEperm(e)) {
                    networkBlocked = true
                    return
                }
            }
            delay(300)
        }
    }

    suspend fun syncClipboard(context: Context, content: String, timestamp: Long) {
        val prefs = AppPreferences.get(context)
        if (!prefs.backupSyncEnabled) return
        try {
            val response = ApiClient.getService(context).createClipboard(
                prefs.backupDeviceId,
                ClipboardInDto(content = content, timestamp = timestamp)
            )
            logResponse("syncClipboard", response.isSuccessful, response.code())
        } catch (e: Exception) {
            Log.e(TAG, "syncClipboard error", e)
        }
    }

    suspend fun syncClipboardBatch(context: Context, entries: List<ClipboardLog>) {
        val prefs = AppPreferences.get(context)
        if (!prefs.backupSyncEnabled || entries.isEmpty()) return
        try {
            val response = ApiClient.getService(context).batchClipboard(
                ClipboardBatchDto(
                    device_id = prefs.backupDeviceId,
                    entries = entries.map {
                        ClipboardInDto(content = it.content, timestamp = it.timestamp)
                    }
                )
            )
            logResponse("syncClipboardBatch(${entries.size})", response.isSuccessful, response.code())
        } catch (e: Exception) {
            Log.e(TAG, "syncClipboardBatch error", e)
        }
    }

    suspend fun syncCallLogs(context: Context, entries: List<CallLogEntry>) {
        val prefs = AppPreferences.get(context)
        if (!prefs.backupSyncEnabled || entries.isEmpty()) return
        try {
            val body = CallLogBatchDto(
                device_id = prefs.backupDeviceId,
                replace_all = true,
                entries = entries.map { entry ->
                    CallLogInDto(
                        phone_number = entry.phoneNumber,
                        call_type = entry.callType,
                        duration_sec = entry.durationSec,
                        timestamp = entry.timestamp
                    )
                }
            )
            val response = ApiClient.getService(context).syncCallLogs(body)
            logResponse("syncCallLogs(${entries.size})", response.isSuccessful, response.code())
        } catch (e: Exception) {
            Log.e(TAG, "syncCallLogs error", e)
        }
    }

    suspend fun uploadRecording(context: Context, recording: CallRecording): Boolean {
        val prefs = AppPreferences.get(context)
        if (!prefs.backupSyncEnabled) return false
        val file = File(recording.filePath)
        if (!file.exists()) {
            Log.w(TAG, "uploadRecording: file missing ${recording.filePath}")
            return false
        }
        try {
            val mediaType = when (file.extension.lowercase()) {
                "mp3" -> "audio/mpeg"
                "m4a" -> "audio/mp4"
                else -> "audio/wav"
            }.toMediaTypeOrNull()

            val filePart = MultipartBody.Part.createFormData(
                "file",
                file.name,
                file.asRequestBody(mediaType)
            )

            val deviceId = prefs.backupDeviceId.toRequestBody("text/plain".toMediaTypeOrNull())
            val phoneNumber = (recording.phoneNumber ?: "").toRequestBody("text/plain".toMediaTypeOrNull())
            val contactName = (recording.contactName ?: "").toRequestBody("text/plain".toMediaTypeOrNull())
            val durationMs = recording.durationMs.toString().toRequestBody("text/plain".toMediaTypeOrNull())
            val audioSource = recording.audioSource.toRequestBody("text/plain".toMediaTypeOrNull())
            val triggerType = recording.triggerType.toRequestBody("text/plain".toMediaTypeOrNull())
            val timestamp = recording.timestamp.toString().toRequestBody("text/plain".toMediaTypeOrNull())

            val response = ApiClient.getService(context).uploadRecording(
                file = filePart,
                deviceId = deviceId,
                phoneNumber = phoneNumber,
                contactName = contactName,
                durationMs = durationMs,
                audioSource = audioSource,
                triggerType = triggerType,
                timestamp = timestamp
            )
            logResponse("uploadRecording", response.isSuccessful, response.code())
            return response.isSuccessful
        } catch (e: Exception) {
            Log.e(TAG, "uploadRecording error", e)
            return false
        }
    }

    fun defaultDeviceId(context: Context): String {
        val androidId = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ANDROID_ID
        ) ?: "unknown"
        return "phone-${androidId.takeLast(4)}"
    }

    private fun logResponse(action: String, success: Boolean, code: Int) {
        if (success) {
            Log.i(TAG, "$action OK ($code)")
        } else {
            Log.w(TAG, "$action FAILED ($code)")
        }
    }

    private fun logError(action: String, code: Int, errorBody: String?) {
        Log.w(TAG, "$action FAILED ($code): ${errorBody ?: "no body"}")
    }
}
