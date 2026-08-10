package com.example.CallRecoder.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.telephony.PhoneStateListener
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import androidx.core.app.NotificationCompat
import com.example.CallRecoder.MainActivity
import com.example.CallRecoder.R
import com.example.CallRecoder.RecoderApp
import com.example.CallRecoder.data.model.CallRecording
import com.example.CallRecoder.data.repository.ContactRepository
import com.example.CallRecoder.data.repository.RecordingRepository
import com.example.CallRecoder.recording.AudioRecorder
import com.example.CallRecoder.recording.RecordingTrigger
import com.example.CallRecoder.sensor.FlipDetector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class RecordingService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var audioRecorder: AudioRecorder
    private lateinit var recordingRepository: RecordingRepository
    private lateinit var contactRepository: ContactRepository
    private var flipDetector: FlipDetector? = null
    private var telephonyManager: TelephonyManager? = null
    private var phoneStateListener: PhoneStateListener? = null
    private var telephonyCallback: TelephonyCallback? = null
    private var currentPhoneNumber: String? = null
    private var currentTrigger: RecordingTrigger = RecordingTrigger.MANUAL
    private var callRecordingActive = false
    private var flipRecordingEnabled = true

    override fun onCreate() {
        super.onCreate()
        audioRecorder = AudioRecorder(this)
        recordingRepository = RecordingRepository(this)
        contactRepository = ContactRepository(this)
        telephonyManager = getSystemService(TelephonyManager::class.java)
        registerCallStateListener()
        startFlipDetector()
        updateState(isRecording = false, trigger = RecordingTrigger.MANUAL)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_MANUAL -> startRecording(RecordingTrigger.MANUAL, null)
            ACTION_STOP -> stopRecording()
            ACTION_TOGGLE_FLIP -> {
                flipRecordingEnabled = intent.getBooleanExtra(EXTRA_FLIP_ENABLED, flipRecordingEnabled)
                _serviceState.value = _serviceState.value.copy(flipEnabled = flipRecordingEnabled)
                updateNotification()
            }
            ACTION_SYNC_CONTACTS -> syncContacts()
        }
        startForeground(NOTIFICATION_ID, buildNotification())
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        flipDetector?.stop()
        unregisterCallStateListener()
        if (audioRecorder.isRecording) {
            stopRecording()
        }
        super.onDestroy()
    }

    private fun registerCallStateListener() {
        val manager = telephonyManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val callback = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                override fun onCallStateChanged(state: Int) {
                    handleCallState(state)
                }
            }
            telephonyCallback = callback
            manager.registerTelephonyCallback(mainExecutor, callback)
        } else {
            val listener = object : PhoneStateListener() {
                @Deprecated("Deprecated in Java")
                override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                    currentPhoneNumber = phoneNumber
                    handleCallState(state)
                }
            }
            phoneStateListener = listener
            @Suppress("DEPRECATION")
            manager.listen(listener, PhoneStateListener.LISTEN_CALL_STATE)
        }
    }

    private fun unregisterCallStateListener() {
        val manager = telephonyManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            telephonyCallback?.let { manager.unregisterTelephonyCallback(it) }
        } else {
            @Suppress("DEPRECATION")
            manager.listen(phoneStateListener, PhoneStateListener.LISTEN_NONE)
        }
    }

    private fun handleCallState(state: Int) {
        when (state) {
            TelephonyManager.CALL_STATE_OFFHOOK -> {
                if (!audioRecorder.isRecording) {
                    startRecording(RecordingTrigger.CALL, currentPhoneNumber)
                    callRecordingActive = true
                }
            }
            TelephonyManager.CALL_STATE_IDLE -> {
                if (callRecordingActive && audioRecorder.isRecording) {
                    stopRecording()
                }
                callRecordingActive = false
                currentPhoneNumber = null
            }
        }
    }

    private fun startFlipDetector() {
        flipDetector = FlipDetector(
            context = this,
            onFlipDetected = {
                if (flipRecordingEnabled && !audioRecorder.isRecording) {
                    startRecording(RecordingTrigger.FLIP, null)
                }
            },
            onRotationDetected = {
                if (flipRecordingEnabled && !audioRecorder.isRecording) {
                    startRecording(RecordingTrigger.ROTATION, null)
                }
            }
        ).also { it.start() }
    }

    private fun startRecording(trigger: RecordingTrigger, phoneNumber: String?) {
        if (audioRecorder.isRecording) return

        val file = audioRecorder.startRecording(phoneNumber)
        if (file == null) {
            updateState(isRecording = false, trigger = trigger, error = "Could not start recording")
            return
        }

        currentTrigger = trigger
        updateState(isRecording = true, trigger = trigger, phoneNumber = phoneNumber)
        updateNotification()
    }

    private fun stopRecording() {
        if (!audioRecorder.isRecording) return

        val result = audioRecorder.stopRecording()
        val trigger = currentTrigger
        val phoneNumber = currentPhoneNumber

        if (result != null) {
            serviceScope.launch {
                val contactName = phoneNumber?.let { contactRepository.findNameByNumber(it) }
                recordingRepository.saveRecording(
                    CallRecording(
                        filePath = result.filePath,
                        phoneNumber = phoneNumber,
                        contactName = contactName,
                        durationMs = result.durationMs,
                        audioSource = result.audioSource,
                        triggerType = trigger.label
                    )
                )
            }
        }

        updateState(isRecording = false, trigger = trigger, phoneNumber = phoneNumber)
        updateNotification()
    }

    private fun syncContacts() {
        serviceScope.launch {
            val count = contactRepository.syncContacts()
            _serviceState.value = _serviceState.value.copy(lastContactSyncCount = count)
        }
    }

    private fun updateState(
        isRecording: Boolean,
        trigger: RecordingTrigger,
        phoneNumber: String? = null,
        error: String? = null
    ) {
        _serviceState.value = ServiceState(
            isRecording = isRecording,
            trigger = trigger,
            phoneNumber = phoneNumber,
            flipEnabled = flipRecordingEnabled,
            error = error,
            lastContactSyncCount = _serviceState.value.lastContactSyncCount
        )
    }

    private fun updateNotification() {
        val notification = buildNotification()
        val manager = getSystemService(android.app.NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE
        )

        val status = if (audioRecorder.isRecording) {
            "Recording (${currentTrigger.label})"
        } else {
            "Monitoring calls & flip gestures"
        }

        return NotificationCompat.Builder(this, RecoderApp.NOTIFICATION_CHANNEL_ID)
            .setContentTitle(getString(R.string.app_name))
            .setContentText(status)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .build()
    }

    data class ServiceState(
        val isRecording: Boolean = false,
        val trigger: RecordingTrigger = RecordingTrigger.MANUAL,
        val phoneNumber: String? = null,
        val flipEnabled: Boolean = true,
        val error: String? = null,
        val lastContactSyncCount: Int = 0
    )

    companion object {
        const val ACTION_START_MANUAL = "com.example.CallRecoder.START_MANUAL"
        const val ACTION_STOP = "com.example.CallRecoder.STOP"
        const val ACTION_TOGGLE_FLIP = "com.example.CallRecoder.TOGGLE_FLIP"
        const val ACTION_SYNC_CONTACTS = "com.example.CallRecoder.SYNC_CONTACTS"
        const val EXTRA_FLIP_ENABLED = "flip_enabled"
        private const val NOTIFICATION_ID = 1001

        private val _serviceState = MutableStateFlow(ServiceState())
        val serviceState: StateFlow<ServiceState> = _serviceState.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, RecordingService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun startManualRecording(context: Context) {
            val intent = Intent(context, RecordingService::class.java).apply {
                action = ACTION_START_MANUAL
            }
            context.startService(intent)
        }

        fun stopRecording(context: Context) {
            val intent = Intent(context, RecordingService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        fun syncContacts(context: Context) {
            val intent = Intent(context, RecordingService::class.java).apply {
                action = ACTION_SYNC_CONTACTS
            }
            context.startService(intent)
        }

        fun setFlipEnabled(context: Context, enabled: Boolean) {
            val intent = Intent(context, RecordingService::class.java).apply {
                action = ACTION_TOGGLE_FLIP
                putExtra(EXTRA_FLIP_ENABLED, enabled)
            }
            context.startService(intent)
        }
    }
}
