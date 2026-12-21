package com.nhom4.offlinefirst.data.remote

import kotlinx.coroutines.flow.MutableStateFlow
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerEndpointStoreTest {

    @Test
    fun `normalizeServerUrl adds http scheme and trailing slash`() {
        assertEquals(
            "http://192.168.1.25:3000/",
            normalizeServerUrl("192.168.1.25:3000").getOrThrow(),
        )
        assertEquals(
            "http://127.0.0.1:3000/",
            normalizeServerUrl("  http://127.0.0.1:3000/api/tasks  ").getOrThrow(),
        )
    }

    @Test
    fun `normalizeServerUrl rejects blank and malformed input`() {
        assertTrue(normalizeServerUrl("   ").isFailure)
        assertTrue(normalizeServerUrl("http://:bad").isFailure)
    }

    @Test
    fun `DynamicBaseUrlInterceptor rewrites host and port at runtime`() {
        val fakeConfig = object : ServerEndpointConfig {
            override val baseUrl = MutableStateFlow("http://192.168.1.50:4000/")
            override fun updateBaseUrl(raw: String): Result<String> = Result.success(raw)
            override suspend fun checkHealth(rawUrl: String): Result<String> = Result.success("OK")
        }
        var capturedUrl = ""
        val client = OkHttpClient.Builder()
            .addInterceptor(DynamicBaseUrlInterceptor(fakeConfig))
            .addInterceptor(Interceptor { chain ->
                capturedUrl = chain.request().url.toString()
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("{}".toResponseBody("application/json".toMediaType()))
                    .build()
            })
            .build()

        client.newCall(Request.Builder().url("http://10.0.2.2:3000/api/tasks").build()).execute().close()
        assertEquals("http://192.168.1.50:4000/api/tasks", capturedUrl)

        fakeConfig.baseUrl.value = "http://127.0.0.1:3000/"
        client.newCall(Request.Builder().url("http://10.0.2.2:3000/api/tasks").build()).execute().close()
        assertEquals("http://127.0.0.1:3000/api/tasks", capturedUrl)
    }
}
