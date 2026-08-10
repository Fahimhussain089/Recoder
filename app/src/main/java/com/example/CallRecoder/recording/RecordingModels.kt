package com.example.CallRecoder.recording

enum class RecordingTrigger(val label: String) {
    MANUAL("Manual"),
    CALL("Incoming/Outgoing Call"),
    FLIP("Phone Flip"),
    ROTATION("Phone Rotation"),
    VOLUME_DOWN("Volume Down Button"),
    VOLUME_UP("Triple Volume Up"),
    SHAKE("Phone Shake")
}
