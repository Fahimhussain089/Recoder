package com.example.CallRecoder.recording

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import kotlin.math.abs

object AudioProbe {
    private const val TAG = "AudioProbe"

    /** Returns peak amplitude 0..32767 — 0 means silence / blocked source. */
    fun probePeak(sourceId: Int, sampleRate: Int = 16000, durationMs: Int = 600): Int {
        val channel = AudioFormat.CHANNEL_IN_MONO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val minBuffer = AudioRecord.getMinBufferSize(sampleRate, channel, encoding)
        if (minBuffer <= 0) return 0

        val recorder = try {
            AudioRecord(sourceId, sampleRate, channel, encoding, minBuffer * 2)
        } catch (e: Exception) {
            Log.w(TAG, "Probe failed source $sourceId: ${e.message}")
            return 0
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return 0
        }

        if (sourceId == MediaRecorder.AudioSource.MIC ||
            sourceId == MediaRecorder.AudioSource.VOICE_COMMUNICATION
        ) {
            AudioEffectHelper.setVoiceProcessing(recorder.audioSessionId, false)
        }

        val buffer = ShortArray(minBuffer / 2)
        var peak = 0
        try {
            recorder.startRecording()
            val iterations = (durationMs / 50).coerceAtLeast(4)
            repeat(iterations) {
                val read = recorder.read(buffer, 0, buffer.size)
                for (i in 0 until read) {
                    peak = maxOf(peak, abs(buffer[i].toInt()))
                }
            }
            recorder.stop()
        } catch (e: Exception) {
            Log.w(TAG, "Probe read error: ${e.message}")
        } finally {
            recorder.release()
        }
        Log.i(TAG, "Source $sourceId peak=$peak")
        return peak
    }
}
