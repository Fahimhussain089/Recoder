package com.example.CallRecoder.data.model

data class Contact(
    val id: Long,
    val name: String,
    val phoneNumber: String,
    val syncedAt: Long = System.currentTimeMillis()
)

data class SmsLog(
    val id: Long = 0,
    val sender: String,
    val message: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class CallRecording(
    val id: Long = 0,
    val filePath: String,
    val phoneNumber: String?,
    val contactName: String?,
    val durationMs: Long,
    val audioSource: String,
    val triggerType: String,
    val timestamp: Long = System.currentTimeMillis()
)
