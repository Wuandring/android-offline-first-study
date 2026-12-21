package com.nhom4.offlinefirst.data.repository

import com.nhom4.offlinefirst.core.dispatchers.ApplicationScope
import com.nhom4.offlinefirst.core.dispatchers.DispatcherProvider
import com.nhom4.offlinefirst.data.local.dao.TaskDao
import com.nhom4.offlinefirst.data.local.entity.OutboxOpType
import com.nhom4.offlinefirst.data.local.entity.TaskEntity
import com.nhom4.offlinefirst.data.local.entity.toDomain
import com.nhom4.offlinefirst.data.sync.SyncEngine
import com.nhom4.offlinefirst.data.sync.SyncScheduler
import com.nhom4.offlinefirst.domain.model.ConflictResolution
import com.nhom4.offlinefirst.domain.model.SyncStatus
import com.nhom4.offlinefirst.domain.model.SyncSummary
import com.nhom4.offlinefirst.domain.model.Task
import com.nhom4.offlinefirst.domain.model.TaskPriority
import com.nhom4.offlinefirst.domain.repository.TaskRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class OfflineFirstTaskRepository @Inject constructor(
    private val taskDao: TaskDao,
    private val syncEngine: SyncEngine,
    private val syncScheduler: SyncScheduler,
    private val dispatchers: DispatcherProvider,
    @param:ApplicationScope private val appScope: CoroutineScope,
) : TaskRepository {

    override fun observeTasks(query: String): Flow<List<Task>> =
        taskDao.observeActiveTasks(query.trim())
            .map { entities -> entities.map { it.toDomain() } }
            .flowOn(dispatchers.io)

    override fun observeSyncSummary(): Flow<SyncSummary> = combine(
        taskDao.observePendingCount(),
        taskDao.observeConflictCount(),
        syncEngine.progressState,
    ) { pending, conflicts, progress ->
        SyncSummary(
            pendingCount = pending,
            conflictCount = conflicts,
            isSyncing = progress.isSyncing,
            lastSyncedAt = progress.lastSyncedAt,
            lastError = progress.lastError,
        )
    }.flowOn(dispatchers.io)

    // #region ssot-optimistic-write
    override suspend fun createTask(
        title: String,
        description: String,
        priority: TaskPriority,
    ): String = withContext(dispatchers.io) {
        val id = UUID.randomUUID().toString()
        val entity = TaskEntity(
            id = id,
            title = title.trim(),
            description = description.trim(),
            priority = priority,
            isCompleted = false,
            version = 0,
            updatedAt = System.currentTimeMillis(),
            syncStatus = SyncStatus.PENDING_CREATE,
        )
        taskDao.saveLocalMutationAndEnqueue(entity, OutboxOpType.CREATE)
        syncScheduler.enqueueImmediateSync()
        appScope.launch { syncEngine.sync() }
        id
    }
    // #endregion ssot-optimistic-write

    override suspend fun updateTask(
        taskId: String,
        title: String,
        description: String,
        priority: TaskPriority,
    ) = withContext(dispatchers.io) {
        val current = taskDao.getById(taskId) ?: return@withContext
        val nextStatus = if (current.syncStatus == SyncStatus.PENDING_CREATE) {
            SyncStatus.PENDING_CREATE
        } else {
            SyncStatus.PENDING_UPDATE
        }
        val updated = current.copy(
            title = title.trim(),
            description = description.trim(),
            priority = priority,
            updatedAt = System.currentTimeMillis(),
            syncStatus = nextStatus,
            lastSyncError = null,
        )
        taskDao.saveLocalMutationAndEnqueue(updated, OutboxOpType.UPDATE)
        syncScheduler.enqueueImmediateSync()
        appScope.launch { syncEngine.sync() }
    }

    override suspend fun toggleCompleted(taskId: String) = withContext(dispatchers.io) {
        val current = taskDao.getById(taskId) ?: return@withContext
        val nextStatus = if (current.syncStatus == SyncStatus.PENDING_CREATE) {
            SyncStatus.PENDING_CREATE
        } else {
            SyncStatus.PENDING_UPDATE
        }
        val updated = current.copy(
            isCompleted = !current.isCompleted,
            updatedAt = System.currentTimeMillis(),
            syncStatus = nextStatus,
        )
        taskDao.saveLocalMutationAndEnqueue(updated, OutboxOpType.UPDATE)
        syncScheduler.enqueueImmediateSync()
        appScope.launch { syncEngine.sync() }
    }

    override suspend fun deleteTask(taskId: String) = withContext(dispatchers.io) {
        val current = taskDao.getById(taskId) ?: return@withContext
        val tombstoned = current.copy(
            isDeleted = true,
            updatedAt = System.currentTimeMillis(),
        )
        taskDao.saveLocalMutationAndEnqueue(tombstoned, OutboxOpType.DELETE)
        if (current.syncStatus != SyncStatus.PENDING_CREATE) {
            syncScheduler.enqueueImmediateSync()
            appScope.launch { syncEngine.sync() }
        }
    }

    // #region conflict-resolve
    override suspend fun resolveConflict(
        taskId: String,
        resolution: ConflictResolution,
    ) = withContext(dispatchers.io) {
        val cur = taskDao.getById(taskId) ?: return@withContext
        val srvVer = cur.conflictServerVersion ?: cur.version
        val srvTitle = cur.conflictServerTitle ?: cur.title
        val srvDesc = cur.conflictServerDescription ?: cur.description
        val srvPriority = cur.conflictServerPriority ?: cur.priority
        val srvIsCompleted = cur.conflictServerIsCompleted ?: cur.isCompleted
        val srvUpdatedAt = cur.conflictServerUpdatedAt ?: cur.updatedAt
        val srvIsDeleted = cur.conflictServerIsDeleted ?: cur.isDeleted
        val cleared = cur.copy(
            version = srvVer, conflictServerTitle = null,
            conflictServerDescription = null,
            conflictServerPriority = null, conflictServerIsCompleted = null,
            conflictServerUpdatedAt = null, conflictServerIsDeleted = null,
            conflictServerVersion = null, lastSyncError = null,
        )
        if (resolution == ConflictResolution.KEEP_SERVER) {
            val synced = cleared.copy(
                title = srvTitle, description = srvDesc,
                priority = srvPriority, isCompleted = srvIsCompleted,
                updatedAt = srvUpdatedAt, isDeleted = srvIsDeleted,
                syncStatus = SyncStatus.SYNCED,
            )
            taskDao.deleteOutboxForTask(taskId)
            taskDao.upsert(synced)
            return@withContext
        }
        val resolved = buildResolvedConflict(
            cur, cleared, srvTitle, srvDesc, resolution
        )
        taskDao.saveLocalMutationAndEnqueue(
            resolved, OutboxOpType.UPDATE, forceOverwrite = true
        )
        syncScheduler.enqueueImmediateSync()
        appScope.launch { syncEngine.sync() }
    }
    // #endregion conflict-resolve

    private fun buildResolvedConflict(
        cur: TaskEntity,
        cleared: TaskEntity,
        srvTitle: String,
        srvDesc: String,
        resolution: ConflictResolution,
    ): TaskEntity {
        val merge = resolution == ConflictResolution.MERGE_BOTH
        val mergedDesc = if (merge && srvDesc.isNotBlank()) {
            "${cur.description}\n[Server]: $srvDesc"
        } else {
            cur.description
        }
        return cleared.copy(
            title = if (merge) "${cur.title} | $srvTitle" else cur.title,
            description = mergedDesc,
            updatedAt = System.currentTimeMillis(),
            syncStatus = SyncStatus.PENDING_UPDATE,
        )
    }

    override fun triggerSyncNow() {
        syncScheduler.enqueueImmediateSync()
        appScope.launch { syncEngine.sync() }
    }

    override suspend fun syncNowBlocking() {
        withContext(dispatchers.io) {
            syncEngine.sync()
        }
    }
}
