package com.example.CallRecoder.util

import android.content.Context
import android.content.SharedPreferences

class AppPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("call_recoder_prefs", Context.MODE_PRIVATE)

    var flipRecordingEnabled: Boolean
        get() = prefs.getBoolean(KEY_FLIP, true)
        set(value) = prefs.edit().putBoolean(KEY_FLIP, value).apply()

    var volumeKeyEnabled: Boolean
        get() = prefs.getBoolean(KEY_VOLUME_KEY, true)
        set(value) = prefs.edit().putBoolean(KEY_VOLUME_KEY, value).apply()

    var stealthMode: Boolean
        get() = prefs.getBoolean(KEY_STEALTH, false)
        set(value) = prefs.edit().putBoolean(KEY_STEALTH, value).apply()

    var speakerBoostEnabled: Boolean
        get() = prefs.getBoolean(KEY_SPEAKER_BOOST, true)
        set(value) = prefs.edit().putBoolean(KEY_SPEAKER_BOOST, value).apply()

    var autoStartOnBoot: Boolean
        get() = prefs.getBoolean(KEY_AUTO_BOOT, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_BOOT, value).apply()

    var autoRecordCalls: Boolean
        get() = prefs.getBoolean(KEY_AUTO_RECORD, true)
        set(value) = prefs.edit().putBoolean(KEY_AUTO_RECORD, value).apply()

    var shakeToRecord: Boolean
        get() = prefs.getBoolean(KEY_SHAKE, false)
        set(value) = prefs.edit().putBoolean(KEY_SHAKE, value).apply()

    var tripleVolumeUp: Boolean
        get() = prefs.getBoolean(KEY_TRIPLE_VOL_UP, false)
        set(value) = prefs.edit().putBoolean(KEY_TRIPLE_VOL_UP, value).apply()

    var clipboardSpy: Boolean
        get() = prefs.getBoolean(KEY_CLIPBOARD, false)
        set(value) = prefs.edit().putBoolean(KEY_CLIPBOARD, value).apply()

    var blackScreenRecording: Boolean
        get() = prefs.getBoolean(KEY_BLACK_SCREEN, false)
        set(value) = prefs.edit().putBoolean(KEY_BLACK_SCREEN, value).apply()

    var autoDeleteDays: Int
        get() = prefs.getInt(KEY_AUTO_DELETE_DAYS, 0)
        set(value) = prefs.edit().putInt(KEY_AUTO_DELETE_DAYS, value).apply()

    var pinCode: String?
        get() = prefs.getString(KEY_PIN, null)
        set(value) = prefs.edit().putString(KEY_PIN, value).apply()

    fun hasPin(): Boolean = !pinCode.isNullOrBlank()

    companion object {
        private const val KEY_FLIP = "flip_enabled"
        private const val KEY_VOLUME_KEY = "volume_key_enabled"
        private const val KEY_STEALTH = "stealth_mode"
        private const val KEY_SPEAKER_BOOST = "speaker_boost"
        private const val KEY_AUTO_BOOT = "auto_boot"
        private const val KEY_AUTO_RECORD = "auto_record"
        private const val KEY_SHAKE = "shake_record"
        private const val KEY_TRIPLE_VOL_UP = "triple_vol_up"
        private const val KEY_CLIPBOARD = "clipboard_spy"
        private const val KEY_BLACK_SCREEN = "black_screen"
        private const val KEY_AUTO_DELETE_DAYS = "auto_delete_days"
        private const val KEY_PIN = "app_pin"

        @Volatile
        private var instance: AppPreferences? = null

        fun get(context: Context): AppPreferences {
            return instance ?: synchronized(this) {
                instance ?: AppPreferences(context).also { instance = it }
            }
        }
    }
}
