package com.example.CallRecoder.recording

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Uncompressed WAV capture with software gain — clearest fallback when MIC picks up speaker.
 */
class PcmWavRecorder {
    private var audioRecord: AudioRecord? = null
    private var outputFile: File? = null
    private var recordingThread: Thread? = null
    private val isRunning = AtomicBoolean(false)
    private var startTime = 0L
    private var usedLabel = "PCM WAV (amplified)"
    private var effectHelper: AudioEffectHelper? = null

    val isRecording: Boolean get() = isRunning.get()

    fun start(
        file: File,
        audioSource: Int = MediaRecorder.AudioSource.MIC,
        sampleRate: Int = 48000,
        gain: Float = 2.8f,
        disableVoiceProcessing: Boolean = false
    ): Boolean {
        if (isRecording) return false

        val channel = AudioFormat.CHANNEL_IN_MONO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val minBuffer = AudioRecord.getMinBufferSize(sampleRate, channel, encoding)
        if (minBuffer <= 0) return false

        val bufferSize = minBuffer * 4
        val recorder = try {
            AudioRecord(audioSource, sampleRate, channel, encoding, bufferSize)
        } catch (e: Exception) {
            Log.w(TAG, "AudioRecord create failed: ${e.message}")
            return false
        }

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return false
        }

        val heldEffects = AudioEffectHelper()
        if (disableVoiceProcessing) {
            heldEffects.disableVoiceProcessing(recorder.audioSessionId)
        }
        this.effectHelper = heldEffects

        outputFile = file
        writeEmptyWavHeader(file, sampleRate)

        isRunning.set(true)
        startTime = System.currentTimeMillis()
        usedLabel = if (disableVoiceProcessing) {
            "PCM no-AEC (source $audioSource)"
        } else {
            "PCM WAV (source $audioSource)"
        }

        recordingThread = Thread {
            val buffer = ShortArray(bufferSize / 2)
            val fos = FileOutputStream(file, true)
            recorder.startRecording()
            try {
                while (isRunning.get()) {
                    val read = recorder.read(buffer, 0, buffer.size)
                    if (read > 0) {
                        applyGain(buffer, read, gain)
                        val bytes = shortsToBytes(buffer, read)
                        fos.write(bytes)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "PCM write error: ${e.message}")
            } finally {
                try {
                    recorder.stop()
                } catch (_: Exception) {
                }
                recorder.release()
                heldEffects.release()
                this@PcmWavRecorder.effectHelper = null
                fos.close()
                finalizeWavHeader(file, sampleRate)
            }
        }.also { it.start() }

        audioRecord = recorder
        return true
    }

    fun stop(): AudioRecorder.RecordingResult? {
        if (!isRecording) return null
        isRunning.set(false)
        recordingThread?.join(3000)
        recordingThread = null
        audioRecord = null

        val file = outputFile ?: return null
        val duration = System.currentTimeMillis() - startTime
        outputFile = null

        if (!file.exists() || file.length() < 1000) {
            file.delete()
            return null
        }

        return AudioRecorder.RecordingResult(
            filePath = file.absolutePath,
            durationMs = duration,
            audioSource = usedLabel
        )
    }

    private fun applyGain(buffer: ShortArray, length: Int, gain: Float) {
        for (i in 0 until length) {
            val amplified = (buffer[i] * gain).toInt()
            buffer[i] = amplified.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun shortsToBytes(data: ShortArray, length: Int): ByteArray {
        val bytes = ByteArray(length * 2)
        for (i in 0 until length) {
            bytes[i * 2] = (data[i].toInt() and 0xFF).toByte()
            bytes[i * 2 + 1] = (data[i].toInt() shr 8 and 0xFF).toByte()
        }
        return bytes
    }

    private fun writeEmptyWavHeader(file: File, sampleRate: Int) {
        FileOutputStream(file).use { fos ->
            fos.write(buildWavHeader(0, sampleRate))
        }
    }

    private fun finalizeWavHeader(file: File, sampleRate: Int) {
        val dataSize = file.length() - 44
        if (dataSize <= 0) return
        RandomAccessFile(file, "rw").use { raf ->
            raf.seek(0)
            raf.write(buildWavHeader(dataSize.toInt(), sampleRate))
        }
    }

    private fun buildWavHeader(dataSize: Int, sampleRate: Int): ByteArray {
        val channels = 1
        val bitsPerSample = 16
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val header = ByteArray(44)
        header[0] = 'R'.code.toByte()
        header[1] = 'I'.code.toByte()
        header[2] = 'F'.code.toByte()
        header[3] = 'F'.code.toByte()
        val totalSize = dataSize + 36
        header[4] = (totalSize and 0xff).toByte()
        header[5] = (totalSize shr 8 and 0xff).toByte()
        header[6] = (totalSize shr 16 and 0xff).toByte()
        header[7] = (totalSize shr 24 and 0xff).toByte()
        header[8] = 'W'.code.toByte()
        header[9] = 'A'.code.toByte()
        header[10] = 'V'.code.toByte()
        header[11] = 'E'.code.toByte()
        header[12] = 'f'.code.toByte()
        header[13] = 'm'.code.toByte()
        header[14] = 't'.code.toByte()
        header[15] = ' '.code.toByte()
        header[16] = 16
        header[17] = 0
        header[18] = 0
        header[19] = 0
        header[20] = 1
        header[21] = 0
        header[22] = channels.toByte()
        header[23] = 0
        header[24] = (sampleRate and 0xff).toByte()
        header[25] = (sampleRate shr 8 and 0xff).toByte()
        header[26] = (sampleRate shr 16 and 0xff).toByte()
        header[27] = (sampleRate shr 24 and 0xff).toByte()
        header[28] = (byteRate and 0xff).toByte()
        header[29] = (byteRate shr 8 and 0xff).toByte()
        header[30] = (byteRate shr 16 and 0xff).toByte()
        header[31] = (byteRate shr 24 and 0xff).toByte()
        header[32] = (channels * bitsPerSample / 8).toByte()
        header[33] = 0
        header[34] = bitsPerSample.toByte()
        header[35] = 0
        header[36] = 'd'.code.toByte()
        header[37] = 'a'.code.toByte()
        header[38] = 't'.code.toByte()
        header[39] = 'a'.code.toByte()
        header[40] = (dataSize and 0xff).toByte()
        header[41] = (dataSize shr 8 and 0xff).toByte()
        header[42] = (dataSize shr 16 and 0xff).toByte()
        header[43] = (dataSize shr 24 and 0xff).toByte()
        return header
    }

    companion object {
        private const val TAG = "PcmWavRecorder"
    }
}
