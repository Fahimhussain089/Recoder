package com.example.CallRecoder.data

import android.content.Context
import com.example.CallRecoder.data.repository.ContactRepository
import com.example.CallRecoder.data.repository.RecordingRepository
import com.example.CallRecoder.data.repository.SmsRepository
import com.example.CallRecoder.data.repository.SpyRepository

/**
 * Shared repository instances so UI and background service see the same data flows.
 */
object AppRepositories {
    @Volatile
    private var initialized = false
    private lateinit var appContext: Context

    lateinit var recordings: RecordingRepository
    lateinit var contacts: ContactRepository
    lateinit var sms: SmsRepository
    lateinit var spy: SpyRepository

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            appContext = context.applicationContext
            recordings = RecordingRepository(appContext)
            contacts = ContactRepository(appContext)
            sms = SmsRepository(appContext)
            spy = SpyRepository(appContext)
            initialized = true
        }
    }

    fun requireContext(): Context = appContext
}
