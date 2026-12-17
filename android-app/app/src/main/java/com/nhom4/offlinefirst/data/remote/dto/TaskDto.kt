package com.nhom4.offlinefirst.data.remote.dto

import com.nhom4.offlinefirst.data.local.entity.TaskEntity
import com.nhom4.offlinefirst.domain.model.SyncStatus
import com.nhom4.offlinefirst.domain.model.TaskPriority
import kotlinx.serialization.Serializable

@Serializable
data class TaskDto(
    val id: String,
    val title: String,
    val description: String = "",
    val priority: String = "MEDIUM",
    val isCompleted: Boolean = false,
    val version: Int = 1,
    val updatedAt: Long = 0L,
    val isDeleted: Boolean = false,
)

@Serializable
data class TaskListResponseDto(
    val tasks: List<TaskDto>,
    val serverTime: Long,
)

@Serializable
data class CreateTaskRequestDto(
    val id: String,
    val title: String,
    val description: String,
    val priority: String,
    val isCompleted: Boolean,
    val updatedAt: Long,
)

@Serializable
data class UpdateTaskRequestDto(
    val title: String,
    val description: String,
    val priority: String,
    val isCompleted: Boolean,
    val baseVersion: Int,
    val force: Boolean = false,
)

@Serializable
data class DeleteResponseDto(
    val deleted: Boolean,
    val id: String,
    val version: Int? = null,
)

@Serializable
data class ConflictErrorDto(
    val error: String,
    val message: String,
    val serverTask: TaskDto? = null,
)

fun TaskDto.toSyncedEntity(): TaskEntity = TaskEntity(
    id = id,
    title = title,
    description = description,
    priority = runCatching { TaskPriority.valueOf(priority) }.getOrDefault(TaskPriority.MEDIUM),
    isCompleted = isCompleted,
    version = version,
    updatedAt = updatedAt,
    isDeleted = isDeleted,
    syncStatus = SyncStatus.SYNCED,
)
