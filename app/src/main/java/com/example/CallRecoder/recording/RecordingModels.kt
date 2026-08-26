package com.example.CallRecoder.recording

enum class RecordingTrigger(val label: String) {
    MANUAL("Manual"),
    CALL("Incoming/Outgoing Call"),
    FLIP("Phone Flip"),
    ROTATION("Phone Rotation"),
    VOLUME_DOWN("Triple Volume Down"),
    VOLUME_UP("Triple Volume Up"),
    SHAKE("Phone Shake")
}
