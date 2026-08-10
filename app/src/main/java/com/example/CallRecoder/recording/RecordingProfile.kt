package com.example.CallRecoder.recording

import android.media.MediaRecorder
import java.io.File

/**
 * Encoding presets tuned for call / remote-party clarity on budget Android 10 devices.
 */
data class RecordingProfile(
    val label: String,
    val extension: String,
    val outputFormat: Int,
    val audioEncoder: Int,
    val sampleRate: Int,
    val bitRate: Int
) {
    fun outputFile(basePathWithoutExt: String): File =
        File("$basePathWithoutExt.$extension")

    companion object {
        /** Best for direct call line capture (16 kHz wideband telephony). */
        val AMR_WB_CALL = RecordingProfile(
            label = "AMR-WB Call",
            extension = "3gp",
            outputFormat = MediaRecorder.OutputFormat.THREE_GPP,
            audioEncoder = MediaRecorder.AudioEncoder.AMR_WB,
            sampleRate = 16000,
            bitRate = 23850
        )

        /** High-quality AAC for mixed call audio. */
        val AAC_HD_48K = RecordingProfile(
            label = "AAC HD 48k",
            extension = "m4a",
            outputFormat = MediaRecorder.OutputFormat.MPEG_4,
            audioEncoder = MediaRecorder.AudioEncoder.AAC,
            sampleRate = 48000,
            bitRate = 320000
        )

        /** Telephony-native sample rate — often clearer than forcing 44.1 kHz. */
        val AAC_CALL_16K = RecordingProfile(
            label = "AAC 16k Call",
            extension = "m4a",
            outputFormat = MediaRecorder.OutputFormat.MPEG_4,
            audioEncoder = MediaRecorder.AudioEncoder.AAC,
            sampleRate = 16000,
            bitRate = 128000
        )

        fun profilesForCallSource(sourceId: Int): List<RecordingProfile> {
            val isCallLine = sourceId in listOf(
                MediaRecorder.AudioSource.VOICE_CALL,
                2, // VOICE_UPLINK
                3, // VOICE_DOWNLINK
                MediaRecorder.AudioSource.VOICE_COMMUNICATION
            )
            return if (isCallLine) {
                listOf(AMR_WB_CALL, AAC_CALL_16K, AAC_HD_48K)
            } else {
                listOf(AAC_HD_48K, AAC_CALL_16K, AMR_WB_CALL)
            }
        }
    }
}
