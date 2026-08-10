package com.example.CallRecoder.recording

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaRecorder
import android.os.Build

data class AudioSourceOption(val label: String, val sourceId: Int)

object AudioSourceHelper {
    /** Hidden / OEM audio sources useful for call recording on older Android. */
    private val HIDDEN_SOURCES = listOf(
        AudioSourceOption("Voice Downlink (remote)", 3),
        AudioSourceOption("Voice Uplink (you)", 2),
        AudioSourceOption("Remote Submix", 8),
        AudioSourceOption("Unprocessed", 9),
        AudioSourceOption("Voice Performance", 10),
        AudioSourceOption("Camcorder", MediaRecorder.AudioSource.CAMCORDER)
    )

    fun isHeadsetConnected(context: Context): Boolean {
        val audioManager = context.getSystemService(AudioManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val devices = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            return devices.any {
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                    it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
            }
        }
        @Suppress("DEPRECATION")
        return audioManager.isWiredHeadsetOn || audioManager.isBluetoothScoOn
    }

    fun orderedSources(context: Context, speakerBoost: Boolean): List<AudioSourceOption> {
        val headset = isHeadsetConnected(context)
        val list = mutableListOf<AudioSourceOption>()

        if (headset) {
            // Earphone: prioritize downlink + call mix sources first
            list.add(AudioSourceOption("Voice Downlink (remote)", 3))
            list.add(AudioSourceOption("Voice Call (mix)", MediaRecorder.AudioSource.VOICE_CALL))
            list.add(AudioSourceOption("Voice Communication", MediaRecorder.AudioSource.VOICE_COMMUNICATION))
            list.add(AudioSourceOption("Voice Uplink (you)", 2))
        } else {
            list.add(AudioSourceOption("Voice Call (mix)", MediaRecorder.AudioSource.VOICE_CALL))
            list.add(AudioSourceOption("Voice Communication", MediaRecorder.AudioSource.VOICE_COMMUNICATION))
            list.add(AudioSourceOption("Voice Downlink (remote)", 3))
            list.add(AudioSourceOption("Voice Uplink (you)", 2))
        }

        list.add(AudioSourceOption("Voice Recognition", MediaRecorder.AudioSource.VOICE_RECOGNITION))
        list.addAll(HIDDEN_SOURCES.filter { hidden ->
            list.none { it.sourceId == hidden.sourceId }
        })
        list.add(AudioSourceOption("Microphone", MediaRecorder.AudioSource.MIC))

        if (!headset && speakerBoost) {
            // MIC last but will use speaker boost to capture remote voice on speaker
        }

        return list.distinctBy { it.sourceId }
    }
}
