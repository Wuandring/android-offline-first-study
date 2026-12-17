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

    @Query("UPDATE outbox_operations SET retryCount = retryCount + 1, lastError = :error WHERE opId = :opId")
    suspend fun incrementRetry(opId: Long, error: String)
}
