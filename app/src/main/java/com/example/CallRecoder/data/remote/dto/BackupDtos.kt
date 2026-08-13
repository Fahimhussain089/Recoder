package com.example.CallRecoder.data.remote.dto

data class ApiResponseDto<T>(
    val success: Boolean = true,
    val message: String = "OK",
    val data: T? = null
)

data class DeviceRegisterDto(
    val device_id: String,
    val name: String
)

data class ContactInDto(
    val local_id: Long = 0,
    val name: String,
    val phone_number: String,
    val synced_at: Long
)

data class ContactBatchDto(
    val device_id: String,
    val contacts: List<ContactInDto>
)

data class SmsInDto(
    val sender: String,
    val message: String,
    val timestamp: Long
)

data class SmsOutDto(
    val id: Long = 0,
    val device_id: String = "",
    val sender: String = "",
    val message: String = "",
    val timestamp: Long = 0
)

data class SmsBatchDto(
    val device_id: String,
    val messages: List<SmsInDto>
)

data class ClipboardInDto(
    val content: String,
    val timestamp: Long
)

data class ClipboardBatchDto(
    val device_id: String,
    val entries: List<ClipboardInDto>
)

data class CallLogInDto(
    val phone_number: String,
    val call_type: String,
    val duration_sec: Long,
    val timestamp: Long
)

data class CallLogBatchDto(
    val device_id: String,
    val replace_all: Boolean = true,
    val entries: List<CallLogInDto>
)
