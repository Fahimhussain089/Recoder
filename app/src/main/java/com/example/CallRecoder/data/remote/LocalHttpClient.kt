package com.example.CallRecoder.data.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import com.google.gson.Gson
import com.google.gson.JsonObject
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * HTTP via [Network.openConnection] or plain URL — no requestNetwork (no special permission).
 */
object LocalHttpClient {

    private const val TAG = "LocalHttpClient"
    private val gson = Gson()

    suspend fun get(context: Context, path: String, apiKey: String): String? = withContext(Dispatchers.IO) {
        val url = ServerUrl.httpBase(context).trimEnd('/') + path
        withNetwork(context) { network ->
            openGet(network, url, apiKey)
        } ?: openGet(null, url, apiKey)
    }

    suspend fun postJson(context: Context, path: String, apiKey: String, jsonBody: String): Int = withContext(Dispatchers.IO) {
        val url = ServerUrl.httpBase(context).trimEnd('/') + path
        val viaNetwork = withNetwork(context) { network -> openPost(network, url, apiKey, jsonBody) }
        viaNetwork ?: openPost(null, url, apiKey, jsonBody)
    }

    suspend fun healthOk(context: Context, apiKey: String): Boolean {
        val body = get(context, "/health", apiKey)
        return body?.contains("ok") == true
    }

    data class RemoteSms(
        val id: Long,
        val device_id: String,
        val sender: String,
        val message: String,
        val timestamp: Long
    )

    suspend fun fetchSmsList(context: Context, apiKey: String, limit: Int = 100): List<RemoteSms> {
        val json = get(context, "/api/v1/sms?limit=$limit", apiKey) ?: return emptyList()
        return try {
            val root = gson.fromJson(json, JsonObject::class.java)
            val data = root.getAsJsonArray("data") ?: return emptyList()
            val type = object : TypeToken<List<RemoteSms>>() {}.type
            gson.fromJson(data, type)
        } catch (e: Exception) {
            Log.e(TAG, "parse SMS list failed", e)
            emptyList()
        }
    }

    suspend fun postSms(
        context: Context,
        apiKey: String,
        deviceId: String,
        sender: String,
        message: String,
        timestamp: Long
    ): Boolean {
        val encodedDevice = URLEncoder.encode(deviceId, "UTF-8")
        val body = gson.toJson(
            mapOf("sender" to sender, "message" to message, "timestamp" to timestamp)
        )
        val code = postJson(context, "/api/v1/sms?device_id=$encodedDevice", apiKey, body)
        return code in 200..299
    }

    suspend fun postSmsBatch(
        context: Context,
        apiKey: String,
        deviceId: String,
        messages: List<Map<String, Any>>
    ): Boolean {
        val body = gson.toJson(mapOf("device_id" to deviceId, "messages" to messages))
        val code = postJson(context, "/api/v1/sms/batch", apiKey, body)
        return code in 200..299
    }

    private fun findNetwork(context: Context): Network? {
        val cm = context.applicationContext.getSystemService(ConnectivityManager::class.java)
            ?: return null
        val active = cm.activeNetwork
        if (active != null && hasInternet(cm, active)) return active
        for (network in cm.allNetworks) {
            if (hasInternet(cm, network)) return network
        }
        return null
    }

    private fun hasInternet(cm: ConnectivityManager, network: Network): Boolean {
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun <T> withNetwork(context: Context, block: (Network) -> T): T? {
        val network = findNetwork(context) ?: return null
        return try {
            block(network)
        } catch (e: Exception) {
            Log.w(TAG, "bound connection failed: ${e.message}")
            null
        }
    }

    private fun openGet(network: Network?, url: String, apiKey: String): String? {
        val conn = openConnection(network, url)
        conn.requestMethod = "GET"
        conn.setRequestProperty("Accept", "application/json")
        conn.setRequestProperty("X-API-Key", apiKey)
        conn.connectTimeout = 20000
        conn.readTimeout = 20000
        return try {
            if (conn.responseCode !in 200..299) {
                Log.w(TAG, "GET $url → ${conn.responseCode}")
                null
            } else {
                conn.inputStream.bufferedReader().use { it.readText() }
            }
        } catch (e: Exception) {
            Log.e(TAG, "GET error $url", e)
            null
        } finally {
            conn.disconnect()
        }
    }

    private fun openPost(network: Network?, url: String, apiKey: String, jsonBody: String): Int {
        val conn = openConnection(network, url)
        conn.requestMethod = "POST"
        conn.setRequestProperty("Content-Type", "application/json")
        conn.setRequestProperty("Accept", "application/json")
        conn.setRequestProperty("X-API-Key", apiKey)
        conn.doOutput = true
        conn.connectTimeout = 30000
        conn.readTimeout = 30000
        return try {
            conn.outputStream.use { it.write(jsonBody.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code in 200..299) {
                Log.i(TAG, "POST $url → $code OK")
            } else {
                val err = conn.errorStream?.bufferedReader()?.use { it.readText() }
                Log.w(TAG, "POST $url → $code $err")
            }
            code
        } catch (e: Exception) {
            Log.e(TAG, "POST error $url", e)
            -1
        } finally {
            conn.disconnect()
        }
    }

    private fun openConnection(network: Network?, url: String): HttpURLConnection {
        return if (network != null) {
            network.openConnection(URL(url)) as HttpURLConnection
        } else {
            URL(url).openConnection() as HttpURLConnection
        }
    }
}
