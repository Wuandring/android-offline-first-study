package com.nhom4.offlinefirst.domain.usecase

import com.nhom4.offlinefirst.domain.model.ConflictResolution
import com.nhom4.offlinefirst.domain.model.Task
import com.nhom4.offlinefirst.domain.repository.TaskRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

class ObserveTasksUseCase @Inject constructor(
    private val repository: TaskRepository,
) {
    operator fun invoke(query: String): Flow<List<Task>> = repository.observeTasks(query)
}

class ResolveConflictUseCase @Inject constructor(
    private val repository: TaskRepository,
) {
    suspend operator fun invoke(taskId: String, resolution: ConflictResolution) {
        repository.resolveConflict(taskId, resolution)
    }
}
