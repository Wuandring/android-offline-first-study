package com.nhom4.offlinefirst.data.sync

import androidx.room.withTransaction
import com.nhom4.offlinefirst.core.util.isRetryableSyncError
import com.nhom4.offlinefirst.core.util.retryWithExponentialBackoff
import com.nhom4.offlinefirst.data.local.AppDatabase
import com.nhom4.offlinefirst.data.local.dao.OutboxDao
import com.nhom4.offlinefirst.data.local.dao.TaskDao
import com.nhom4.offlinefirst.data.local.entity.OutboxOpType
import com.nhom4.offlinefirst.data.local.entity.OutboxOperationEntity
import com.nhom4.offlinefirst.data.local.entity.TaskEntity
import com.nhom4.offlinefirst.data.remote.TaskApiService
import com.nhom4.offlinefirst.data.remote.dto.ConflictErrorDto
import com.nhom4.offlinefirst.data.remote.dto.CreateTaskRequestDto
import com.nhom4.offlinefirst.data.remote.dto.UpdateTaskRequestDto
import com.nhom4.offlinefirst.data.remote.dto.toSyncedEntity
import com.nhom4.offlinefirst.domain.model.SyncStatus
import com.nhom4.offlinefirst.domain.model.TaskPriority
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import retrofit2.HttpException
import javax.inject.Inject
import javax.inject.Singleton

data class SyncProgressState(
    val isSyncing: Boolean = false,
    val lastSyncedAt: Long? = null,
    val lastError: String? = null,
)

sealed interface SyncResult {
    data class Success(val pushedCount: Int, val conflictCount: Int) : SyncResult
    data class RetryableFailure(val cause: Throwable) : SyncResult
    data class FatalFailure(val cause: Throwable) : SyncResult
}

@Singleton
class SyncEngine @Inject constructor(
    private val db: AppDatabase,
    private val taskDao: TaskDao,
    private val outboxDao: OutboxDao,
    private val api: TaskApiService,
    private val json: Json,
) {
    private val syncMutex = Mutex()
    private val _progressState = MutableStateFlow(SyncProgressState())
    val progressState: StateFlow<SyncProgressState> = _progressState.asStateFlow()

    // #region sync-mutex-push
    suspend fun sync(): SyncResult = syncMutex.withLock {
        _progressState.value = SyncProgressState(isSyncing = true)
        var pushed = 0; var conflicts = 0
        try {
            for (op in outboxDao.getAllPendingOrdered()) {
                if (pushOperation(op) == PushOutcome.CONFLICT) conflicts++ else pushed++
            }
            pullRemoteAndMerge()
            _progressState.value = SyncProgressState(
                isSyncing = false,
                lastSyncedAt = System.currentTimeMillis(),
                lastError = if (conflicts > 0) "Có $conflicts xung đột" else null,
            )
            SyncResult.Success(pushed, conflicts)
        } catch (e: CancellationException) {
            _progressState.value = _progressState.value.copy(isSyncing = false)
            throw e
        } catch (e: Throwable) {
            _progressState.value =
                _progressState.value.copy(isSyncing = false, lastError = e.message)
            if (e.isRetryableSyncError()) SyncResult.RetryableFailure(e)
            else SyncResult.FatalFailure(e)
        }
    }
    // #endregion sync-mutex-push

    private enum class PushOutcome { SYNCED, CONFLICT }

    private suspend fun pushOperation(op: OutboxOperationEntity): PushOutcome {
        val localTask = taskDao.getById(op.taskId)
        if (localTask == null) {
            outboxDao.deleteById(op.opId)
            return PushOutcome.SYNCED
        }

        try {
            when (op.opType) {
                OutboxOpType.CREATE -> {
                    val remote = api.createTask(
                        CreateTaskRequestDto(
                            id = localTask.id,
                            title = localTask.title,
                            description = localTask.description,
                            priority = localTask.priority.name,
                            isCompleted = localTask.isCompleted,
                            updatedAt = localTask.updatedAt,
                        )
                    )
                    db.withTransaction {
                        val current = taskDao.getById(localTask.id)
                        when {
                            current == null -> {
                                taskDao.upsert(
                                    remote.toSyncedEntity().copy(
                                        isDeleted = true,
                                        syncStatus = SyncStatus.PENDING_DELETE,
                                    )
                                )
                                outboxDao.deleteById(op.opId)
                                taskDao.insertOutboxOp(
                                    OutboxOperationEntity(taskId = localTask.id, opType = OutboxOpType.DELETE)
                                )
                            }
                            !current.hasLocalMutationSince(localTask) -> {
                                taskDao.upsert(remote.toSyncedEntity())
                                outboxDao.deleteById(op.opId)
                            }
                            current.isDeleted -> {
                                taskDao.upsert(
                                    current.copy(version = remote.version, syncStatus = SyncStatus.PENDING_DELETE)
                                )
                                outboxDao.deleteById(op.opId)
                                taskDao.insertOutboxOp(
                                    OutboxOperationEntity(taskId = current.id, opType = OutboxOpType.DELETE)
                                )
                            }
                            else -> {
                                taskDao.upsert(
                                    current.copy(version = remote.version, syncStatus = SyncStatus.PENDING_UPDATE)
                                )
                                outboxDao.deleteById(op.opId)
                                taskDao.insertOutboxOp(
                                    OutboxOperationEntity(taskId = current.id, opType = OutboxOpType.UPDATE)
                                )
                            }
                        }
                    }
                }
                OutboxOpType.UPDATE -> {
                    val request = UpdateTaskRequestDto(
                        title = localTask.title,
                        description = localTask.description,
                        priority = localTask.priority.name,
                        isCompleted = localTask.isCompleted,
                        baseVersion = localTask.version,
                        force = op.forceOverwrite,
                    )
                    outboxDao.recordUpdateAttempt(localTask.id, json.encodeToString(request))
                    val remote = api.updateTask(localTask.id, request)
                    db.withTransaction {
                        val current = taskDao.getById(localTask.id)
                        when {
                            current == null -> outboxDao.deleteById(op.opId)
                            !current.hasLocalMutationSince(localTask) -> {
                                taskDao.upsert(remote.toSyncedEntity())
                                outboxDao.deleteById(op.opId)
                            }
                            else -> {
                                taskDao.upsert(current.copy(version = remote.version))
                                outboxDao.deleteById(op.opId)
                            }
                        }
                    }
                }
                OutboxOpType.DELETE -> {
                    api.deleteTask(localTask.id)
                    db.withTransaction {
                        val current = taskDao.getById(localTask.id)
                        if (current == null || current.isDeleted) {
                            taskDao.deleteHardById(localTask.id)
                        }
                        outboxDao.deleteById(op.opId)
                    }
                }
            }
            return PushOutcome.SYNCED
        } catch (e: HttpException) {
            if (e.code() == 409) {
                return if (handleVersionConflict(op, e, localTask)) {
                    PushOutcome.SYNCED
                } else {
                    PushOutcome.CONFLICT
                }
            }
            outboxDao.incrementRetry(op.opId, "HTTP ${e.code()}")
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            outboxDao.incrementRetry(op.opId, e.message ?: "Network error")
            throw e
        }
    }

    private fun TaskEntity.hasLocalMutationSince(snapshot: TaskEntity): Boolean =
        title != snapshot.title ||
            description != snapshot.description ||
            priority != snapshot.priority ||
            isCompleted != snapshot.isCompleted ||
            isDeleted != snapshot.isDeleted ||
            updatedAt != snapshot.updatedAt

    // #region sync-conflict-handling
    private suspend fun handleVersionConflict(
        op: OutboxOperationEntity,
        error: HttpException,
        attemptedTask: TaskEntity,
    ): Boolean {
        val rawBody = error.response()?.errorBody()?.string()
        val parsed = rawBody?.let {
            runCatching { json.decodeFromString<ConflictErrorDto>(it) }.getOrNull()
        }
        val serverTask = parsed?.serverTask
        val previousUpdate = if (op.opType == OutboxOpType.UPDATE) {
            outboxDao.getPendingUpdateByTaskId(op.taskId)
                ?.previousAttemptedUpdate
                ?.let { runCatching { json.decodeFromString<UpdateTaskRequestDto>(it) }.getOrNull() }
        } else {
            null
        }
        val alreadyApplied = op.opType == OutboxOpType.UPDATE &&
            serverTask != null &&
            serverTask.title == attemptedTask.title.trim() &&
            serverTask.description == attemptedTask.description &&
            serverTask.priority == attemptedTask.priority.name &&
            serverTask.isCompleted == attemptedTask.isCompleted &&
            serverTask.version == attemptedTask.version + 1 &&
            !serverTask.isDeleted
        val previousAttemptApplied = previousUpdate != null &&
            serverTask != null &&
            previousUpdate.baseVersion + 1 == serverTask.version &&
            serverTask.title == previousUpdate.title.trim() &&
            serverTask.description == previousUpdate.description &&
            serverTask.priority == previousUpdate.priority &&
            serverTask.isCompleted == previousUpdate.isCompleted &&
            !serverTask.isDeleted
        return db.withTransaction {
            val current = taskDao.getById(op.taskId)
            if (current == null) {
                outboxDao.deleteById(op.opId)
                return@withTransaction true
            }
            if (alreadyApplied && serverTask != null) {
                if (!current.hasLocalMutationSince(attemptedTask)) {
                    taskDao.upsert(serverTask.toSyncedEntity())
                    outboxDao.deleteByTaskId(op.taskId)
                } else {
                    taskDao.upsert(current.copy(version = serverTask.version))
                    outboxDao.deleteById(op.opId)
                }
                return@withTransaction true
            }
            if (previousAttemptApplied && serverTask != null) {
                taskDao.upsert(current.copy(version = serverTask.version))
                return@withTransaction true
            }
            taskDao.upsert(
                current.copy(
                    syncStatus = SyncStatus.CONFLICT,
                    conflictServerTitle = serverTask?.title ?: current.title,
                    conflictServerDescription = serverTask?.description ?: current.description,
                    conflictServerPriority = serverTask?.priority
                        ?.let { runCatching { TaskPriority.valueOf(it) }.getOrNull() }
                        ?: current.priority,
                    conflictServerIsCompleted = serverTask?.isCompleted ?: current.isCompleted,
                    conflictServerUpdatedAt = serverTask?.updatedAt ?: current.updatedAt,
                    conflictServerIsDeleted = serverTask?.isDeleted ?: current.isDeleted,
                    conflictServerVersion = serverTask?.version ?: (current.version + 1),
                    lastSyncError = parsed?.message ?: "Phiên bản server mới hơn local",
                )
            )
            outboxDao.deleteByTaskId(op.taskId)
            false
        }
    }
    // #endregion sync-conflict-handling

    private suspend fun pullRemoteAndMerge() {
        val response = retryWithExponentialBackoff(maxAttempts = 2) {
            api.getTasks()
        }
        db.withTransaction {
            val localMap = taskDao.getAllOnce().associateBy { it.id }
            val remoteIds = mutableSetOf<String>()

            for (remoteDto in response.tasks) {
                remoteIds.add(remoteDto.id)
                val local = localMap[remoteDto.id]
                // Never overwrite un-synced local edits or unresolved conflicts
                val canOverwrite = local == null || local.syncStatus == SyncStatus.SYNCED
                if (canOverwrite) {
                    if (remoteDto.isDeleted) {
                        taskDao.deleteHardById(remoteDto.id)
                    } else {
                        taskDao.upsert(remoteDto.toSyncedEntity())
                    }
                }
            }

            // Clean up local SYNCED items that disappeared from server
            for ((id, local) in localMap) {
                if (local.syncStatus == SyncStatus.SYNCED && id !in remoteIds) {
                    taskDao.deleteHardById(id)
                }
            }
        }
    }
}
