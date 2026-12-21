package com.nhom4.offlinefirst.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.nhom4.offlinefirst.data.local.entity.OutboxOpType
import com.nhom4.offlinefirst.data.local.entity.OutboxOperationEntity
import com.nhom4.offlinefirst.data.local.entity.TaskEntity
import com.nhom4.offlinefirst.domain.model.SyncStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query(
        """
        SELECT * FROM tasks
        WHERE isDeleted = 0
          AND (:query = '' OR title LIKE '%' || :query || '%' OR description LIKE '%' || :query || '%')
        ORDER BY updatedAt DESC
        """
    )
    fun observeActiveTasks(query: String): Flow<List<TaskEntity>>

    @Query("SELECT COUNT(*) FROM outbox_operations")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM tasks WHERE isDeleted = 0 AND syncStatus = 'CONFLICT'")
    fun observeConflictCount(): Flow<Int>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun getById(id: String): TaskEntity?

    @Query("SELECT * FROM tasks")
    suspend fun getAllOnce(): List<TaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(task: TaskEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tasks: List<TaskEntity>)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteHardById(id: String)

    @Insert
    suspend fun insertOutboxOp(op: OutboxOperationEntity)

    @Query("DELETE FROM outbox_operations WHERE taskId = :taskId")
    suspend fun deleteOutboxForTask(taskId: String)

    @Query("SELECT EXISTS(SELECT 1 FROM outbox_operations WHERE taskId = :taskId AND opType = 'CREATE')")
    suspend fun hasPendingCreate(taskId: String): Boolean

    @Query(
        "SELECT * FROM outbox_operations WHERE taskId = :taskId AND opType = 'UPDATE' " +
            "ORDER BY createdAt DESC, opId DESC LIMIT 1"
    )
    suspend fun getPendingUpdate(taskId: String): OutboxOperationEntity?

    // #region dao-transaction
    @Transaction
    suspend fun saveLocalMutationAndEnqueue(
        task: TaskEntity,
        opType: OutboxOpType,
        forceOverwrite: Boolean = false,
    ) {
        val pendingUpdate = if (opType == OutboxOpType.UPDATE && !hasPendingCreate(task.id)) {
            getPendingUpdate(task.id)
        } else {
            null
        }
        if (opType == OutboxOpType.DELETE &&
            task.syncStatus == SyncStatus.PENDING_CREATE
        ) {
            deleteOutboxForTask(task.id); deleteHardById(task.id); return
        }
        upsert(task)
        if (opType == OutboxOpType.CREATE) {
            insertOutboxOp(OutboxOperationEntity(taskId = task.id, opType = opType))
        } else if (opType == OutboxOpType.UPDATE && !hasPendingCreate(task.id)) {
            deleteOutboxForTask(task.id)
            insertOutboxOp(
                OutboxOperationEntity(
                    taskId = task.id,
                    opType = opType,
                    forceOverwrite = forceOverwrite,
                    previousAttemptedUpdate = pendingUpdate?.previousAttemptedUpdate,
                    attemptedUpdate = pendingUpdate?.attemptedUpdate,
                )
            )
        } else if (opType == OutboxOpType.DELETE) {
            deleteOutboxForTask(task.id)
            insertOutboxOp(OutboxOperationEntity(taskId = task.id, opType = opType))
        }
    }
    // #endregion dao-transaction
}
