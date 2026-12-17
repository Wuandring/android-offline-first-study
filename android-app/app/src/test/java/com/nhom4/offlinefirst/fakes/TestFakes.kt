package com.nhom4.offlinefirst.fakes

import com.nhom4.offlinefirst.core.network.NetworkMonitor
import com.nhom4.offlinefirst.data.remote.TaskApiService
import com.nhom4.offlinefirst.data.remote.dto.ConflictErrorDto
import com.nhom4.offlinefirst.data.remote.dto.CreateTaskRequestDto
import com.nhom4.offlinefirst.data.remote.dto.DeleteResponseDto
import com.nhom4.offlinefirst.data.remote.dto.TaskDto
import com.nhom4.offlinefirst.data.remote.dto.TaskListResponseDto
import com.nhom4.offlinefirst.data.remote.dto.UpdateTaskRequestDto
import com.nhom4.offlinefirst.data.sync.SyncScheduler
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class FakeNetworkMonitor(initialOnline: Boolean = true) : NetworkMonitor {
    val state = MutableStateFlow(initialOnline)
    override val isOnline: Flow<Boolean> = state
}

class FakeSyncScheduler : SyncScheduler {
    var immediateSyncCount = 0
    var periodicSyncCount = 0

    override fun enqueueImmediateSync() {
        immediateSyncCount++
    }

    override fun schedulePeriodicSync() {
        periodicSyncCount++
    }
}

class FakeTaskApiService(
    private val json: Json = Json { ignoreUnknownKeys = true; encodeDefaults = true },
) : TaskApiService {

    val remoteTasks = linkedMapOf<String, TaskDto>()
    var nextIOException: IOException? = null
    var nextHttp500: Boolean = false
    var artificialDelayMs: Long = 0L
    var createCalls = 0
    var updateCalls = 0
    var deleteCalls = 0

    private suspend fun checkFaults() {
        if (artificialDelayMs > 0) delay(artificialDelayMs)
        nextIOException?.let { throw it }
        if (nextHttp500) {
            throw HttpException(
                Response.error<TaskDto>(
                    500,
                    """{"error":"SERVER_ERROR"}""".toResponseBody("application/json".toMediaType()),
                )
            )
        }
    }

    override suspend fun getTasks(): TaskListResponseDto {
        checkFaults()
        return TaskListResponseDto(tasks = remoteTasks.values.toList(), serverTime = 1000L)
    }

    override suspend fun createTask(request: CreateTaskRequestDto): TaskDto {
        checkFaults()
        createCalls++
        remoteTasks[request.id]?.let { return it }
        val dto = TaskDto(
            id = request.id,
            title = request.title,
            description = request.description,
            priority = request.priority,
            isCompleted = request.isCompleted,
            version = 1,
            updatedAt = request.updatedAt,
            isDeleted = false,
        )
        remoteTasks[request.id] = dto
        return dto
    }

    override suspend fun updateTask(id: String, request: UpdateTaskRequestDto): TaskDto {
        checkFaults()
        updateCalls++
        val existing = remoteTasks[id]
            ?: throw HttpException(
                Response.error<TaskDto>(404, """{"error":"NOT_FOUND"}""".toResponseBody("application/json".toMediaType()))
            )

        if (!request.force && request.baseVersion != existing.version) {
            val conflictBody = json.encodeToString(
                ConflictErrorDto(
                    error = "VERSION_CONFLICT",
                    message = "Version mismatch",
                    serverTask = existing,
                )
            )
            throw HttpException(
                Response.error<TaskDto>(409, conflictBody.toResponseBody("application/json".toMediaType()))
            )
        }

        val updated = existing.copy(
            title = request.title,
            description = request.description,
            priority = request.priority,
            isCompleted = request.isCompleted,
            version = existing.version + 1,
            updatedAt = existing.updatedAt + 100,
        )
        remoteTasks[id] = updated
        return updated
    }

    override suspend fun deleteTask(id: String): DeleteResponseDto {
        checkFaults()
        deleteCalls++
        val existing = remoteTasks[id]
        if (existing != null) {
            remoteTasks[id] = existing.copy(isDeleted = true, version = existing.version + 1)
        }
        return DeleteResponseDto(deleted = true, id = id, version = remoteTasks[id]?.version)
    }
}
