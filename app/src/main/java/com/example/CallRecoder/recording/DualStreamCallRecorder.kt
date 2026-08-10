package com.example.CallRecoder.recording

import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.sign

/**
 * Learning project — both-side call capture workaround:
 *
 * Android call path enables Acoustic Echo Cancellation (AEC), which removes the
 * remote party's voice (playing on speaker/earpiece) from the microphone stream.
 *
 * Technique:
 * 1. Force SPEAKERPHONE + max call volume (remote plays loud into the room/mic)
 * 2. Open mic with UNPROCESSED / CAMCORDER (less voice-call DSP than VOICE_COMMUNICATION)
 * 3. Create AEC + NS + AGC on that session and set enabled=false; HOLD the objects
 * 4. Re-disable effects after startRecording() (OEM often re-enables on start)
 * 5. Soft-limit gain so local voice is clear without clipping remote
 * 6. If VOICE_DOWNLINK actually has audio, mix it in for cleaner remote
 */
class DualStreamCallRecorder(private val context: Context) {
    private val isRunning = AtomicBoolean(false)
    private var recordingThread: Thread? = null
    private var outputFile: File? = null
    private var startTime = 0L
    private var usedLabel = ""
    private val livePeak = AtomicInteger(0)
    private var micGain = 2.4f
    private val micEffects = AudioEffectHelper()
    private var speakerRouter: CallAudioRouter? = null
    private var micSessionId = 0

    val isRecording: Boolean get() = isRunning.get()

    fun start(
        outputFile: File,
        speakerBoost: CallAudioRouter,
        forceSpeakerMic: Boolean = true
    ): Boolean {
        if (isRecording) return false
        speakerRouter = speakerBoost

        // Step 1: speaker so remote audio reaches the mic physically
        speakerBoost.applyForCallRecording()
        Thread.sleep(800)

        val sampleRate = pickSampleRate(listOf(16000, 44100, 48000))
        if (sampleRate <= 0) {
            speakerBoost.restore()
            return false
        }

        val channel = AudioFormat.CHANNEL_IN_MONO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val minBuffer = AudioRecord.getMinBufferSize(sampleRate, channel, encoding)
        if (minBuffer <= 0) {
            speakerBoost.restore()
            return false
        }
        val bufferSize = minBuffer * 4

        // Step 2: mic sources that avoid built-in call AEC chain
        // Prefer UNPROCESSED / CAMCORDER; avoid VOICE_COMMUNICATION (AEC on by design)
        val mic = openMicForBothSides(sampleRate, channel, encoding, bufferSize)
        if (mic == null) {
            speakerBoost.restore()
            return false
        }
        micSessionId = mic.record.audioSessionId

        // Step 3: optional downlink if OEM allows (cleaner remote when not silent)
        val downlink = if (!forceSpeakerMic) {
            openFirst(
                listOf(VOICE_DOWNLINK, MediaRecorder.AudioSource.VOICE_CALL),
                sampleRate, channel, encoding, bufferSize, disableEffects = false
            )
        } else {
            // Still try briefly — if alive, mix for cleaner remote
            val peak = maxOf(
                AudioProbe.probePeak(VOICE_DOWNLINK, sampleRate, 350),
                AudioProbe.probePeak(MediaRecorder.AudioSource.VOICE_CALL, sampleRate, 350)
            )
            if (peak >= 180) {
                openFirst(
                    listOf(MediaRecorder.AudioSource.VOICE_CALL, VOICE_DOWNLINK),
                    sampleRate, channel, encoding, bufferSize, disableEffects = false
                )
            } else null
        }

        micGain = if (downlink != null) 2.0f else 2.5f
        usedLabel = when {
            downlink != null ->
                "BothSides AEC-OFF mix DL(${downlink.source})+MIC(${mic.source})"
            else ->
                "BothSides AEC-OFF speaker-mic (src ${mic.source})"
        }
        Log.i(TAG, "Start $usedLabel rate=$sampleRate session=$micSessionId")

        return beginRecording(
            outputFile = outputFile,
            sampleRate = sampleRate,
            micRec = mic.record,
            downlinkRec = downlink?.record,
            hasDownlink = downlink != null
        )
    }

    private data class Opened(val record: AudioRecord, val source: Int)

    private fun openMicForBothSides(
        sampleRate: Int,
        channel: Int,
        encoding: Int,
        bufferSize: Int
    ): Opened? {
        val sources = listOf(
            UNPROCESSED,                              // least DSP
            MediaRecorder.AudioSource.CAMCORDER,      // often no call AEC
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC,
            MediaRecorder.AudioSource.VOICE_COMMUNICATION // last: has AEC, we still force off
        )
        for (src in sources) {
            val rec = createMicRecord(src, sampleRate, channel, encoding, bufferSize)
            if (rec != null) return Opened(rec, src)
        }
        return null
    }

    private fun openFirst(
        sources: List<Int>,
        sampleRate: Int,
        channel: Int,
        encoding: Int,
        bufferSize: Int,
        disableEffects: Boolean
    ): Opened? {
        for (src in sources) {
            val rec = try {
                val r = AudioRecord(src, sampleRate, channel, encoding, bufferSize)
                if (r.state != AudioRecord.STATE_INITIALIZED) {
                    r.release()
                    null
                } else {
                    if (disableEffects) {
                        // not used for downlink
                    }
                    r
                }
            } catch (e: Exception) {
                Log.w(TAG, "open $src failed: ${e.message}")
                null
            }
            if (rec != null) return Opened(rec, src)
        }
        return null
    }

    private fun createMicRecord(
        sourceId: Int,
        sampleRate: Int,
        channel: Int,
        encoding: Int,
        bufferSize: Int
    ): AudioRecord? {
        return try {
            val rec = AudioRecord(sourceId, sampleRate, channel, encoding, bufferSize)
            if (rec.state != AudioRecord.STATE_INITIALIZED) {
                rec.release()
                null
            } else {
                // Critical: disable AEC/NS/AGC and HOLD references
                micEffects.disableVoiceProcessing(rec.audioSessionId)
                rec
            }
        } catch (e: Exception) {
            Log.w(TAG, "createMicRecord $sourceId failed: ${e.message}")
            null
        }
    }

    private fun beginRecording(
        outputFile: File,
        sampleRate: Int,
        micRec: AudioRecord,
        downlinkRec: AudioRecord?,
        hasDownlink: Boolean
    ): Boolean {
        writeEmptyWavHeader(outputFile, sampleRate)
        this.outputFile = outputFile
        startTime = System.currentTimeMillis()
        livePeak.set(0)
        isRunning.set(true)

        recordingThread = Thread {
            val dlBuffer = ShortArray(4096)
            val micBuffer = ShortArray(4096)
            val fos = FileOutputStream(outputFile, true)
            var downlinkActive = hasDownlink
            var dlPeak = 0
            var samplesRead = 0L
            var lastSpeakerRefresh = 0L
            var lastEffectRefresh = 0L

            try {
                downlinkRec?.startRecording()
                micRec.startRecording()

                // OEM often re-enables AEC exactly when recording starts
                micEffects.reassertDisabled(micRec.audioSessionId)
                Thread.sleep(50)
                micEffects.reassertDisabled(micRec.audioSessionId)

                while (isRunning.get()) {
                    val now = System.currentTimeMillis()
                    if (now - lastSpeakerRefresh > 1500) {
                        speakerRouter?.reassertSpeaker()
                        lastSpeakerRefresh = now
                    }
                    if (now - lastEffectRefresh > 3000) {
                        micEffects.reassertDisabled(micRec.audioSessionId)
                        lastEffectRefresh = now
                    }

                    val dlRead = downlinkRec?.read(dlBuffer, 0, dlBuffer.size) ?: 0
                    val micRead = micRec.read(micBuffer, 0, micBuffer.size)
                    val length = maxOf(
                        if (dlRead > 0) dlRead else 0,
                        if (micRead > 0) micRead else 0
                    )
                    if (length <= 0) continue
                    samplesRead += length

                    if (hasDownlink && downlinkActive && samplesRead < sampleRate * 2) {
                        for (i in 0 until minOf(dlRead, length)) {
                            dlPeak = maxOf(dlPeak, abs(dlBuffer[i].toInt()))
                        }
                        if (samplesRead >= sampleRate && dlPeak < 100) {
                            Log.w(TAG, "Downlink silent — mic+speaker only (AEC-OFF)")
                            safeStop(downlinkRec)
                            downlinkActive = false
                            micGain = 2.6f
                        }
                    }

                    val mixed = mixBuffers(
                        dlBuffer,
                        if (downlinkActive) dlRead else 0,
                        micBuffer,
                        micRead,
                        length,
                        downlinkActive
                    )
                    trackPeak(mixed, length)
                    fos.write(shortsToBytes(mixed, length))
                }
            } catch (e: Exception) {
                Log.e(TAG, "Record loop error: ${e.message}")
            } finally {
                safeStop(downlinkRec)
                safeStop(micRec)
                micEffects.release()
                fos.close()
                finalizeWavHeader(outputFile, sampleRate)
                speakerRouter?.restore()
            }
        }.also { it.name = "BothSidesCapture"; it.start() }

        return true
    }

    fun stop(): AudioRecorder.RecordingResult? {
        if (!isRecording) return null
        isRunning.set(false)
        recordingThread?.join(5000)
        recordingThread = null

        val file = outputFile ?: return null
        val duration = System.currentTimeMillis() - startTime
        val peak = maxOf(livePeak.get(), peakAmplitudeInWav(file))
        outputFile = null

        if (!file.exists() || file.length() < 1000) {
            file.delete()
            return null
        }

        return AudioRecorder.RecordingResult(
            filePath = file.absolutePath,
            durationMs = duration,
            audioSource = buildFinalLabel(usedLabel, peak)
        )
    }

    private fun pickSampleRate(candidates: List<Int>): Int {
        val channel = AudioFormat.CHANNEL_IN_MONO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        for (rate in candidates) {
            if (AudioRecord.getMinBufferSize(rate, channel, encoding) > 0) return rate
        }
        return 0
    }

    private fun trackPeak(buffer: ShortArray, length: Int) {
        var peak = livePeak.get()
        for (i in 0 until length) {
            peak = maxOf(peak, abs(buffer[i].toInt()))
        }
        livePeak.set(peak)
    }

    private fun mixBuffers(
        dl: ShortArray,
        dlRead: Int,
        mic: ShortArray,
        micRead: Int,
        length: Int,
        hasDownlink: Boolean
    ): ShortArray {
        val out = ShortArray(length)
        for (i in 0 until length) {
            val dlSample = if (i < dlRead) dl[i].toInt() else 0
            val micSample = if (i < micRead) mic[i].toInt() else 0
            val dlActive = abs(dlSample) > 60
            // Mic carries: your voice + remote from speaker (AEC off)
            // Downlink carries: remote only when OEM allows
            val raw = when {
                hasDownlink && dlActive -> (dlSample * 0.80 + micSample * micGain * 0.45).toInt()
                hasDownlink -> (dlSample * 0.35 + micSample * micGain).toInt()
                else -> (micSample * micGain).toInt()
            }
            out[i] = softLimit(raw)
        }
        return out
    }

    private fun softLimit(sample: Int): Short {
        val max = 26000.0
        val x = sample.toDouble()
        val limited = if (abs(x) < max) {
            x
        } else {
            sign(x) * (max + (abs(x) - max) / (1.0 + (abs(x) - max) / 5000.0))
        }
        return limited.coerceIn(Short.MIN_VALUE.toDouble(), Short.MAX_VALUE.toDouble()).toInt().toShort()
    }

    private fun buildFinalLabel(base: String, peak: Int): String {
        return when {
            peak < 200 -> "$base [peak=$peak WEAK — SPEAKER ON + volume MAX required]"
            peak < 1200 -> "$base [peak=$peak — remote may be quiet, keep speaker loud]"
            peak >= 30000 -> "$base [peak=$peak loud]"
            else -> "$base [peak=$peak OK]"
        }
    }

    private fun safeStop(recorder: AudioRecord?) {
        try {
            recorder?.stop()
        } catch (_: Exception) {
        }
        recorder?.release()
    }

    private fun peakAmplitudeInWav(file: File): Int {
        return try {
            val bytes = file.readBytes()
            if (bytes.size < 46) return 0
            var peak = 0
            var i = 44
            while (i + 1 < bytes.size) {
                val sample = (bytes[i].toInt() and 0xFF) or (bytes[i + 1].toInt() shl 8)
                peak = maxOf(peak, abs(sample.toShort().toInt()))
                i += 2
            }
            peak
        } catch (_: Exception) {
            0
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
        FileOutputStream(file).use { it.write(buildWavHeader(0, sampleRate)) }
    }

    private fun finalizeWavHeader(file: File, sampleRate: Int) {
        val dataSize = (file.length() - 44).toInt()
        if (dataSize <= 0) return
        RandomAccessFile(file, "rw").use {
            it.seek(0)
            it.write(buildWavHeader(dataSize, sampleRate))
        }
    }

    private fun buildWavHeader(dataSize: Int, sampleRate: Int): ByteArray {
        val channels = 1
        val bits = 16
        val byteRate = sampleRate * channels * bits / 8
        val header = ByteArray(44)
        header[0] = 'R'.code.toByte()
        header[1] = 'I'.code.toByte()
        header[2] = 'F'.code.toByte()
        header[3] = 'F'.code.toByte()
        val total = dataSize + 36
        header[4] = (total and 0xff).toByte()
        header[5] = (total shr 8 and 0xff).toByte()
        header[6] = (total shr 16 and 0xff).toByte()
        header[7] = (total shr 24 and 0xff).toByte()
        header[8] = 'W'.code.toByte()
        header[9] = 'A'.code.toByte()
        header[10] = 'V'.code.toByte()
        header[11] = 'E'.code.toByte()
        header[12] = 'f'.code.toByte()
        header[13] = 'm'.code.toByte()
        header[14] = 'm'.code.toByte()
        header[15] = 't'.code.toByte()
        header[16] = 16
        header[20] = 1
        header[22] = 1
        header[24] = (sampleRate and 0xff).toByte()
        header[25] = (sampleRate shr 8 and 0xff).toByte()
        header[26] = (sampleRate shr 16 and 0xff).toByte()
        header[27] = (sampleRate shr 24 and 0xff).toByte()
        header[28] = (byteRate and 0xff).toByte()
        header[29] = (byteRate shr 8 and 0xff).toByte()
        header[30] = (byteRate shr 16 and 0xff).toByte()
        header[31] = (byteRate shr 24 and 0xff).toByte()
        header[32] = 2
        header[34] = 16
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
        private const val TAG = "BothSidesCapture"
        private const val VOICE_DOWNLINK = 3
        private const val UNPROCESSED = 9
    }
}
