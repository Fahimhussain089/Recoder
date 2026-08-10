package com.example.CallRecoder.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.CallRecoder.data.model.CallRecording
import com.example.CallRecoder.data.model.Contact
import com.example.CallRecoder.data.model.SmsLog
import com.example.CallRecoder.data.repository.ContactRepository
import com.example.CallRecoder.data.repository.RecordingRepository
import com.example.CallRecoder.data.repository.SmsRepository
import com.example.CallRecoder.service.RecordingService
import com.example.CallRecoder.util.PermissionHelper
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application
    private val contactRepository = ContactRepository(app)
    private val recordingRepository = RecordingRepository(app)
    private val smsRepository = SmsRepository(app)

    val serviceState: StateFlow<RecordingService.ServiceState> = RecordingService.serviceState
    val contacts: StateFlow<List<Contact>> = contactRepository.contacts
    val recordings: StateFlow<List<CallRecording>> = recordingRepository.recordings
    val smsLogs: StateFlow<List<SmsLog>> = smsRepository.smsLogs
    val contactCount: StateFlow<Int> = contactRepository.count
    val recordingCount: StateFlow<Int> = recordingRepository.count
    val smsCount: StateFlow<Int> = smsRepository.count

    init {
        viewModelScope.launch {
            contactRepository.refresh()
            recordingRepository.refresh()
            smsRepository.refresh()
        }
    }

    fun hasAllPermissions(): Boolean = PermissionHelper.hasAllPermissions(app)

    fun missingPermissions(): List<String> = PermissionHelper.missingPermissions(app)

    fun startService() {
        RecordingService.start(app)
    }

    fun startManualRecording() {
        RecordingService.startManualRecording(app)
    }

    fun stopRecording() {
        RecordingService.stopRecording(app)
    }

    fun syncContacts() {
        RecordingService.syncContacts(app)
        viewModelScope.launch {
            contactRepository.syncContacts()
        }
    }

    fun setFlipEnabled(enabled: Boolean) {
        RecordingService.setFlipEnabled(app, enabled)
    }

    fun deleteRecording(id: Long) {
        viewModelScope.launch {
            recordingRepository.deleteRecording(id)
        }
    }

    fun refreshSmsLogs() {
        viewModelScope.launch {
            smsRepository.refresh()
        }
    }
}
