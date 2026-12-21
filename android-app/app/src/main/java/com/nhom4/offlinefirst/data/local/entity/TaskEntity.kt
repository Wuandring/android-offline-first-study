package com.nhom4.offlinefirst.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.nhom4.offlinefirst.domain.model.ConflictSnapshot
import com.nhom4.offlinefirst.domain.model.SyncStatus
import com.nhom4.offlinefirst.domain.model.Task
import com.nhom4.offlinefirst.domain.model.TaskPriority

// #region task-entity
@Entity(tableName = "tasks")
data class TaskEntity(
    @PrimaryKey val id: String,
    val title: String,
    val description: String,
    val priority: TaskPriority,
    val isCompleted: Boolean,
    val version: Int,
    val updatedAt: Long,
    val isDeleted: Boolean = false,
    val syncStatus: SyncStatus = SyncStatus.SYNCED,
    val conflictServerTitle: String? = null,
    val conflictServerDescription: String? = null,
    val conflictServerPriority: TaskPriority? = null,
    val conflictServerIsCompleted: Boolean? = null,
    val conflictServerUpdatedAt: Long? = null,
    val conflictServerIsDeleted: Boolean? = null,
    val conflictServerVersion: Int? = null,
    val lastSyncError: String? = null,
)
// #endregion task-entity

fun TaskEntity.toDomain(): Task {
    val snapshot = if (
        syncStatus == SyncStatus.CONFLICT &&
        conflictServerTitle != null &&
        conflictServerVersion != null
    ) {
        ConflictSnapshot(
            serverTitle = conflictServerTitle,
            serverDescription = conflictServerDescription.orEmpty(),
            serverVersion = conflictServerVersion,
            serverPriority = conflictServerPriority,
            serverIsCompleted = conflictServerIsCompleted,
            serverUpdatedAt = conflictServerUpdatedAt,
            serverIsDeleted = conflictServerIsDeleted,
        )
    } else {
        null
    }
    return Task(
        id = id,
        title = title,
        description = description,
        priority = priority,
        isCompleted = isCompleted,
        version = version,
        updatedAt = updatedAt,
        syncStatus = syncStatus,
        conflict = snapshot,
        lastSyncError = lastSyncError,
    )
}
