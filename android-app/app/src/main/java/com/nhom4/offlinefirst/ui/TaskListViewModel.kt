package com.nhom4.offlinefirst.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nhom4.offlinefirst.core.network.NetworkMonitor
import com.nhom4.offlinefirst.core.network.NetworkSimulationController
import com.nhom4.offlinefirst.data.remote.ServerEndpointConfig
import com.nhom4.offlinefirst.domain.model.ConflictResolution
import com.nhom4.offlinefirst.domain.model.SyncStatus
import com.nhom4.offlinefirst.domain.model.Task
import com.nhom4.offlinefirst.domain.model.TaskPriority
import com.nhom4.offlinefirst.domain.repository.TaskRepository
import com.nhom4.offlinefirst.domain.usecase.ObserveTasksUseCase
import com.nhom4.offlinefirst.domain.usecase.ResolveConflictUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class TaskListViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val observeTasksUseCase: ObserveTasksUseCase,
    private val resolveConflictUseCase: ResolveConflictUseCase,
    private val repository: TaskRepository,
    private val networkMonitor: NetworkMonitor,
    private val simulationController: NetworkSimulationController,
    private val serverEndpointConfig: ServerEndpointConfig,
) : ViewModel() {

    val serverUrl: StateFlow<String> = serverEndpointConfig.baseUrl

    // #region saved-state-handle
    private val searchQuery = savedStateHandle.getStateFlow(KEY_QUERY, "")
    private val selectedFilter = savedStateHandle.getStateFlow(KEY_FILTER, TaskFilter.ALL)
    // #endregion saved-state-handle

    private val _events = Channel<TaskUiEvent>(Channel.BUFFERED)
    val events: Flow<TaskUiEvent> = _events.receiveAsFlow()

    // #region viewmodel-flow-pipeline
    private val filteredTasksFlow: Flow<List<Task>> = searchQuery
        .debounce(300L)
        .distinctUntilChanged()
        .flatMapLatest { query -> observeTasksUseCase(query) }

    val uiState: StateFlow<TaskListUiState> = combine(
        filteredTasksFlow, searchQuery, selectedFilter,
        networkMonitor.isOnline, simulationController.isSimulatedOffline,
        repository.observeSyncSummary(),
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val tasks = values[0] as List<Task>
        val filter = values[2] as TaskFilter
        val visible = when (filter) {
            TaskFilter.ALL -> tasks
            TaskFilter.PENDING -> tasks.filter {
                it.syncStatus == SyncStatus.PENDING_CREATE || it.syncStatus == SyncStatus.PENDING_UPDATE
            }
            TaskFilter.CONFLICT -> tasks.filter { it.syncStatus == SyncStatus.CONFLICT }
            TaskFilter.COMPLETED -> tasks.filter { it.isCompleted }
        }
        TaskListUiState(
            visible, values[1] as String, filter,
            values[3] as Boolean, values[4] as Boolean,
            values[5] as com.nhom4.offlinefirst.domain.model.SyncSummary, isLoading = false,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), TaskListUiState(isLoading = true))
    // #endregion viewmodel-flow-pipeline

    init {
        observeReconnectAndAutoSync()
    }

    private fun observeReconnectAndAutoSync() {
        viewModelScope.launch {
            var wasOnline: Boolean? = null
            networkMonitor.isOnline.collect { online ->
                if (wasOnline == false && online) {
                    repository.triggerSyncNow()
                }
                wasOnline = online
            }
        }
    }

    fun onSearchQueryChange(query: String) {
        savedStateHandle[KEY_QUERY] = query
    }

    fun onFilterChange(filter: TaskFilter) {
        savedStateHandle[KEY_FILTER] = filter
    }

    fun onToggleSimulatedOffline() {
        simulationController.toggleOfflineMode()
        val nowOffline = simulationController.isSimulatedOffline.value
        emitEvent(
            if (nowOffline) "Đã bật giả lập Mất mạng (Offline)"
            else "Đã khôi phục mạng — đang đồng bộ lại"
        )
    }

    fun onManualSync() {
        repository.triggerSyncNow()
        emitEvent("Đang kích hoạt đồng bộ...")
    }

    suspend fun testServerConnection(rawUrl: String): Result<String> =
        serverEndpointConfig.checkHealth(rawUrl)

    fun onSaveServerUrl(rawUrl: String): Result<String> =
        serverEndpointConfig.updateBaseUrl(rawUrl).onSuccess { savedUrl ->
            repository.triggerSyncNow()
            emitEvent("Đã lưu server: $savedUrl — đang đồng bộ lại")
        }

    fun onCreateTask(title: String, description: String, priority: TaskPriority) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.createTask(title, description, priority)
            val offlineNote = if (!uiState.value.isOnline) " (đã lưu vào Outbox chờ có mạng)" else ""
            emitEvent("Đã thêm tác vụ mới$offlineNote")
        }
    }

    fun onUpdateTask(taskId: String, title: String, description: String, priority: TaskPriority) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.updateTask(taskId, title, description, priority)
            emitEvent("Đã cập nhật tác vụ")
        }
    }

    fun onToggleCompleted(taskId: String) {
        viewModelScope.launch {
            repository.toggleCompleted(taskId)
        }
    }

    fun onDeleteTask(taskId: String) {
        viewModelScope.launch {
            repository.deleteTask(taskId)
            emitEvent("Đã xóa tác vụ")
        }
    }

    fun onResolveConflict(taskId: String, resolution: ConflictResolution) {
        viewModelScope.launch {
            resolveConflictUseCase(taskId, resolution)
            val label = when (resolution) {
                ConflictResolution.KEEP_LOCAL -> "Giữ bản Local và đẩy lại lên Server"
                ConflictResolution.KEEP_SERVER -> "Đã áp dụng bản Server"
                ConflictResolution.MERGE_BOTH -> "Đã gộp cả hai phiên bản"
            }
            emitEvent(label)
        }
    }

    private fun emitEvent(message: String) {
        viewModelScope.launch {
            _events.send(TaskUiEvent.ShowSnackbar(message))
        }
    }

    companion object {
        private const val KEY_QUERY = "search_query"
        private const val KEY_FILTER = "selected_filter"
    }
}
