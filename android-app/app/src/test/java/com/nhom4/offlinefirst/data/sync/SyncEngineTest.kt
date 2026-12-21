package com.nhom4.offlinefirst.data.sync

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.nhom4.offlinefirst.data.local.AppDatabase
import com.nhom4.offlinefirst.data.local.entity.OutboxOpType
import com.nhom4.offlinefirst.data.local.entity.TaskEntity
import com.nhom4.offlinefirst.data.local.entity.toDomain
import com.nhom4.offlinefirst.data.remote.TaskApiService
import com.nhom4.offlinefirst.data.remote.dto.CreateTaskRequestDto
import com.nhom4.offlinefirst.data.remote.dto.TaskDto
import com.nhom4.offlinefirst.domain.model.SyncStatus
import com.nhom4.offlinefirst.domain.model.TaskPriority
import com.nhom4.offlinefirst.fakes.FakeTaskApiService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SyncEngineTest {

    private lateinit var db: AppDatabase
    private lateinit var fakeApi: FakeTaskApiService
    private lateinit var syncEngine: SyncEngine

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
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

    @Test
    fun `sync pushes CREATE outbox and updates local status to SYNCED`() = runTest {
        val task = TaskEntity(
            id = "t-1",
            title = "Offline Task",
            description = "Created offline",
            priority = TaskPriority.HIGH,
            isCompleted = false,
            version = 0,
            updatedAt = 100L,
            syncStatus = SyncStatus.PENDING_CREATE,
        )
        db.taskDao().saveLocalMutationAndEnqueue(task, OutboxOpType.CREATE)

        val result = syncEngine.sync()

        assertTrue(result is SyncResult.Success)
        val synced = db.taskDao().getById("t-1")
        assertNotNull(synced)
        assertEquals(SyncStatus.SYNCED, synced?.syncStatus)
        assertEquals(1, synced?.version)
        assertTrue(db.outboxDao().getAllPendingOrdered().isEmpty())
    }

    @Test
    fun `sync marks CONFLICT on HTTP 409 and removes conflicting outbox operation`() = runTest {
        fakeApi.remoteTasks["t-2"] = TaskDto(
            id = "t-2",
            title = "Server Title v2",
            description = "Server Desc",
            priority = "HIGH",
            isCompleted = true,
            isDeleted = true,
            version = 2,
            updatedAt = 200L,
        )
        val staleLocal = TaskEntity(
            id = "t-2",
            title = "Local Title v1",
            description = "Edited offline",
            priority = TaskPriority.MEDIUM,
            isCompleted = false,
            version = 1,
            updatedAt = 150L,
            syncStatus = SyncStatus.PENDING_UPDATE,
        )
        db.taskDao().saveLocalMutationAndEnqueue(staleLocal, OutboxOpType.UPDATE)

        val result = syncEngine.sync()

        assertEquals(SyncResult.Success(pushedCount = 0, conflictCount = 1), result)
        val conflicted = db.taskDao().getById("t-2")
        assertEquals(SyncStatus.CONFLICT, conflicted?.syncStatus)
        assertEquals("Server Title v2", conflicted?.conflictServerTitle)
        assertEquals(TaskPriority.HIGH, conflicted?.conflictServerPriority)
        assertEquals(true, conflicted?.conflictServerIsCompleted)
        assertEquals(TaskPriority.HIGH, conflicted?.toDomain()?.conflict?.serverPriority)
        assertEquals(true, conflicted?.toDomain()?.conflict?.serverIsCompleted)
        assertEquals(200L, conflicted?.conflictServerUpdatedAt)
        assertEquals(true, conflicted?.conflictServerIsDeleted)
        assertEquals(2, conflicted?.conflictServerVersion)
        assertTrue(db.outboxDao().getAllPendingOrdered().isEmpty())
    }

    @Test
    fun `pull remote updates SYNCED rows but preserves PENDING_UPDATE local edits`() = runTest {
        fakeApi.remoteTasks["t-synced"] = TaskDto(
            id = "t-synced",
            title = "Remote Updated",
            version = 3,
            updatedAt = 300L,
        )
        fakeApi.remoteTasks["t-pending"] = TaskDto(
            id = "t-pending",
            title = "Stale Remote",
            version = 2,
            updatedAt = 300L,
        )
        db.taskDao().upsert(
            TaskEntity(
                id = "t-synced",
                title = "Old Local",
                description = "",
                priority = TaskPriority.LOW,
                isCompleted = false,
                version = 1,
                updatedAt = 100L,
                syncStatus = SyncStatus.SYNCED,
            )
        )
        db.taskDao().upsert(
            TaskEntity(
                id = "t-pending",
                title = "Keep My Local Edit",
                description = "",
                priority = TaskPriority.HIGH,
                isCompleted = false,
                version = 1,
                updatedAt = 400L,
                syncStatus = SyncStatus.PENDING_UPDATE,
            )
        )

        syncEngine.sync()

        assertEquals("Remote Updated", db.taskDao().getById("t-synced")?.title)
        assertEquals("Keep My Local Edit", db.taskDao().getById("t-pending")?.title)
    }

    @Test
    fun `concurrent sync calls are serialized by Mutex without duplicate pushes`() = runTest {
        fakeApi.artificialDelayMs = 50L
        db.taskDao().saveLocalMutationAndEnqueue(
            TaskEntity(
                id = "t-mutex",
                title = "Mutex Test",
                description = "",
                priority = TaskPriority.MEDIUM,
                isCompleted = false,
                version = 0,
                updatedAt = 100L,
                syncStatus = SyncStatus.PENDING_CREATE,
            ),
            OutboxOpType.CREATE,
        )

        val results = listOf(
            async { syncEngine.sync() },
            async { syncEngine.sync() },
        ).awaitAll()

        assertTrue(results.all { it is SyncResult.Success })
        assertEquals(1, fakeApi.createCalls)
    }

    @Test
    fun `IOException returns RetryableFailure and increments retryCount`() = runTest {
        db.taskDao().saveLocalMutationAndEnqueue(
            TaskEntity(
                id = "t-fail",
                title = "Will Retry",
                description = "",
                priority = TaskPriority.LOW,
                isCompleted = false,
                version = 0,
                updatedAt = 100L,
                syncStatus = SyncStatus.PENDING_CREATE,
            ),
            OutboxOpType.CREATE,
        )
        fakeApi.nextIOException = IOException("Connection reset")

        val result = syncEngine.sync()

        assertTrue(result is SyncResult.RetryableFailure)
        val pendingOps = db.outboxDao().getAllPendingOrdered()
        assertEquals(1, pendingOps.size)
        assertEquals(1, pendingOps.first().retryCount)
        assertNull(db.taskDao().getById("t-fail")?.lastSyncError)
    }

    @Test
    fun `mid-flight edit during CREATE push is preserved and queued as UPDATE with server version`() = runTest {
        val original = TaskEntity(
            id = "t-race-create",
            title = "Initial Offline",
            description = "v0",
            priority = TaskPriority.MEDIUM,
            isCompleted = false,
            version = 0,
            updatedAt = 100L,
            syncStatus = SyncStatus.PENDING_CREATE,
        )
        db.taskDao().saveLocalMutationAndEnqueue(original, OutboxOpType.CREATE)

        val racingApi = object : TaskApiService by fakeApi {
            override suspend fun createTask(
                request: CreateTaskRequestDto
            ): TaskDto {
                val created = fakeApi.createTask(request)
                // User edits the task while POST is in flight
                db.taskDao().saveLocalMutationAndEnqueue(
                    original.copy(title = "Edited Mid-Flight", updatedAt = 200L),
                    OutboxOpType.UPDATE,
                )
                return created
            }
        }
        val engine = SyncEngine(
            db,
            db.taskDao(),
            db.outboxDao(),
            racingApi,
            Json { ignoreUnknownKeys = true; encodeDefaults = true },
        )

        val result = engine.sync()

        assertTrue(result is SyncResult.Success)
        val local = db.taskDao().getById("t-race-create")
        assertEquals("Edited Mid-Flight", local?.title)
        assertEquals(1, local?.version)
        assertEquals(SyncStatus.PENDING_UPDATE, local?.syncStatus)
        val pendingOps = db.outboxDao().getAllPendingOrdered()
        assertEquals(1, pendingOps.size)
        assertEquals(OutboxOpType.UPDATE, pendingOps.first().opType)
    }

    @Test
    fun `mid-flight delete during CREATE push queues tombstone DELETE to avoid zombie task`() = runTest {
        val original = TaskEntity(
            id = "t-race-delete",
            title = "Created Then Deleted",
            description = "",
            priority = TaskPriority.LOW,
            isCompleted = false,
            version = 0,
            updatedAt = 100L,
            syncStatus = SyncStatus.PENDING_CREATE,
        )
        db.taskDao().saveLocalMutationAndEnqueue(original, OutboxOpType.CREATE)

        val racingApi = object : TaskApiService by fakeApi {
            override suspend fun createTask(
                request: CreateTaskRequestDto
            ): TaskDto {
                val created = fakeApi.createTask(request)
                // User deletes the PENDING_CREATE task while POST is in flight
                db.taskDao().saveLocalMutationAndEnqueue(
                    original.copy(isDeleted = true, updatedAt = 200L),
                    OutboxOpType.DELETE,
                )
                return created
            }
        }
        val engine = SyncEngine(
            db,
            db.taskDao(),
            db.outboxDao(),
            racingApi,
            Json { ignoreUnknownKeys = true; encodeDefaults = true },
        )

        engine.sync()

        val local = db.taskDao().getById("t-race-delete")
        assertNotNull(local)
        assertEquals(true, local?.isDeleted)
        assertEquals(SyncStatus.PENDING_DELETE, local?.syncStatus)
        val pendingOps = db.outboxDao().getAllPendingOrdered()
        assertEquals(1, pendingOps.size)
        assertEquals(OutboxOpType.DELETE, pendingOps.first().opType)
    }

    @Test
    fun `mid-flight edit during UPDATE push is preserved with updated server version`() = runTest {
        fakeApi.remoteTasks["t-race-update"] = TaskDto(
            id = "t-race-update",
            title = "Server v1",
            version = 1,
            updatedAt = 100L,
        )
        val firstEdit = TaskEntity(
            id = "t-race-update",
            title = "Local Edit 1",
            description = "",
            priority = TaskPriority.MEDIUM,
            isCompleted = false,
            version = 1,
            updatedAt = 150L,
            syncStatus = SyncStatus.PENDING_UPDATE,
        )
        db.taskDao().saveLocalMutationAndEnqueue(firstEdit, OutboxOpType.UPDATE)

        val racingApi = object : TaskApiService by fakeApi {
            override suspend fun updateTask(
                id: String,
                request: com.nhom4.offlinefirst.data.remote.dto.UpdateTaskRequestDto
            ): TaskDto {
                val updated = fakeApi.updateTask(id, request)
                // User makes another edit while PUT is in flight
                db.taskDao().saveLocalMutationAndEnqueue(
                    firstEdit.copy(title = "Local Edit 2", updatedAt = 250L),
                    OutboxOpType.UPDATE,
                )
                return updated
            }
        }
        val engine = SyncEngine(
            db,
            db.taskDao(),
            db.outboxDao(),
            racingApi,
            Json { ignoreUnknownKeys = true; encodeDefaults = true },
        )

        engine.sync()

        val local = db.taskDao().getById("t-race-update")
        assertEquals("Local Edit 2", local?.title)
        assertEquals(2, local?.version)
        assertEquals(SyncStatus.PENDING_UPDATE, local?.syncStatus)
        val pendingOps = db.outboxDao().getAllPendingOrdered()
        assertEquals(1, pendingOps.size)
        assertEquals(OutboxOpType.UPDATE, pendingOps.first().opType)
    }

    @Test
    fun `conflict with mid-flight edit removes stale replacement operation`() = runTest {
        fakeApi.remoteTasks["t-race-conflict"] = TaskDto(
            id = "t-race-conflict",
            title = "Server v2",
            description = "Server change",
            priority = "HIGH",
            isCompleted = true,
            version = 2,
            updatedAt = 200L,
        )
        val original = TaskEntity(
            id = "t-race-conflict",
            title = "Local v1",
            description = "Original edit",
            priority = TaskPriority.MEDIUM,
            isCompleted = false,
            version = 1,
            updatedAt = 150L,
            syncStatus = SyncStatus.PENDING_UPDATE,
        )
        db.taskDao().saveLocalMutationAndEnqueue(original, OutboxOpType.UPDATE)

        val racingApi = object : TaskApiService by fakeApi {
            override suspend fun updateTask(
                id: String,
                request: com.nhom4.offlinefirst.data.remote.dto.UpdateTaskRequestDto,
            ): TaskDto {
                db.taskDao().saveLocalMutationAndEnqueue(
                    original.copy(title = "Mid-flight edit", updatedAt = 250L),
                    OutboxOpType.UPDATE,
                )
                return fakeApi.updateTask(id, request)
            }
        }
        val engine = SyncEngine(
            db,
            db.taskDao(),
            db.outboxDao(),
            racingApi,
            Json { ignoreUnknownKeys = true },
        )

        val result = engine.sync()

        assertEquals(SyncResult.Success(pushedCount = 0, conflictCount = 1), result)
        assertEquals(SyncStatus.CONFLICT, db.taskDao().getById("t-race-conflict")?.syncStatus)
        assertTrue(db.outboxDao().getAllPendingOrdered().isEmpty())
    }

    @Test
    fun `cancellation after server CREATE preserves the operation and replay is idempotent`() = runTest {
        val task = TaskEntity(
            id = "lost-response",
            title = "Offline task",
            description = "",
            priority = TaskPriority.MEDIUM,
            isCompleted = false,
            version = 0,
            updatedAt = 100L,
            syncStatus = SyncStatus.PENDING_CREATE,
        )
        db.taskDao().saveLocalMutationAndEnqueue(task, OutboxOpType.CREATE)
        val pending = db.outboxDao().getAllPendingOrdered().single()
        val cancellation = CancellationException("Worker stopped before receiving the response")
        val interruptedApi = object : TaskApiService by fakeApi {
            override suspend fun createTask(request: CreateTaskRequestDto): TaskDto {
                val result = fakeApi.createTask(request)
                if (fakeApi.createCalls == 1) throw cancellation
                return result
            }
        }
        val engine = SyncEngine(db, db.taskDao(), db.outboxDao(), interruptedApi, Json)

        val error = runCatching { engine.sync() }.exceptionOrNull()
        assertEquals(cancellation, error)
        assertFalse(engine.progressState.value.isSyncing)
        assertEquals(pending, db.outboxDao().getAllPendingOrdered().single())
        assertEquals(task, db.taskDao().getById(task.id))

        assertTrue(engine.sync() is SyncResult.Success)
        assertEquals(2, fakeApi.createCalls)
        assertEquals(setOf(task.id), fakeApi.remoteTasks.keys)
        assertTrue(db.outboxDao().getAllPendingOrdered().isEmpty())
        assertEquals(SyncStatus.SYNCED, db.taskDao().getById(task.id)?.syncStatus)
    }

    @Test
    fun `cancellation after server UPDATE reconciles matching 409 on replay`() = runTest {
        fakeApi.remoteTasks["lost-update-response"] = TaskDto(
            id = "lost-update-response",
            title = "Original",
            description = "Before",
            priority = "LOW",
            isCompleted = false,
            version = 1,
            updatedAt = 100L,
        )
        val task = TaskEntity(
            id = "lost-update-response",
            title = "Updated",
            description = "After",
            priority = TaskPriority.HIGH,
            isCompleted = true,
            version = 1,
            updatedAt = 200L,
            syncStatus = SyncStatus.PENDING_UPDATE,
        )
        db.taskDao().saveLocalMutationAndEnqueue(task, OutboxOpType.UPDATE)
        val cancellation = CancellationException("Worker stopped before receiving the response")
        val interruptedApi = object : TaskApiService by fakeApi {
            override suspend fun updateTask(
                id: String,
                request: com.nhom4.offlinefirst.data.remote.dto.UpdateTaskRequestDto,
            ): TaskDto {
                val result = fakeApi.updateTask(id, request)
                if (fakeApi.updateCalls == 1) throw cancellation
                return result
            }
        }
        val engine = SyncEngine(db, db.taskDao(), db.outboxDao(), interruptedApi, Json)

        assertEquals(cancellation, runCatching { engine.sync() }.exceptionOrNull())
        assertEquals(task, db.taskDao().getById(task.id))
        assertTrue(db.outboxDao().getAllPendingOrdered().isNotEmpty())

        assertEquals(SyncResult.Success(pushedCount = 1, conflictCount = 0), engine.sync())
        val synced = db.taskDao().getById(task.id)
        assertEquals(SyncStatus.SYNCED, synced?.syncStatus)
        assertEquals(2, synced?.version)
        assertTrue(db.outboxDao().getAllPendingOrdered().isEmpty())
        assertEquals(2, fakeApi.updateCalls)
    }

    @Test
    fun `lost UPDATE response before a newer local edit does not create false conflict`() = runTest {
        fakeApi.remoteTasks["lost-update-with-newer-edit"] = TaskDto(
            id = "lost-update-with-newer-edit",
            title = "Original",
            description = "Before",
            priority = "LOW",
            version = 1,
            updatedAt = 100L,
        )
        val firstEdit = TaskEntity(
            id = "lost-update-with-newer-edit",
            title = "Edit A",
            description = "First edit",
            priority = TaskPriority.HIGH,
            isCompleted = false,
            version = 1,
            updatedAt = 200L,
            syncStatus = SyncStatus.PENDING_UPDATE,
        )
        val secondEdit = firstEdit.copy(
            title = "Edit B",
            description = "Second edit",
            updatedAt = 300L,
        )
        db.taskDao().saveLocalMutationAndEnqueue(firstEdit, OutboxOpType.UPDATE)
        val cancellation = CancellationException("Worker stopped after server accepted edit A")
        val interruptedRetry = CancellationException("Worker stopped before sending edit B")
        var interruptFirstB = true
        val interruptedApi = object : TaskApiService by fakeApi {
            override suspend fun updateTask(
                id: String,
                request: com.nhom4.offlinefirst.data.remote.dto.UpdateTaskRequestDto,
            ): TaskDto {
                if (request.title == secondEdit.title && interruptFirstB) {
                    interruptFirstB = false
                    throw interruptedRetry
                }
                val result = fakeApi.updateTask(id, request)
                if (fakeApi.updateCalls == 1) {
                    db.taskDao().saveLocalMutationAndEnqueue(secondEdit, OutboxOpType.UPDATE)
                    throw cancellation
                }
                return result
            }
        }
        val engine = SyncEngine(db, db.taskDao(), db.outboxDao(), interruptedApi, Json)

        assertEquals(cancellation, runCatching { engine.sync() }.exceptionOrNull())
        val queuedAfterCancellation = db.outboxDao().getAllPendingOrdered().single()
        assertNotNull(queuedAfterCancellation.attemptedUpdate)
        assertEquals("Edit B", db.taskDao().getById(secondEdit.id)?.title)

        // Retrying B must preserve A as the previous distinct request for 409 reconciliation.
        assertEquals(interruptedRetry, runCatching { engine.sync() }.exceptionOrNull())
        assertEquals(
            queuedAfterCancellation.attemptedUpdate,
            db.outboxDao().getAllPendingOrdered().single().previousAttemptedUpdate,
        )
        assertEquals(SyncResult.Success(pushedCount = 1, conflictCount = 0), engine.sync())
        val queuedAfterReconcile = db.outboxDao().getAllPendingOrdered().single()
        assertEquals(OutboxOpType.UPDATE, queuedAfterReconcile.opType)
        assertEquals(SyncStatus.PENDING_UPDATE, db.taskDao().getById(secondEdit.id)?.syncStatus)
        assertEquals(2, db.taskDao().getById(secondEdit.id)?.version)

        assertEquals(SyncResult.Success(pushedCount = 1, conflictCount = 0), engine.sync())
        val synced = db.taskDao().getById(secondEdit.id)
        assertEquals("Edit B", synced?.title)
        assertEquals(3, synced?.version)
        assertEquals(SyncStatus.SYNCED, synced?.syncStatus)
        assertTrue(db.outboxDao().getAllPendingOrdered().isEmpty())
    }

    @Test(expected = CancellationException::class)
    fun `CancellationException is rethrown and never swallowed`() = runTest {
        val cancellingApi = object : TaskApiService by fakeApi {
            override suspend fun getTasks(): com.nhom4.offlinefirst.data.remote.dto.TaskListResponseDto {
                throw CancellationException("Cancelled mid-sync")
            }
        }
        val engine = SyncEngine(
            db,
            db.taskDao(),
            db.outboxDao(),
            cancellingApi,
            Json { ignoreUnknownKeys = true },
        )
        engine.sync()
    }
}
