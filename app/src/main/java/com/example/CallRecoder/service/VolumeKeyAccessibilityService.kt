package com.example.CallRecoder.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Build
import android.view.KeyEvent
import com.example.CallRecoder.util.AppPreferences

class VolumeKeyAccessibilityService : AccessibilityService() {

    private val tripleVolDown = TripleTapDetector()
    private val tripleVolUp = TripleTapDetector()

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.action != KeyEvent.ACTION_DOWN) return false

        val prefs = AppPreferences.get(this)
        val keyCode = event.keyCode

        when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_DOWN -> {
                if (prefs.volumeKeyEnabled && tripleVolDown.onPress()) {
                    launchRecordingService(RecordingService.ACTION_VOLUME_DOWN)
                    return true
                }
            }
            KeyEvent.KEYCODE_VOLUME_UP -> {
                if (prefs.tripleVolumeUp && tripleVolUp.onPress()) {
                    launchRecordingService(RecordingService.ACTION_VOLUME_UP)
                    return true
                }
            }
        }

        return false
    }

    private fun launchRecordingService(action: String) {
        val intent = Intent(this, RecordingService::class.java).apply { this.action = action }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    override fun onAccessibilityEvent(event: android.view.accessibility.AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    /** 3 presses within ~2.5s window. */
    private class TripleTapDetector(
        private val required: Int = 3,
        private val maxWindowMs: Long = 2500L
    ) {
        private var count = 0
        private var windowStart = 0L

        fun onPress(now: Long = System.currentTimeMillis()): Boolean {
            if (count == 0 || now - windowStart > maxWindowMs) {
                count = 1
                windowStart = now
            } else {
                count++
            }
            if (count >= required) {
                count = 0
                windowStart = 0L
                return true
            }
            return false
        }
    }
}
