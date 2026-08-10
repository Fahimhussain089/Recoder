package com.example.CallRecoder.service

import android.accessibilityservice.AccessibilityService
import android.view.KeyEvent
import com.example.CallRecoder.util.AppPreferences

class VolumeKeyAccessibilityService : AccessibilityService() {
    private var volUpCount = 0
    private var lastVolUpTime = 0L

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val prefs = AppPreferences.get(this)

        if (event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN &&
            event.action == KeyEvent.ACTION_DOWN &&
            prefs.volumeKeyEnabled
        ) {
            startService(
                android.content.Intent(this, RecordingService::class.java).apply {
                    action = RecordingService.ACTION_VOLUME_DOWN
                }
            )
        }

        if (event.keyCode == KeyEvent.KEYCODE_VOLUME_UP &&
            event.action == KeyEvent.ACTION_DOWN &&
            prefs.tripleVolumeUp
        ) {
            val now = System.currentTimeMillis()
            if (now - lastVolUpTime < 700) {
                volUpCount++
            } else {
                volUpCount = 1
            }
            lastVolUpTime = now
            if (volUpCount >= 3) {
                volUpCount = 0
                startService(
                    android.content.Intent(this, RecordingService::class.java).apply {
                        action = RecordingService.ACTION_VOLUME_UP
                    }
                )
            }
        }

        return false
    }

    override fun onAccessibilityEvent(event: android.view.accessibility.AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit
}
