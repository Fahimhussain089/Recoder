package com.example.CallRecoder.recording

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AudioRecorder(private val context: Context) {
    private var mediaRecorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startTime: Long = 0
    private var usedSource: RecordingAudioSource? = null

    val isRecording: Boolean get() = mediaRecorder != null

    fun startRecording(
        phoneNumber: String? = null,
        preferredSources: List<RecordingAudioSource> = RecordingAudioSource.orderedForBestQuality()
    ): File? {
        if (isRecording) return outputFile

        val recordingsDir = File(context.filesDir, "recordings").apply { mkdirs() }
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safeNumber = phoneNumber?.filter { it.isDigit() }.orEmpty().ifBlank { "unknown" }
        val file = File(recordingsDir, "call_${safeNumber}_$timestamp.m4a")

        for (source in preferredSources) {
            try {
                startWithSource(file, source)
                usedSource = source
                outputFile = file
                startTime = System.currentTimeMillis()
                Log.i(TAG, "Recording started with source: ${source.label}")
                return file
            } catch (e: Exception) {
                Log.w(TAG, "Failed source ${source.label}: ${e.message}")
                releaseRecorder()
            }
        }
        return null
    }

    fun stopRecording(): RecordingResult? {
        val recorder = mediaRecorder ?: return null
        val file = outputFile ?: return null
        val source = usedSource ?: RecordingAudioSource.MIC
        val duration = System.currentTimeMillis() - startTime

        try {
            recorder.stop()
        } catch (e: Exception) {
            Log.e(TAG, "Stop failed: ${e.message}")
        }
        releaseRecorder()

        if (!file.exists() || file.length() == 0L) {
            file.delete()
            return null
        }

        return RecordingResult(
            filePath = file.absolutePath,
            durationMs = duration,
            audioSource = source.label
        )
    }

    private fun startWithSource(file: File, source: RecordingAudioSource) {
        val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }

        recorder.setAudioSource(source.sourceId)
        recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        recorder.setAudioEncodingBitRate(128000)
        recorder.setAudioSamplingRate(44100)
        recorder.setOutputFile(file.absolutePath)
        recorder.prepare()
        recorder.start()
        mediaRecorder = recorder
    }

    private fun releaseRecorder() {
        mediaRecorder?.release()
        mediaRecorder = null
        outputFile = null
        usedSource = null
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
