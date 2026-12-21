package com.nhom4.offlinefirst.data.remote

import android.content.Context
import com.nhom4.offlinefirst.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

interface ServerEndpointConfig {
    val baseUrl: StateFlow<String>
    fun updateBaseUrl(raw: String): Result<String>
    suspend fun checkHealth(rawUrl: String): Result<String>
}

fun normalizeServerUrl(raw: String): Result<String> {
    val trimmed = raw.trim()
    if (trimmed.isEmpty()) {
        return Result.failure(IllegalArgumentException("Vui lòng nhập địa chỉ server."))
    }
    val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
        trimmed.startsWith("https://", ignoreCase = true)
    ) {
        trimmed
    } else {
        "http://$trimmed"
    }
    val parsed = withScheme.toHttpUrlOrNull()
        ?: return Result.failure(IllegalArgumentException("URL không hợp lệ (ví dụ: http://192.168.1.10:3000/)."))
    val normalized = buildString {
        append(parsed.scheme).append("://").append(parsed.host)
        val isDefaultPort = (parsed.scheme == "http" && parsed.port == 80) ||
            (parsed.scheme == "https" && parsed.port == 443)
        if (!isDefaultPort) {
            append(":").append(parsed.port)
        }
        append("/")
    }
    return Result.success(normalized)
}

@Singleton
class ServerEndpointStore @Inject constructor(
    @param:ApplicationContext context: Context,
) : ServerEndpointConfig {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val healthClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .build()

    private val _baseUrl = MutableStateFlow(
        prefs.getString(KEY_BASE_URL, null)
            ?.let { normalizeServerUrl(it).getOrNull() }
            ?: BuildConfig.API_BASE_URL
    )
    override val baseUrl: StateFlow<String> = _baseUrl.asStateFlow()

    override fun updateBaseUrl(raw: String): Result<String> =
        normalizeServerUrl(raw).onSuccess { normalized ->
            prefs.edit().putString(KEY_BASE_URL, normalized).apply()
            _baseUrl.value = normalized
        }

    override suspend fun checkHealth(rawUrl: String): Result<String> = withContext(Dispatchers.IO) {
        val normalized = normalizeServerUrl(rawUrl).getOrElse { return@withContext Result.failure(it) }
        val healthUrl = "${normalized}api/health"
        runCatching {
            val req = Request.Builder().url(healthUrl).get().build()
            healthClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("Server trả về HTTP ${resp.code}")
                }
                "Kết nối thành công tới $normalized"
            }
        }
    }

    companion object {
        const val EMULATOR_URL = "http://10.0.2.2:3000/"
        const val USB_REVERSE_URL = "http://127.0.0.1:3000/"
        private const val PREFS_NAME = "offline_first_server_prefs"
        private const val KEY_BASE_URL = "server_base_url"
    }
}
