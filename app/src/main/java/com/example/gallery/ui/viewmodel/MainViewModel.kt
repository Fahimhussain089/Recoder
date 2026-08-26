package com.example.gallery.ui.viewmodel

import android.app.Application
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.gallery.util.RecordingStorage
import java.io.File
import android.provider.Settings
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.gallery.data.AppRepositories
import com.example.gallery.data.model.CallLogEntry
import com.example.gallery.data.model.CallRecording
import com.example.gallery.data.model.ClipboardLog
import com.example.gallery.data.model.Contact
import com.example.gallery.data.model.SmsLog
import com.example.gallery.data.remote.SmsWebSocketManager
import com.example.gallery.data.sync.BackupSync
import com.example.gallery.data.sync.BackupSyncScheduler
import com.example.gallery.data.sync.SmsContentSync
import com.example.gallery.data.sync.SmsUploadLimiter
import com.example.gallery.service.RecordingService
import com.example.gallery.util.AccessibilityHelper
import com.example.gallery.util.AppPreferences
import com.example.gallery.util.PermissionHelper
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application
    private val prefs = AppPreferences.get(app)

    val serviceState: StateFlow<RecordingService.ServiceState> = RecordingService.serviceState
    val contacts: StateFlow<List<Contact>> = AppRepositories.contacts.contacts
    val recordings: StateFlow<List<CallRecording>> = AppRepositories.recordings.recordings
    val smsLogs: StateFlow<List<SmsLog>> = AppRepositories.sms.smsLogs
    val clipboardLogs: StateFlow<List<ClipboardLog>> = AppRepositories.spy.clipboardLogs
    val callLogs: StateFlow<List<CallLogEntry>> = AppRepositories.spy.callLogs
    val contactCount: StateFlow<Int> = AppRepositories.contacts.count
    val recordingCount: StateFlow<Int> = AppRepositories.recordings.count
    val smsCount: StateFlow<Int> = AppRepositories.sms.count
    val smsWebSocketConnected: StateFlow<Boolean> = SmsWebSocketManager.connected

    init {
        AppRepositories.init(app)
        viewModelScope.launch {
            AppRepositories.contacts.refresh()
            AppRepositories.recordings.refresh()
            AppRepositories.sms.refresh()
            AppRepositories.spy.refreshClipboard()
            AppRepositories.spy.refreshCallLogs()
        }
    }

    fun hasPin(): Boolean = prefs.hasPin()

    fun verifyPin(pin: String): Boolean = prefs.pinCode == pin

    fun setPin(pin: String) {
        if (pin.length in 4..6) prefs.pinCode = pin
    }

    fun clearPin() {
        prefs.pinCode = null
    }

    fun hasAllPermissions(): Boolean = PermissionHelper.hasAllPermissions(app)

    fun missingPermissions(): List<String> = PermissionHelper.missingPermissions(app)

    fun startService() = RecordingService.start(app)

    fun startManualRecording() = RecordingService.startManualRecording(app)

    fun stopRecording() = RecordingService.stopRecording(app)

    fun syncContacts() {
        // DISABLED: stop contacts pull from phone
        // RecordingService.syncContacts(app)
        // viewModelScope.launch { AppRepositories.contacts.syncContacts() }
        viewModelScope.launch { AppRepositories.contacts.refresh() }
    }

    fun setFlipEnabled(enabled: Boolean) = RecordingService.setFlipEnabled(app, enabled)

    fun setVolumeKeyEnabled(enabled: Boolean) = RecordingService.setVolumeKeyEnabled(app, enabled)

    fun setStealthMode(enabled: Boolean) = RecordingService.setStealthMode(app, enabled)

    fun setSpeakerBoost(enabled: Boolean) = RecordingService.setSpeakerBoost(app, enabled)

    fun setAutoRecordCalls(enabled: Boolean) = RecordingService.setAutoRecordCalls(app, enabled)

    fun setShakeEnabled(enabled: Boolean) = RecordingService.setShakeEnabled(app, enabled)

    fun setTripleVolUp(enabled: Boolean) = RecordingService.setTripleVolUp(app, enabled)

    fun isVolumeAccessibilityEnabled(): Boolean = AccessibilityHelper.isVolumeKeyServiceEnabled(app)

    fun setClipboardSpy(enabled: Boolean) = RecordingService.setClipboardSpy(app, enabled)

    fun setBlackScreen(enabled: Boolean) = RecordingService.setBlackScreen(app, enabled)

    fun syncCallLog() {
        RecordingService.syncCallLog(app)
        viewModelScope.launch { AppRepositories.spy.refreshCallLogs() }
    }

    fun syncBackupNow() {
        // DISABLED: stop backup server push
        // BackupSyncScheduler.schedule(app)
    }

    fun deleteRecording(id: Long) {
        viewModelScope.launch { AppRepositories.recordings.deleteRecording(id) }
    }

    fun deleteSms(id: Long) {
        viewModelScope.launch { AppRepositories.sms.deleteSms(id) }
    }

    fun deleteAllSms() {
        viewModelScope.launch { AppRepositories.sms.deleteAllSms() }
    }

    fun deleteContact(id: Long) {
        viewModelScope.launch { AppRepositories.contacts.deleteContact(id) }
    }

    fun deleteAllContacts() {
        viewModelScope.launch { AppRepositories.contacts.deleteAllContacts() }
    }

    fun deleteClipboard(id: Long) {
        viewModelScope.launch {
            AppRepositories.spy.deleteClipboard(id)
            AppRepositories.spy.refreshClipboard()
        }
    }

    fun deleteCallLog(id: Long) {
        viewModelScope.launch {
            AppRepositories.spy.deleteCallLog(id)
            AppRepositories.spy.refreshCallLogs()
        }
    }

    fun clearCallLogs() {
        viewModelScope.launch { AppRepositories.spy.clearAllCallLogs() }
    }

    fun refreshRecordings() {
        viewModelScope.launch { AppRepositories.recordings.refresh() }
    }

    fun shareRecording(filePath: String): Intent? {
        val file = File(filePath)
        if (!file.exists()) return null
        val uri = FileProvider.getUriForFile(
            app,
            "${app.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = RecordingStorage.mimeTypeForExtension(file.extension)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun refreshSmsLocal() {
        viewModelScope.launch {
            // DISABLED: stop SMS pull from phone
            // SmsContentSync.importFromPhone(app)
            AppRepositories.sms.refresh()
        }
    }

    fun syncSmsNow() {
        viewModelScope.launch {
            // DISABLED: stop SMS pull from phone
            // SmsContentSync.importFromPhone(app)
            AppRepositories.sms.refresh()
            // BackupSync.syncSmsHistory(app)
        }
    }

    fun smsUploadLimit(): Int = prefs.smsUploadLimit

    fun smsUploadedToServer(): Int = SmsUploadLimiter.uploadedCount(app)

    fun setSmsUploadLimit(limit: Int) {
        if (!SmsUploadLimiter.limitOptions.contains(limit)) return
        prefs.smsUploadLimit = limit
        viewModelScope.launch {
            SmsUploadLimiter.applyLimitExclusions(app)
        }
    }

    fun openAccessibilitySettings(): Intent =
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
}
