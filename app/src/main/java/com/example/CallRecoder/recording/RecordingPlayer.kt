package com.example.CallRecoder.recording

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.util.Log
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

object RecordingPlayer {
    private const val TAG = "RecordingPlayer"
    private var mediaPlayer: MediaPlayer? = null
    private var audioTrack: AudioTrack? = null
    private var pcmThread: Thread? = null
    private val pcmRunning = AtomicBoolean(false)
    private var currentPath: String? = null

    fun isPlaying(path: String): Boolean {
        return currentPath == path && (
            mediaPlayer?.isPlaying == true ||
                pcmRunning.get()
        )
    }

    fun play(
        path: String,
        onComplete: () -> Unit,
        onError: (String) -> Unit
    ) {
        stop()
        val file = File(path)
        if (!file.exists()) {
            onError("Recording file missing on device")
            return
        }
        if (file.length() < 100) {
            onError("Recording file is empty or corrupt")
            return
        }

        try {
            playWithMediaPlayer(file, onComplete, onError)
        } catch (e: Exception) {
            Log.w(TAG, "MediaPlayer failed: ${e.message}")
            try {
                playPcmWav(file, onComplete, onError)
            } catch (e2: Exception) {
                stop()
                onError(e2.message ?: "Cannot play recording")
            }
        }
    }

    private fun playWithMediaPlayer(
        file: File,
        onComplete: () -> Unit,
        onError: (String) -> Unit
    ) {
        mediaPlayer = MediaPlayer().apply {
            setDataSource(file.absolutePath)
            setOnCompletionListener {
                stop()
                onComplete()
            }
            setOnErrorListener { _, what, extra ->
                Log.w(TAG, "MediaPlayer error what=$what extra=$extra")
                stop()
                try {
                    playPcmWav(file, onComplete, onError)
                } catch (e: Exception) {
                    onError("Playback failed ($what)")
                }
                true
            }
            prepare()
            start()
        }
        currentPath = file.absolutePath
    }

    private fun playPcmWav(
        file: File,
        onComplete: () -> Unit,
        onError: (String) -> Unit
    ) {
        val bytes = file.readBytes()
        if (bytes.size < 46) {
            onError("Invalid WAV file")
            return
        }

        val sampleRate = readLeInt(bytes, 24)
        val channels = readLeShort(bytes, 22)
        val bits = readLeShort(bytes, 34)
        if (sampleRate <= 0 || channels != 1 || bits != 16) {
            onError("Unsupported audio format")
            return
        }

        val pcm = bytes.copyOfRange(44, bytes.size)
        if (pcm.isEmpty()) {
            onError("No audio data in file")
            return
        }

        val channelConfig = AudioFormat.CHANNEL_OUT_MONO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val minBuffer = AudioTrack.getMinBufferSize(sampleRate, channelConfig, encoding)
        if (minBuffer <= 0) {
            onError("Audio output not available")
            return
        }

        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setChannelMask(channelConfig)
                    .setEncoding(encoding)
                    .build()
            )
            .setBufferSizeInBytes(maxOf(minBuffer, pcm.size))
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        track.write(pcm, 0, pcm.size)
        audioTrack = track
        currentPath = file.absolutePath
        pcmRunning.set(true)

        track.play()
        pcmThread = Thread {
            try {
                val durationMs = (pcm.size / 2) * 1000L / sampleRate
                Thread.sleep(durationMs + 200)
            } catch (_: InterruptedException) {
            } finally {
                pcmRunning.set(false)
                if (currentPath == file.absolutePath) {
                    stop()
                    onComplete()
                }
            }
        }.also { it.start() }
    }

    fun stop() {
        pcmRunning.set(false)
        pcmThread?.interrupt()
        pcmThread = null

        try {
            audioTrack?.stop()
        } catch (_: Exception) {
        }
        audioTrack?.release()
        audioTrack = null

        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {
        }
        mediaPlayer?.release()
        mediaPlayer = null
        currentPath = null
    }

    private fun readLeInt(bytes: ByteArray, offset: Int): Int {
        return (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)
    }

    private fun readLeShort(bytes: ByteArray, offset: Int): Int {
        return (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8)
    }
}
