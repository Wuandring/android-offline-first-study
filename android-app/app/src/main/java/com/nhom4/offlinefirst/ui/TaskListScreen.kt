package com.nhom4.offlinefirst.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nhom4.offlinefirst.domain.model.Task
import com.nhom4.offlinefirst.ui.components.ConflictResolutionDialog
import com.nhom4.offlinefirst.ui.components.ServerSettingsDialog
import com.nhom4.offlinefirst.ui.components.TaskEditorDialog
import com.nhom4.offlinefirst.ui.components.TaskItemCard
import com.nhom4.offlinefirst.ui.theme.BlueprintColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskListScreen(viewModel: TaskListViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val serverUrl by viewModel.serverUrl.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var showCreateDialog by remember { mutableStateOf(false) }
    var showServerDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<Task?>(null) }
    var resolvingConflictTask by remember { mutableStateOf<Task?>(null) }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is TaskUiEvent.ShowSnackbar -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    Scaffold(
        containerColor = BlueprintColors.Canvas,
        snackbarHost = {
            SnackbarHost(snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = BlueprintColors.Ink,
                    contentColor = Color.White,
                )
            }
        },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = BlueprintColors.Surface),
                title = {
                    Column {
                        Text("OfflineFirst Tasks", fontWeight = FontWeight.Bold)
                        Text(
                            text = if (uiState.isOnline) "Online" else "Offline",
                            color = if (uiState.isOnline) BlueprintColors.SyncedGreen else BlueprintColors.OfflineBlue,
                            style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::onToggleSimulatedOffline) {
                        Icon(
                            imageVector = if (uiState.isSimulatedOffline) Icons.Default.WifiOff else Icons.Default.Wifi,
                            contentDescription = "Giả lập Offline",
                            tint = if (uiState.isSimulatedOffline) BlueprintColors.ConflictRed else BlueprintColors.Indigo,
                        )
                    }
                    IconButton(onClick = { showServerDialog = true }) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Cấu hình Server",
                            tint = BlueprintColors.Muted,
                        )
                    }
                    IconButton(onClick = viewModel::onManualSync) {
                        if (uiState.syncSummary.isSyncing) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = "Đồng bộ ngay",
                                tint = BlueprintColors.Indigo,
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = BlueprintColors.Indigo,
                contentColor = Color.White,
            ) {
                Icon(Icons.Default.Add, contentDescription = "Thêm tác vụ")
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            SyncBanner(
                uiState = uiState,
                onOpenServerSettings = { showServerDialog = true },
            )

            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = viewModel::onSearchQueryChange,
                placeholder = { Text("Tìm công việc", maxLines = 1) },
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = Color.White,
                    focusedContainerColor = Color.White,
                ),
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                            Icon(Icons.Default.Close, contentDescription = "Xóa từ khóa")
                        }
                    }
                },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(TaskFilter.entries) { filter ->
                    FilterChip(
                        selected = uiState.selectedFilter == filter,
                        onClick = { viewModel.onFilterChange(filter) },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BlueprintColors.Indigo,
                            selectedLabelColor = Color.White,
                            containerColor = Color.White,
                        ),
                        label = { Text(filter.labelVi) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (uiState.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (uiState.tasks.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Không có tác vụ nào phù hợp. Nhấn + để tạo mới!",
                        color = BlueprintColors.Muted,
                    )
                }
            } else {
                val listState = rememberLazyListState()
                // Keep new or newly matched tasks visible after Room updates the list.
                LaunchedEffect(uiState.tasks.firstOrNull()?.id, uiState.selectedFilter) {
                    listState.scrollToItem(0)
                }
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 88.dp),
                ) {
                    items(uiState.tasks, key = { it.id }) { task ->
                        TaskItemCard(
                            task = task,
                            onToggleCompleted = { viewModel.onToggleCompleted(task.id) },
                            onEdit = { editingTask = task },
                            onDelete = { viewModel.onDeleteTask(task.id) },
                            onResolveConflict = { resolvingConflictTask = task },
                        )
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        TaskEditorDialog(
            initialTask = null,
            onDismiss = { showCreateDialog = false },
            onSave = { title, desc, priority ->
                viewModel.onCreateTask(title, desc, priority)
                showCreateDialog = false
            },
        )
    }

    editingTask?.let { task ->
        TaskEditorDialog(
            initialTask = task,
            onDismiss = { editingTask = null },
            onSave = { title, desc, priority ->
                viewModel.onUpdateTask(task.id, title, desc, priority)
                editingTask = null
            },
        )
    }

    resolvingConflictTask?.let { task ->
        ConflictResolutionDialog(
            task = task,
            onResolve = { resolution ->
                viewModel.onResolveConflict(task.id, resolution)
                resolvingConflictTask = null
            },
            onDismiss = { resolvingConflictTask = null },
        )
    }

    if (showServerDialog) {
        ServerSettingsDialog(
            currentUrl = serverUrl,
            onTestConnection = viewModel::testServerConnection,
            onSave = viewModel::onSaveServerUrl,
            onDismiss = { showServerDialog = false },
        )
    }
}

@Composable
private fun SyncBanner(uiState: TaskListUiState, onOpenServerSettings: () -> Unit) {
    val summary = uiState.syncSummary
    val offline = !uiState.isOnline
    val error = !summary.lastError.isNullOrBlank()
    val (status, accent) = when {
        offline -> "Offline" to BlueprintColors.OfflineBlue
        summary.conflictCount > 0 -> "${summary.conflictCount} xung đột" to BlueprintColors.ConflictRed
        summary.isSyncing -> "Đang gửi" to BlueprintColors.Indigo
        error -> "Lỗi đồng bộ" to BlueprintColors.ConflictRed
        summary.pendingCount > 0 -> "Chờ gửi" to BlueprintColors.PendingAmber
        summary.lastSyncedAt != null -> "Đã đồng bộ" to BlueprintColors.SyncedGreen
        else -> "Chưa đồng bộ" to BlueprintColors.Muted
    }
    val tint by animateColorAsState(accent, label = "sync")
    Surface(
        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        shape = RoundedCornerShape(18.dp),
        color = if (offline) BlueprintColors.OfflineBlueSoft else Color.White,
        border = BorderStroke(1.dp, if (offline || error) tint else BlueprintColors.Border),
    ) {
        Column(Modifier.padding(vertical = 12.dp, horizontal = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                @Composable
                fun Stage(name: String, detail: String, icon: androidx.compose.ui.graphics.vector.ImageVector, color: Color) {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(icon, null, Modifier.background(color.copy(alpha = .10f), RoundedCornerShape(12.dp))
                            .padding(7.dp).size(20.dp), tint = color)
                        Text(name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text(detail, color = color, style = MaterialTheme.typography.labelMedium)
                    }
                }
                Stage("Room", "Trên máy", Icons.Default.Storage, BlueprintColors.Indigo)
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(16.dp), tint = BlueprintColors.Muted)
                Stage("Outbox", "${summary.pendingCount} chờ gửi", Icons.Default.CloudUpload,
                    if (summary.pendingCount > 0) BlueprintColors.PendingAmber else BlueprintColors.Indigo)
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(16.dp), tint = tint)
                Stage("Server", status, if (offline) Icons.Default.CloudOff else Icons.Default.Cloud, tint)
            }
            if (error && !offline && summary.conflictCount == 0 && !summary.isSyncing) {
                Surface(onClick = onOpenServerSettings, color = BlueprintColors.ConflictRedSoft,
                    shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    Text(summary.lastError.orEmpty(), Modifier.padding(8.dp), color = tint,
                        style = MaterialTheme.typography.labelMedium, maxLines = 2)
                }
            }
        }
    }
}
