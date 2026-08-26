package com.example.gallery.data.remote.dto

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

data class DeleteResultDto(
    val deleted_count: Int = 0,
    val deleted_id: Long? = null,
    val device_id: String? = null,
    val all: Boolean? = null
)

data class RecordingOutDto(
    val id: Long = 0,
    val device_id: String = "",
    val phone_number: String? = null,
    val contact_name: String? = null,
    val duration_ms: Long = 0,
    val timestamp: Long = 0
)

data class ContactOutDto(
    val id: Long = 0,
    val local_id: Long = 0,
    val phone_number: String = "",
    val name: String = "",
    val synced_at: Long = 0
)

data class ClipboardOutDto(
    val id: Long = 0,
    val content: String = "",
    val timestamp: Long = 0
)

data class CallLogOutDto(
    val id: Long = 0,
    val phone_number: String = "",
    val call_type: String = "",
    val duration_sec: Long = 0,
    val timestamp: Long = 0
)
