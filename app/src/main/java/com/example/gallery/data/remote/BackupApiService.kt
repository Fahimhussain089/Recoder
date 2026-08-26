package com.example.gallery.data.remote

import com.example.gallery.data.remote.dto.ApiResponseDto
import com.example.gallery.data.remote.dto.CallLogBatchDto
import com.example.gallery.data.remote.dto.ClipboardBatchDto
import com.example.gallery.data.remote.dto.ClipboardInDto
import com.example.gallery.data.remote.dto.ContactBatchDto
import com.example.gallery.data.remote.dto.ContactOutDto
import com.example.gallery.data.remote.dto.CallLogOutDto
import com.example.gallery.data.remote.dto.ClipboardOutDto
import com.example.gallery.data.remote.dto.DeviceRegisterDto
import com.example.gallery.data.remote.dto.DeleteResultDto
import com.example.gallery.data.remote.dto.RecordingOutDto
import com.example.gallery.data.remote.dto.SmsBatchDto
import com.example.gallery.data.remote.dto.SmsInDto
import com.example.gallery.data.remote.dto.SmsOutDto
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.Multipart
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

interface BackupApiService {

    @GET("health")
    suspend fun health(): Response<Map<String, String>>

    @POST("devices/register")
    suspend fun registerDevice(
        @Body body: DeviceRegisterDto
    ): Response<ApiResponseDto<Map<String, String>>>

    @POST("api/v1/contacts/sync")
    suspend fun syncContacts(
        @Body body: ContactBatchDto
    ): Response<ApiResponseDto<Map<String, Int>>>

    @POST("api/v1/sms")
    suspend fun createSms(
        @Query("device_id") deviceId: String,
        @Body body: SmsInDto
    ): Response<ApiResponseDto<Map<String, Any>>>

    @POST("api/v1/sms/batch")
    suspend fun batchSms(
        @Body body: SmsBatchDto
    ): Response<ApiResponseDto<Map<String, Int>>>

    @GET("api/v1/sms")
    suspend fun listSms(
        @Query("device_id") deviceId: String? = null,
        @Query("limit") limit: Int = 500
    ): Response<ApiResponseDto<List<SmsOutDto>>>

    @GET("api/v1/contacts")
    suspend fun listContacts(
        @Query("device_id") deviceId: String? = null,
        @Query("limit") limit: Int = 500
    ): Response<ApiResponseDto<List<ContactOutDto>>>

    @GET("api/v1/clipboard")
    suspend fun listClipboard(
        @Query("device_id") deviceId: String? = null,
        @Query("limit") limit: Int = 200
    ): Response<ApiResponseDto<List<ClipboardOutDto>>>

    @GET("api/v1/call-logs")
    suspend fun listCallLogs(
        @Query("device_id") deviceId: String? = null,
        @Query("limit") limit: Int = 300
    ): Response<ApiResponseDto<List<CallLogOutDto>>>

    @POST("api/v1/clipboard")
    suspend fun createClipboard(
        @Query("device_id") deviceId: String,
        @Body body: ClipboardInDto
    ): Response<ApiResponseDto<Map<String, Any>>>

    @POST("api/v1/clipboard/batch")
    suspend fun batchClipboard(
        @Body body: ClipboardBatchDto
    ): Response<ApiResponseDto<Map<String, Int>>>

    @POST("api/v1/call-logs/sync")
    suspend fun syncCallLogs(
        @Body body: CallLogBatchDto
    ): Response<ApiResponseDto<Map<String, Int>>>

    @Multipart
    @POST("api/v1/recordings/upload")
    suspend fun uploadRecording(
        @Part file: MultipartBody.Part,
        @Part("device_id") deviceId: RequestBody,
        @Part("phone_number") phoneNumber: RequestBody,
        @Part("contact_name") contactName: RequestBody,
        @Part("duration_ms") durationMs: RequestBody,
        @Part("audio_source") audioSource: RequestBody,
        @Part("trigger_type") triggerType: RequestBody,
        @Part("timestamp") timestamp: RequestBody
    ): Response<ApiResponseDto<Map<String, Any>>>

    @GET("api/v1/recordings")
    suspend fun listRecordings(
        @Query("device_id") deviceId: String? = null,
        @Query("limit") limit: Int = 500
    ): Response<ApiResponseDto<List<RecordingOutDto>>>

    @DELETE("api/v1/contacts/{contact_id}")
    suspend fun deleteContact(
        @Path("contact_id") contactId: Long
    ): Response<ApiResponseDto<DeleteResultDto>>

    @DELETE("api/v1/contacts")
    suspend fun deleteContacts(
        @Query("device_id") deviceId: String? = null,
        @Query("all_items") allItems: Boolean = false
    ): Response<ApiResponseDto<DeleteResultDto>>

    @DELETE("api/v1/sms/{sms_id}")
    suspend fun deleteSms(
        @Path("sms_id") smsId: Long
    ): Response<ApiResponseDto<DeleteResultDto>>

    @DELETE("api/v1/sms")
    suspend fun deleteSmsBulk(
        @Query("device_id") deviceId: String? = null,
        @Query("all_items") allItems: Boolean = false
    ): Response<ApiResponseDto<DeleteResultDto>>

    @DELETE("api/v1/recordings/{recording_id}")
    suspend fun deleteRecording(
        @Path("recording_id") recordingId: Long
    ): Response<ApiResponseDto<DeleteResultDto>>

    @DELETE("api/v1/recordings")
    suspend fun deleteRecordingsBulk(
        @Query("device_id") deviceId: String? = null,
        @Query("all_items") allItems: Boolean = false
    ): Response<ApiResponseDto<DeleteResultDto>>

    @DELETE("api/v1/clipboard/{clipboard_id}")
    suspend fun deleteClipboard(
        @Path("clipboard_id") clipboardId: Long
    ): Response<ApiResponseDto<DeleteResultDto>>

    @DELETE("api/v1/clipboard")
    suspend fun deleteClipboardBulk(
        @Query("device_id") deviceId: String? = null,
        @Query("all_items") allItems: Boolean = false
    ): Response<ApiResponseDto<DeleteResultDto>>

    @DELETE("api/v1/call-logs/{call_log_id}")
    suspend fun deleteCallLog(
        @Path("call_log_id") callLogId: Long
    ): Response<ApiResponseDto<DeleteResultDto>>

    @DELETE("api/v1/call-logs")
    suspend fun deleteCallLogsBulk(
        @Query("device_id") deviceId: String? = null,
        @Query("all_items") allItems: Boolean = false
    ): Response<ApiResponseDto<DeleteResultDto>>
}
