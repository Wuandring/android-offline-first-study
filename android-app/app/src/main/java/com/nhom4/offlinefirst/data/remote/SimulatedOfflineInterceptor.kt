package com.nhom4.offlinefirst.data.remote

import com.nhom4.offlinefirst.core.network.NetworkSimulationController
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException
import javax.inject.Inject

/**
 * Throws IOException before hitting the socket when the presenter enables
 * in-app Simulated Offline Mode.
 */
class SimulatedOfflineInterceptor @Inject constructor(
    private val simulationController: NetworkSimulationController,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        if (simulationController.isSimulatedOffline.value) {
            throw IOException("Simulated Offline Mode enabled")
        }
        return chain.proceed(chain.request())
    }
}
