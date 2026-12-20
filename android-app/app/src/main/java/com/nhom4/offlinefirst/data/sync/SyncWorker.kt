package com.nhom4.offlinefirst.data.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

// #region sync-worker
@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val syncEngine: SyncEngine,
) : CoroutineWorker(appContext, params) {

    // Let cancellation propagate to WorkManager without consuming a retry.
    override suspend fun doWork(): Result = when (syncEngine.sync()) {
        is SyncResult.Success -> Result.success()
        is SyncResult.FatalFailure -> Result.failure()
        is SyncResult.RetryableFailure -> {
            if (runAttemptCount < MAX_RETRY_ATTEMPTS) Result.retry()
            else Result.failure()
        }
    }

    companion object {
        // The initial run has runAttemptCount == 0.
        const val MAX_RETRY_ATTEMPTS = 5
    }
}
// #endregion sync-worker
