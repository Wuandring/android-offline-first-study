package com.nhom4.offlinefirst.data.remote

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject

/**
 * Rewrites request scheme/host/port from the saved ServerEndpointConfig so
 * the app can switch between Emulator, USB adb reverse, and Wi-Fi LAN without rebuilding.
 */
class DynamicBaseUrlInterceptor @Inject constructor(
    private val endpointConfig: ServerEndpointConfig,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val target = endpointConfig.baseUrl.value.toHttpUrlOrNull() ?: return chain.proceed(original)
        val updatedUrl = original.url.newBuilder()
            .scheme(target.scheme)
            .host(target.host)
            .port(target.port)
            .build()
        return chain.proceed(original.newBuilder().url(updatedUrl).build())
    }
}
