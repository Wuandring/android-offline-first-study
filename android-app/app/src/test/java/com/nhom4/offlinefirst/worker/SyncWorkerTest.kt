package com.nhom4.offlinefirst.worker

import android.content.Context
import androidx.hilt.work.HiltWorkerFactory
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.WorkManager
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
import org.junit.Assert.assertTrue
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
    fun `WorkManager uses the app Hilt factory to construct SyncWorker`() {
        val factory = WorkManager.getInstance(context).configuration.workerFactory
        assertTrue(factory is HiltWorkerFactory)
        TestListenableWorkerBuilder<SyncWorker>(context).setWorkerFactory(factory).build()
    }

    private suspend fun enqueueTask(op: OutboxOpType = OutboxOpType.CREATE) {
        db.taskDao().saveLocalMutationAndEnqueue(
            TaskEntity(
                id = "w-1",
                title = "Worker Retry",
                description = "",
                priority = TaskPriority.MEDIUM,
                isCompleted = false,
                version = 0,
                updatedAt = 100L,
                syncStatus = if (op == OutboxOpType.CREATE) {
                    SyncStatus.PENDING_CREATE
                } else {
                    SyncStatus.PENDING_UPDATE
                },
            ),
            op,
        )
    }

    @Test
    fun `doWork returns retry on transient IOException below max attempts`() = runTest {
        enqueueTask()
        fakeApi.nextIOException = IOException("Temporary timeout")

        assertEquals(ListenableWorker.Result.retry(), buildWorker(runAttemptCount = 1).doWork())
    }

    @Test
    fun `HTTP 500 keeps the same CREATE until the last retry succeeds`() = runTest {
        enqueueTask()
        val original = db.outboxDao().getAllPendingOrdered().single()
        fakeApi.nextHttp500 = true
        val limit = SyncWorker.MAX_RETRY_ATTEMPTS

        assertEquals(ListenableWorker.Result.retry(), buildWorker(limit - 1).doWork())
        val pending = db.outboxDao().getAllPendingOrdered().single()
        assertEquals(original.opId, pending.opId)
        assertEquals("HTTP 500", pending.lastError)
        assertEquals(SyncStatus.PENDING_CREATE, db.taskDao().getById(original.taskId)?.syncStatus)

        fakeApi.nextHttp500 = false
        assertEquals(ListenableWorker.Result.success(), buildWorker(limit).doWork())
        assertEquals(1, fakeApi.createCalls)
        assertTrue(db.outboxDao().getAllPendingOrdered().isEmpty())
        assertEquals(SyncStatus.SYNCED, db.taskDao().getById(original.taskId)?.syncStatus)
    }

    @Test
    fun `retry limit stops this worker but preserves the outbox for a future sync`() = runTest {
        enqueueTask()
        fakeApi.nextHttp500 = true
        val worker = buildWorker(runAttemptCount = SyncWorker.MAX_RETRY_ATTEMPTS)
        assertEquals(ListenableWorker.Result.failure(), worker.doWork())
        assertEquals("w-1", db.outboxDao().getAllPendingOrdered().single().taskId)
    }

    @Test
    fun `HTTP 404 on UPDATE fails immediately without retry`() = runTest {
        enqueueTask(OutboxOpType.UPDATE)
        assertEquals(ListenableWorker.Result.failure(), buildWorker().doWork())
        assertEquals("HTTP 404", db.outboxDao().getAllPendingOrdered().single().lastError)
    }
}
