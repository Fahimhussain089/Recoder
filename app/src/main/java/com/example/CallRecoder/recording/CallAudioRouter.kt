package com.example.CallRecoder.recording

import android.content.Context
import android.media.AudioManager

class CallAudioRouter(private val context: Context) {
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private var speakerBoostApplied = false
    private var savedVoiceCallVolume = -1
    private var savedMusicVolume = -1

    fun applyForCallRecording() {
        try {
            @Suppress("DEPRECATION")
            audioManager.isBluetoothScoOn = false
            @Suppress("DEPRECATION")
            audioManager.isBluetoothA2dpOn = false
            @Suppress("DEPRECATION")
            audioManager.isMicrophoneMute = false

            // MODE_IN_CALL keeps telephony path; speaker so remote enters mic
            audioManager.mode = AudioManager.MODE_IN_CALL
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = true

            savedVoiceCallVolume = audioManager.getStreamVolume(AudioManager.STREAM_VOICE_CALL)
            savedMusicVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)

            val maxCall = audioManager.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL)
            audioManager.setStreamVolume(AudioManager.STREAM_VOICE_CALL, maxCall, 0)

            val maxMusic = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, maxMusic, 0)

            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = true

            speakerBoostApplied = true
        } catch (_: Exception) {
        }
    }

    /** Some OEMs flip speaker off mid-call — reassert while recording. */
    fun reassertSpeaker() {
        if (!speakerBoostApplied) return
        try {
            audioManager.mode = AudioManager.MODE_IN_CALL
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = true
            val maxCall = audioManager.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL)
            audioManager.setStreamVolume(AudioManager.STREAM_VOICE_CALL, maxCall, 0)
        } catch (_: Exception) {
        }
    }

    fun restore() {
        if (!speakerBoostApplied) return
        try {
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = false
            if (savedVoiceCallVolume >= 0) {
                audioManager.setStreamVolume(
                    AudioManager.STREAM_VOICE_CALL,
                    savedVoiceCallVolume,
                    0
                )
            }
            if (savedMusicVolume >= 0) {
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, savedMusicVolume, 0)
            }
            audioManager.mode = AudioManager.MODE_NORMAL
            speakerBoostApplied = false
            savedVoiceCallVolume = -1
            savedMusicVolume = -1
        } catch (_: Exception) {
        }
    }
}
