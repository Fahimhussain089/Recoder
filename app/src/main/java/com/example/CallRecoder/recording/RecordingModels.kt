package com.example.CallRecoder.recording

import android.media.MediaRecorder
import android.os.Build

enum class RecordingAudioSource(val label: String, val sourceId: Int) {
    VOICE_CALL("Voice Call (both sides)", MediaRecorder.AudioSource.VOICE_CALL),
    VOICE_COMMUNICATION("Voice Communication", MediaRecorder.AudioSource.VOICE_COMMUNICATION),
    MIC("Microphone", MediaRecorder.AudioSource.MIC),
    VOICE_RECOGNITION("Voice Recognition", MediaRecorder.AudioSource.VOICE_RECOGNITION);

    companion object {
        fun orderedForBestQuality(): List<RecordingAudioSource> = listOf(
            VOICE_CALL,
            VOICE_COMMUNICATION,
            VOICE_RECOGNITION,
            MIC
        )
    }
}

enum class RecordingTrigger(val label: String) {
    MANUAL("Manual"),
    CALL("Incoming/Outgoing Call"),
    FLIP("Phone Flip"),
    ROTATION("Phone Rotation")
}
