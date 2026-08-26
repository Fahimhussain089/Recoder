package com.example.CallRecoder.recording

import android.content.Context
import android.media.AudioManager
import android.media.MediaRecorder
import android.os.Build
import android.telephony.TelephonyManager
import android.util.Log
import com.example.CallRecoder.util.AppPreferences
import com.example.CallRecoder.util.RecordingStorage
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AudioRecorder(private val context: Context) {
    private var mediaRecorder: MediaRecorder? = null
    private var pcmRecorder: PcmWavRecorder? = null
    private var dualCallRecorder: DualStreamCallRecorder? = null
    private val callAudioRouter = CallAudioRouter(context)
    private var outputFile: File? = null
    private var startTime: Long = 0
    private var usedSourceLabel: String? = null
    private var speakerBoostApplied = false
    private var savedVoiceCallVolume = -1

    val isRecording: Boolean get() =
        mediaRecorder != null || pcmRecorder?.isRecording == true || dualCallRecorder?.isRecording == true

    fun startRecording(phoneNumber: String? = null, duringCall: Boolean = false): File? {
        if (isRecording) return outputFile

        val isCallActive = duringCall || isPhoneInCall()
        val prefs = AppPreferences.get(context)
        val recordingsDir = RecordingStorage.getRecordingWorkDir(context)
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safeNumber = phoneNumber?.filter { it.isDigit() }.orEmpty().ifBlank { "unknown" }
        val basePath = File(recordingsDir, "call_${safeNumber}_$timestamp").absolutePath

        if (isCallActive) {
            return startBothSidesCallRecording(basePath)
        }

        return startNormalRecording(basePath, prefs)
    }

    /**
     * Learning path for both-side call audio:
     * Speaker ON + mic with AEC/NS/AGC forced OFF (held), optional downlink mix.
     * Skips silent VOICE_CALL MediaRecorder which blocks the workaround on Micromax.
     */
    private fun startBothSidesCallRecording(basePath: String): File? {
        callAudioRouter.applyForCallRecording()

        val wavFile = File("$basePath.wav")
        val dual = DualStreamCallRecorder(context)
        // forceSpeakerMic=true → AEC-OFF speaker-mic is primary both-side technique
        if (dual.start(wavFile, callAudioRouter, forceSpeakerMic = true)) {
            dualCallRecorder = dual
            outputFile = wavFile
            startTime = System.currentTimeMillis()
            usedSourceLabel = "BothSides AEC-OFF"
            Log.i(TAG, "Both-sides capture started (AEC/NS off + speaker)")
            return wavFile
        }

        // Fallback PCM with effects disabled
        val pcmSources = listOf(
            9, // UNPROCESSED
            MediaRecorder.AudioSource.CAMCORDER,
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC
        )
        for (sourceId in pcmSources) {
            val pcm = PcmWavRecorder()
            if (pcm.start(wavFile, sourceId, 16000, 2.5f, disableVoiceProcessing = true)) {
                pcmRecorder = pcm
                usedSourceLabel = "BothSides PCM AEC-OFF (src $sourceId)"
                outputFile = wavFile
                startTime = System.currentTimeMillis()
                return wavFile
            }
        }

        callAudioRouter.restore()
        return null
    }

    private fun startNormalRecording(basePath: String, prefs: AppPreferences): File? {
        val headset = AudioSourceHelper.isHeadsetConnected(context)
        if (!headset && prefs.speakerBoostEnabled) {
            applySpeakerBoost()
        }

        val sources = AudioSourceHelper.orderedSources(context, prefs.speakerBoostEnabled)
        for (source in sources) {
            for (profile in RecordingProfile.profilesForCallSource(source.sourceId)) {
                val file = profile.outputFile(basePath)
                try {
                    startMediaRecorder(file, source, profile)
                    usedSourceLabel = "${source.label} [${profile.label}]"
                    outputFile = file
                    startTime = System.currentTimeMillis()
                    return file
                } catch (e: Exception) {
                    Log.w(TAG, "Failed ${source.label}/${profile.label}: ${e.message}")
                    releaseMediaRecorder()
                    file.delete()
                }
            }
        }

        val wavFile = File("$basePath.wav")
        for (sourceId in listOf(MediaRecorder.AudioSource.MIC, MediaRecorder.AudioSource.VOICE_RECOGNITION)) {
            val pcm = PcmWavRecorder()
            if (pcm.start(wavFile, sourceId, 16000, 2.0f, disableVoiceProcessing = false)) {
                pcmRecorder = pcm
                usedSourceLabel = "PCM WAV (src $sourceId)"
                outputFile = wavFile
                startTime = System.currentTimeMillis()
                return wavFile
            }
        }

        restoreAudioRouting()
        return null
    }

    fun stopRecording(): RecordingResult? {
        dualCallRecorder?.let { dual ->
            val result = dual.stop()
            dualCallRecorder = null
            outputFile = null
            return finalizeRecordingResult(result)
        }

        if (pcmRecorder?.isRecording == true) {
            val result = pcmRecorder?.stop()
            pcmRecorder = null
            restoreAudioRouting()
            callAudioRouter.restore()
            return finalizeRecordingResult(result)
        }

        val recorder = mediaRecorder ?: return null
        val file = outputFile ?: return null
        val source = usedSourceLabel ?: "Unknown"
        val duration = System.currentTimeMillis() - startTime

        try {
            recorder.stop()
        } catch (e: Exception) {
            Log.e(TAG, "Stop failed: ${e.message}")
        }
        releaseMediaRecorder()
        restoreAudioRouting()
        callAudioRouter.restore()

        if (!file.exists() || file.length() == 0L) {
            file.delete()
            return null
        }

        val finalPath = RecordingStorage.finalizeRecording(context, file.absolutePath)
        return RecordingResult(filePath = finalPath, durationMs = duration, audioSource = source)
    }

    private fun finalizeRecordingResult(result: RecordingResult?): RecordingResult? {
        if (result == null) return null
        val finalPath = RecordingStorage.finalizeRecording(context, result.filePath)
        return RecordingResult(
            filePath = finalPath,
            durationMs = result.durationMs,
            audioSource = result.audioSource
        )
    }

    private fun isPhoneInCall(): Boolean {
        return try {
            val tm = context.getSystemService(TelephonyManager::class.java)
            tm.callState == TelephonyManager.CALL_STATE_OFFHOOK
        } catch (_: Exception) {
            false
        }
    }

    private fun applySpeakerBoost() {
        try {
            val audioManager = context.getSystemService(AudioManager::class.java)
            audioManager.mode = AudioManager.MODE_IN_CALL
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = true
            savedVoiceCallVolume = audioManager.getStreamVolume(AudioManager.STREAM_VOICE_CALL)
            val maxCall = audioManager.getStreamMaxVolume(AudioManager.STREAM_VOICE_CALL)
            audioManager.setStreamVolume(AudioManager.STREAM_VOICE_CALL, maxCall, 0)
            speakerBoostApplied = true
        } catch (e: Exception) {
            Log.w(TAG, "Speaker boost failed: ${e.message}")
        }
    }

    private fun restoreAudioRouting() {
        if (!speakerBoostApplied) return
        try {
            val audioManager = context.getSystemService(AudioManager::class.java)
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = false
            if (savedVoiceCallVolume >= 0) {
                audioManager.setStreamVolume(AudioManager.STREAM_VOICE_CALL, savedVoiceCallVolume, 0)
            }
            audioManager.mode = AudioManager.MODE_NORMAL
            speakerBoostApplied = false
        } catch (_: Exception) {
        }
    }

    private fun startMediaRecorder(file: File, source: AudioSourceOption, profile: RecordingProfile) {
        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        recorder.setAudioSource(source.sourceId)
        recorder.setOutputFormat(profile.outputFormat)
        recorder.setAudioEncoder(profile.audioEncoder)
        recorder.setAudioSamplingRate(profile.sampleRate)
        recorder.setAudioEncodingBitRate(profile.bitRate)
        recorder.setOutputFile(file.absolutePath)
        recorder.prepare()
        recorder.start()
        mediaRecorder = recorder
    }

    private fun releaseMediaRecorder() {
        mediaRecorder?.release()
        mediaRecorder = null
        if (pcmRecorder == null && dualCallRecorder == null) {
            outputFile = null
            usedSourceLabel = null
        }
    }

    data class RecordingResult(
        val filePath: String,
        val durationMs: Long,
        val audioSource: String
    )

    companion object {
        private const val TAG = "AudioRecorder"
    }
}
