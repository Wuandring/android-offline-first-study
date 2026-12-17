package com.nhom4.offlinefirst.domain.repository

import com.nhom4.offlinefirst.domain.model.ConflictResolution
import com.nhom4.offlinefirst.domain.model.SyncSummary
import com.nhom4.offlinefirst.domain.model.Task
import com.nhom4.offlinefirst.domain.model.TaskPriority
import kotlinx.coroutines.flow.Flow

interface TaskRepository {
    fun observeTasks(query: String): Flow<List<Task>>
    fun observeSyncSummary(): Flow<SyncSummary>

    suspend fun createTask(title: String, description: String, priority: TaskPriority): String
    suspend fun updateTask(taskId: String, title: String, description: String, priority: TaskPriority)
    suspend fun toggleCompleted(taskId: String)
    suspend fun deleteTask(taskId: String)
    suspend fun resolveConflict(taskId: String, resolution: ConflictResolution)

    fun triggerSyncNow()
    suspend fun syncNowBlocking()
}
