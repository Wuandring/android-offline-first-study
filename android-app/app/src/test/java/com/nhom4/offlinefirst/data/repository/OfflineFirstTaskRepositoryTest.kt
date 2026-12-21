package com.nhom4.offlinefirst.data.repository

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.cash.turbine.test
import com.nhom4.offlinefirst.data.local.AppDatabase
import com.nhom4.offlinefirst.data.local.entity.TaskEntity
import com.nhom4.offlinefirst.data.sync.SyncEngine
import com.nhom4.offlinefirst.domain.model.ConflictResolution
import com.nhom4.offlinefirst.domain.model.SyncStatus
import com.nhom4.offlinefirst.domain.model.TaskPriority
import com.nhom4.offlinefirst.fakes.FakeSyncScheduler
import com.nhom4.offlinefirst.fakes.FakeTaskApiService
import com.nhom4.offlinefirst.util.MainDispatcherRule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OfflineFirstTaskRepositoryTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var db: AppDatabase
    private lateinit var fakeApi: FakeTaskApiService
    private lateinit var fakeScheduler: FakeSyncScheduler
    private lateinit var repository: OfflineFirstTaskRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        fakeApi = FakeTaskApiService(json)
        fakeApi.nextIOException = IOException("Offline")
        fakeScheduler = FakeSyncScheduler()
        val syncEngine = SyncEngine(db, db.taskDao(), db.outboxDao(), fakeApi, json)
        repository = OfflineFirstTaskRepository(
            taskDao = db.taskDao(),
            syncEngine = syncEngine,
            syncScheduler = fakeScheduler,
            dispatchers = mainDispatcherRule.dispatcherProvider,
            appScope = CoroutineScope(SupervisorJob() + mainDispatcherRule.testDispatcher),
        )
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `createTask writes optimistically to Room and enqueues Outbox even when offline`() = runTest {
        val id = repository.createTask("Viết báo cáo", "Phần SSOT", TaskPriority.HIGH)

        repository.observeTasks("").test {
            val tasks = awaitItem()
            assertEquals(1, tasks.size)
            assertEquals(id, tasks.first().id)
            assertEquals(SyncStatus.PENDING_CREATE, tasks.first().syncStatus)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(1, db.outboxDao().getAllPendingOrdered().size)
        assertEquals(1, fakeScheduler.immediateSyncCount)
    }

    @Test
    fun `deleting a PENDING_CREATE task offline removes both task and outbox op`() = runTest {
        val id = repository.createTask("Draft Task", "Delete before sync", TaskPriority.LOW)
        repository.deleteTask(id)

        assertNull(db.taskDao().getById(id))
        assertTrue(db.outboxDao().getAllPendingOrdered().isEmpty())
    }

    @Test
    fun `resolveConflict supports KEEP_SERVER and MERGE_BOTH`() = runTest {
        db.taskDao().upsert(
            TaskEntity(
                id = "c-1",
                title = "Local Title",
                description = "Local Desc",
                priority = TaskPriority.HIGH,
                isCompleted = false,
                version = 1,
                updatedAt = 100L,
                syncStatus = SyncStatus.CONFLICT,
                conflictServerTitle = "Server Title",
                conflictServerDescription = "Server Desc",
                conflictServerVersion = 2,
            )
        )

        repository.resolveConflict("c-1", ConflictResolution.MERGE_BOTH)
        val merged = db.taskDao().getById("c-1")
        assertEquals("Local Title | Server Title", merged?.title)
        assertEquals(2, merged?.version)
        assertEquals(SyncStatus.PENDING_UPDATE, merged?.syncStatus)
        assertEquals(true, db.outboxDao().getAllPendingOrdered().first().forceOverwrite)

        // Reset to conflict and verify KEEP_SERVER
        db.taskDao().upsert(
            merged!!.copy(
                syncStatus = SyncStatus.CONFLICT,
                conflictServerTitle = "Server Only",
                conflictServerDescription = "From Server",
                conflictServerPriority = TaskPriority.LOW,
                conflictServerIsCompleted = true,
                conflictServerUpdatedAt = 500L,
                conflictServerIsDeleted = true,
                conflictServerVersion = 5,
            )
        )
        repository.resolveConflict("c-1", ConflictResolution.KEEP_SERVER)
        val keptServer = db.taskDao().getById("c-1")
        assertEquals("Server Only", keptServer?.title)
        assertEquals("From Server", keptServer?.description)
        assertEquals(TaskPriority.LOW, keptServer?.priority)
        assertEquals(true, keptServer?.isCompleted)
        assertEquals(500L, keptServer?.updatedAt)
        assertEquals(true, keptServer?.isDeleted)
        assertEquals(5, keptServer?.version)
        assertEquals(SyncStatus.SYNCED, keptServer?.syncStatus)
        assertTrue(db.outboxDao().getAllPendingOrdered().isEmpty())
    }
}
