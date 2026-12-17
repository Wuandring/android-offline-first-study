package com.nhom4.offlinefirst.core.util

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.retryWhen
import retrofit2.HttpException
import java.io.IOException
import kotlin.math.min
import kotlin.math.pow

/**
 * Checks whether an exception represents a transient failure worth retrying.
 * CancellationException is never retried or swallowed.
 */
fun Throwable.isRetryableSyncError(): Boolean = when (this) {
    is CancellationException -> false
    is IOException -> true
    is HttpException -> code() >= 500 || code() == 429 || code() == 408
    else -> false
}

// #region exponential-backoff
suspend fun <T> retryWithExponentialBackoff(
    maxAttempts: Int = 3,
    initialDelayMs: Long = 400L,
    maxDelayMs: Long = 5_000L,
    factor: Double = 2.0,
    block: suspend () -> T,
): T {
    var attempt = 0
    while (true) {
        try {
            return block()
        } catch (e: CancellationException) {
            throw e // Never swallow cooperative cancellation
        } catch (e: Throwable) {
            attempt++
            if (attempt >= maxAttempts || !e.isRetryableSyncError()) throw e
            val backoff = (initialDelayMs * factor.pow((attempt - 1).toDouble())).toLong()
            delay(min(backoff, maxDelayMs))
        }
    }
}

fun <T> Flow<T>.retryWithBackoff(
    maxRetries: Long = 3,
    initialDelayMs: Long = 400L,
): Flow<T> = retryWhen { cause, attempt ->
    if (attempt < maxRetries && cause.isRetryableSyncError()) {
        delay(initialDelayMs * (1L shl attempt.toInt().coerceAtMost(4)))
        true
    } else {
        false
    }
}
// #endregion exponential-backoff
