package com.example.CallRecoder.data.remote

import com.example.CallRecoder.data.remote.dto.ApiResponseDto
import com.example.CallRecoder.data.remote.dto.CallLogBatchDto
import com.example.CallRecoder.data.remote.dto.ClipboardBatchDto
import com.example.CallRecoder.data.remote.dto.ClipboardInDto
import com.example.CallRecoder.data.remote.dto.ContactBatchDto
import com.example.CallRecoder.data.remote.dto.DeviceRegisterDto
import com.example.CallRecoder.data.remote.dto.SmsBatchDto
import com.example.CallRecoder.data.remote.dto.SmsInDto
import com.example.CallRecoder.data.remote.dto.SmsOutDto
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Multipart
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Part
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
}
