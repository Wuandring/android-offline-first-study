package com.nhom4.offlinefirst.worker

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import com.nhom4.offlinefirst.data.local.AppDatabase
import com.nhom4.offlinefirst.data.local.entity.OutboxOpType
import com.nhom4.offlinefirst.data.local.entity.TaskEntity
import com.nhom4.offlinefirst.data.sync.SyncEngine
import com.nhom4.offlinefirst.data.sync.SyncWorker
import com.nhom4.offlinefirst.domain.model.SyncStatus
import com.nhom4.offlinefirst.domain.model.TaskPriority
import com.nhom4.offlinefirst.fakes.FakeTaskApiService
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SyncWorkerTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var fakeApi: FakeTaskApiService
    private lateinit var syncEngine: SyncEngine

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        fakeApi = FakeTaskApiService(json)
        syncEngine = SyncEngine(db, db.taskDao(), db.outboxDao(), fakeApi, json)
    }

    @After
    fun teardown() {
        db.close()
    }

    private fun buildWorker(runAttemptCount: Int = 0): SyncWorker {
        val factory = object : WorkerFactory() {
            override fun createWorker(
                appContext: Context,
                workerClassName: String,
                workerParameters: WorkerParameters,
            ): ListenableWorker = SyncWorker(appContext, workerParameters, syncEngine)
        }
        return TestListenableWorkerBuilder<SyncWorker>(context)
            .setWorkerFactory(factory)
            .setRunAttemptCount(runAttemptCount)
            .build()
    }

    @Test
    fun `doWork returns success when syncEngine completes`() = runTest {
        val worker = buildWorker()
        val result = worker.doWork()
        assertEquals(ListenableWorker.Result.success(), result)
    }

    @Test
    fun `doWork returns retry on transient IOException below max attempts`() = runTest {
        db.taskDao().saveLocalMutationAndEnqueue(
            TaskEntity(
                id = "w-1",
                title = "Worker Retry",
                description = "",
                priority = TaskPriority.MEDIUM,
                isCompleted = false,
                version = 0,
                updatedAt = 100L,
                syncStatus = SyncStatus.PENDING_CREATE,
            ),
            OutboxOpType.CREATE,
        )
        fakeApi.nextIOException = IOException("Temporary timeout")

        val worker = buildWorker(runAttemptCount = 1)
        val result = worker.doWork()
        assertEquals(ListenableWorker.Result.retry(), result)
    }

    @Test
    fun `doWork returns failure when runAttemptCount reaches max attempts`() = runTest {
        fakeApi.nextHttp500 = true
        val worker = buildWorker(runAttemptCount = SyncWorker.MAX_RETRY_ATTEMPTS)
        val result = worker.doWork()
        assertEquals(ListenableWorker.Result.failure(), result)
    }
}
