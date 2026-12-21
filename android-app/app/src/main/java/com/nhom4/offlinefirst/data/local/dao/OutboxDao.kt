package com.nhom4.offlinefirst.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.nhom4.offlinefirst.data.local.entity.OutboxOperationEntity

@Dao
interface OutboxDao {
    @Query("SELECT * FROM outbox_operations ORDER BY createdAt ASC, opId ASC")
    suspend fun getAllPendingOrdered(): List<OutboxOperationEntity>

    @Insert
    suspend fun insert(op: OutboxOperationEntity)

    @Query("DELETE FROM outbox_operations WHERE opId = :opId")
    suspend fun deleteById(opId: Long)

    @Query("DELETE FROM outbox_operations WHERE taskId = :taskId")
    suspend fun deleteByTaskId(taskId: String)

    @Query(
        "SELECT * FROM outbox_operations WHERE taskId = :taskId AND opType = 'UPDATE' " +
            "ORDER BY createdAt DESC, opId DESC LIMIT 1"
    )
    suspend fun getPendingUpdateByTaskId(taskId: String): OutboxOperationEntity?

    @Query(
        """
        UPDATE outbox_operations
        SET previousAttemptedUpdate = attemptedUpdate, attemptedUpdate = :requestJson
        WHERE taskId = :taskId AND opType = 'UPDATE'
          AND (attemptedUpdate IS NULL OR attemptedUpdate != :requestJson)
        """
    )
    suspend fun recordUpdateAttempt(taskId: String, requestJson: String)

    @Query("UPDATE outbox_operations SET retryCount = retryCount + 1, lastError = :error WHERE opId = :opId")
    suspend fun incrementRetry(opId: Long, error: String)
}
