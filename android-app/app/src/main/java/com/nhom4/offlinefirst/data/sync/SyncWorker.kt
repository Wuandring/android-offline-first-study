package com.nhom4.offlinefirst.data.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException

// #region sync-worker
@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val syncEngine: SyncEngine,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            when (syncEngine.sync()) {
                is SyncResult.Success -> Result.success()
                is SyncResult.RetryableFailure ->
                    if (runAttemptCount < MAX_RETRY_ATTEMPTS) {
                        Result.retry()
                    } else {
                        Result.failure()
                    }
                is SyncResult.FatalFailure -> Result.failure()
            }
        } catch (e: CancellationException) {
            throw e // WorkManager cancelled this worker
        }
    }

    companion object {
        const val MAX_RETRY_ATTEMPTS = 5
    }
}
// #endregion sync-worker
