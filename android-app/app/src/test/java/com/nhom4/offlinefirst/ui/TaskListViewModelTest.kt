package com.nhom4.offlinefirst.ui

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import com.nhom4.offlinefirst.core.network.NetworkSimulationController
import com.nhom4.offlinefirst.data.remote.ServerEndpointConfig
import com.nhom4.offlinefirst.domain.model.ConflictResolution
import com.nhom4.offlinefirst.domain.model.SyncStatus
import com.nhom4.offlinefirst.domain.model.SyncSummary
import com.nhom4.offlinefirst.domain.model.Task
import com.nhom4.offlinefirst.domain.model.TaskPriority
import com.nhom4.offlinefirst.domain.repository.TaskRepository
import com.nhom4.offlinefirst.domain.usecase.ObserveTasksUseCase
import com.nhom4.offlinefirst.domain.usecase.ResolveConflictUseCase
import com.nhom4.offlinefirst.fakes.FakeNetworkMonitor
import com.nhom4.offlinefirst.util.MainDispatcherRule
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TaskListViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private class FakeTaskRepository : TaskRepository {
        val tasksFlow = MutableStateFlow(
            listOf(
                Task("1", "Room SSOT", "Database", TaskPriority.HIGH, false, 1, 100L, SyncStatus.SYNCED),
                Task("2", "WorkManager Sync", "Background", TaskPriority.MEDIUM, false, 1, 200L, SyncStatus.PENDING_UPDATE),
            )
        )
        val syncSummaryFlow = MutableStateFlow(SyncSummary(pendingCount = 1))
        val queries = mutableListOf<String>()
        var triggerSyncCalls = 0

        override fun observeTasks(query: String): Flow<List<Task>> {
            queries.add(query)
            return tasksFlow.map { list ->
                if (query.isBlank()) list else list.filter { it.title.contains(query, ignoreCase = true) }
            }
        }

        override fun observeSyncSummary(): Flow<SyncSummary> = syncSummaryFlow
        override suspend fun createTask(title: String, description: String, priority: TaskPriority): String = "new"
        override suspend fun updateTask(taskId: String, title: String, description: String, priority: TaskPriority) {}
        override suspend fun toggleCompleted(taskId: String) {}
        override suspend fun deleteTask(taskId: String) {}
        override suspend fun resolveConflict(taskId: String, resolution: ConflictResolution) {}
        override fun triggerSyncNow() { triggerSyncCalls++ }
        override suspend fun syncNowBlocking() {}
    }

    private val fakeEndpointConfig = object : ServerEndpointConfig {
        private val url = MutableStateFlow("http://10.0.2.2:3000/")
        override val baseUrl = url
        override fun updateBaseUrl(raw: String): Result<String> = Result.success(raw).onSuccess { url.value = it }
        override suspend fun checkHealth(rawUrl: String): Result<String> = Result.success("OK")
    }

    private fun createViewModel(
        savedStateHandle: SavedStateHandle = SavedStateHandle(),
        repo: FakeTaskRepository = FakeTaskRepository(),
        networkMonitor: FakeNetworkMonitor = FakeNetworkMonitor(true),
    ): TaskListViewModel = TaskListViewModel(
        savedStateHandle = savedStateHandle,
        observeTasksUseCase = ObserveTasksUseCase(repo),
        resolveConflictUseCase = ResolveConflictUseCase(repo),
        repository = repo,
        networkMonitor = networkMonitor,
        simulationController = NetworkSimulationController(),
        serverEndpointConfig = fakeEndpointConfig,
    )

    // #region turbine-flow-test
    @Test
    fun `only the last query reaches the repository after 300ms of silence`() = runTest {
        val repo = FakeTaskRepository()
        val vm = createViewModel(repo = repo)

        vm.uiState.test {
            assertTrue(awaitItem().isLoading)
            advanceTimeBy(301)
            assertEquals(2, awaitItem().tasks.size)

            vm.onSearchQueryChange("W")
            advanceTimeBy(150)
            assertEquals("W", awaitItem().searchQuery)
            vm.onSearchQueryChange("Work")
            runCurrent()
            assertEquals("Work", awaitItem().searchQuery)

            advanceTimeBy(300) // Work at the exact deadline is still queued.
            expectNoEvents()
            assertEquals(listOf(""), repo.queries)
            runCurrent()
            assertEquals(listOf("", "Work"), repo.queries)
            assertEquals("WorkManager Sync", awaitItem().tasks.single().title)
        }
    }
    // #endregion turbine-flow-test

    @Test
    fun `network reconnect auto-triggers sync and updates isOnline state`() = runTest {
        val repo = FakeTaskRepository()
        val networkMonitor = FakeNetworkMonitor(initialOnline = false)
        val vm = createViewModel(repo = repo, networkMonitor = networkMonitor)

        vm.uiState.test {
            awaitItem() // initial loading
            advanceTimeBy(301)
            val offlineState = awaitItem()
            assertFalse(offlineState.isOnline)

            networkMonitor.state.value = true
            runCurrent()
            val onlineState = awaitItem()
            assertTrue(onlineState.isOnline)
            assertEquals(1, repo.triggerSyncCalls)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `SavedStateHandle restores searchQuery and filter across process death`() = runTest {
        val saved = SavedStateHandle(
            mapOf(
                "search_query" to "Work",
                "selected_filter" to TaskFilter.PENDING,
            )
        )
        val vm = createViewModel(savedStateHandle = saved)

        vm.uiState.test {
            awaitItem()
            advanceTimeBy(301)
            val restored = awaitItem()
            assertEquals("Work", restored.searchQuery)
            assertEquals(TaskFilter.PENDING, restored.selectedFilter)
            assertEquals(1, restored.tasks.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `manual sync emits one-off ShowSnackbar event`() = runTest {
        val vm = createViewModel()
        vm.events.test {
            vm.onManualSync()
            runCurrent()
            val event = awaitItem()
            assertTrue(event is TaskUiEvent.ShowSnackbar)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
