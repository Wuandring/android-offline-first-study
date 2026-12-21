package com.nhom4.offlinefirst.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class OutboxOpType {
    CREATE,
    UPDATE,
    DELETE,
}

// #region outbox-entity
@Entity(
    tableName = "outbox_operations",
    indices = [Index(value = ["taskId"]), Index(value = ["createdAt"])],
)
data class OutboxOperationEntity(
    @PrimaryKey(autoGenerate = true) val opId: Long = 0,
    val taskId: String,
    val opType: OutboxOpType,
    val createdAt: Long = System.currentTimeMillis(),
    val retryCount: Int = 0,
    val lastError: String? = null,
    val forceOverwrite: Boolean = false,
    val previousAttemptedUpdate: String? = null,
    val attemptedUpdate: String? = null,
)
// #endregion outbox-entity
