package com.example.CallRecoder.recording

import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.AudioEffect
import android.media.audiofx.AutomaticGainControl
import android.media.audiofx.NoiseSuppressor
import android.util.Log

/**
 * Learning: during calls Android turns on AEC which removes speaker/remote audio from the mic.
 * We create AEC/NS/AGC on the AudioRecord session and force them OFF, holding references
 * so they are not garbage-collected (GC would re-enable system processing).
 */
class AudioEffectHelper {
    private val held = mutableListOf<AudioEffect>()

    fun disableVoiceProcessing(sessionId: Int) {
        release()
        attachAndDisable(sessionId)
    }

    /** Call again after AudioRecord.startRecording() — some OEMs re-enable AEC on start. */
    fun reassertDisabled(sessionId: Int) {
        if (held.isEmpty()) {
            attachAndDisable(sessionId)
            return
        }
        held.forEach { effect ->
            try {
                effect.enabled = false
            } catch (_: Exception) {
            }
        }
        Log.i(TAG, "Reasserted AEC/NS/AGC OFF session=$sessionId count=${held.size}")
    }

    private fun attachAndDisable(sessionId: Int) {
        try {
            if (AcousticEchoCanceler.isAvailable()) {
                AcousticEchoCanceler.create(sessionId)?.let { aec ->
                    aec.enabled = false
                    held.add(aec)
                    Log.i(TAG, "AEC created & disabled session=$sessionId")
                }
            } else {
                Log.i(TAG, "AEC not available on this device")
            }
            if (AutomaticGainControl.isAvailable()) {
                AutomaticGainControl.create(sessionId)?.let { agc ->
                    agc.enabled = false
                    held.add(agc)
                }
            }
            if (NoiseSuppressor.isAvailable()) {
                NoiseSuppressor.create(sessionId)?.let { ns ->
                    ns.enabled = false
                    held.add(ns)
                }
            }
            Log.i(TAG, "Voice processing OFF session=$sessionId effects=${held.size}")
        } catch (e: Exception) {
            Log.w(TAG, "disableVoiceProcessing failed: ${e.message}")
        }
    }

    fun release() {
        held.forEach {
            try {
                it.enabled = false
            } catch (_: Exception) {
            }
            try {
                it.release()
            } catch (_: Exception) {
            }
        }
        held.clear()
    }

    companion object {
        private const val TAG = "AudioEffectHelper"

        fun setVoiceProcessing(sessionId: Int, enabled: Boolean) {
            try {
                if (AcousticEchoCanceler.isAvailable()) {
                    AcousticEchoCanceler.create(sessionId)?.enabled = enabled
                }
                if (AutomaticGainControl.isAvailable()) {
                    AutomaticGainControl.create(sessionId)?.enabled = enabled
                }
                if (NoiseSuppressor.isAvailable()) {
                    NoiseSuppressor.create(sessionId)?.enabled = enabled
                }
            } catch (_: Exception) {
            }
        }
    }
}
