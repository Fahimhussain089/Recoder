package com.example.CallRecoder.data.remote

import android.content.Context
import com.example.CallRecoder.data.remote.SyncDefaults
import com.example.CallRecoder.util.AppPreferences
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

object ApiClient {

    @Volatile
    private var cachedConfigKey: String? = null
    @Volatile
    private var apiService: BackupApiService? = null

    fun getService(context: Context): BackupApiService {
        val appContext = context.applicationContext
        val prefs = AppPreferences.get(appContext)
        val baseUrl = normalizeBaseUrl(SyncDefaults.resolveBaseUrl(appContext, prefs.backupBaseUrl))
        val configKey = "$baseUrl|${prefs.backupApiKey}"
        val current = apiService
        if (current != null && cachedConfigKey == configKey) {
            return current
        }
        return synchronized(this) {
            val again = apiService
            if (again != null && cachedConfigKey == configKey) {
                again
            } else {
                buildService(baseUrl, prefs.backupApiKey).also {
                    apiService = it
                    cachedConfigKey = configKey
                }
            }
        }
    }

    private fun buildService(baseUrl: String, apiKey: String): BackupApiService {
        val authInterceptor = Interceptor { chain ->
            val request = chain.request().newBuilder()
                .addHeader("X-API-Key", apiKey)
                .build()
            chain.proceed(request)
        }

        val logging = HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        }

        val client = OkHttpClient.Builder()
            .dispatcher(okhttp3.Dispatcher().apply {
                maxRequests = 1
                maxRequestsPerHost = 1
            })
            .addInterceptor(authInterceptor)
            .addInterceptor(logging)
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(120, TimeUnit.SECONDS)
            .build()

        val retrofit = Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()

        return retrofit.create(BackupApiService::class.java)
    }

    private fun normalizeBaseUrl(url: String): String {
        val trimmed = url.trim()
        return if (trimmed.endsWith("/")) trimmed else "$trimmed/"
    }
}
