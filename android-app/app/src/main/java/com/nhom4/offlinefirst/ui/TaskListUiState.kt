package com.nhom4.offlinefirst.ui

import com.nhom4.offlinefirst.domain.model.SyncSummary
import com.nhom4.offlinefirst.domain.model.Task

enum class TaskFilter(val labelVi: String) {
    ALL("Tất cả"),
    PENDING("Chờ sync"),
    CONFLICT("Xung đột"),
    COMPLETED("Hoàn thành"),
}

// #region ui-state-udf
data class TaskListUiState(
    val tasks: List<Task> = emptyList(),
    val searchQuery: String = "",
    val selectedFilter: TaskFilter = TaskFilter.ALL,
    val isOnline: Boolean = true,
    val isSimulatedOffline: Boolean = false,
    val syncSummary: SyncSummary = SyncSummary(),
    val isLoading: Boolean = true,
)

sealed interface TaskUiEvent {
    data class ShowSnackbar(val message: String) : TaskUiEvent
}
// #endregion ui-state-udf
