package com.example.CallRecoder.spy

import android.content.ClipboardManager
import android.content.Context

class ClipboardMonitor(
    context: Context,
    private val onClipboardChanged: (String) -> Unit
) {
    private val clipboardManager =
        context.applicationContext.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

    private val listener = ClipboardManager.OnPrimaryClipChangedListener {
        try {
            val clip = clipboardManager.primaryClip
            if (clip != null && clip.itemCount > 0) {
                val text = clip.getItemAt(0).text?.toString()?.trim()
                if (!text.isNullOrBlank()) {
                    onClipboardChanged(text)
                }
            }
        } catch (_: Exception) {
        }
    }

    fun start() {
        clipboardManager.addPrimaryClipChangedListener(listener)
    }

    fun stop() {
        clipboardManager.removePrimaryClipChangedListener(listener)
    }
}
