package com.nhom4.offlinefirst.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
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
                            text = if (uiState.isOnline) "Online • SSOT Room" else "Offline • Lưu cục bộ",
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
                            tint = if (uiState.isSimulatedOffline) BlueprintColors.ConflictRed else BlueprintColors.Teal,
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
                                tint = BlueprintColors.Teal,
                            )
                        }
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = BlueprintColors.Teal,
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
                placeholder = { Text("Tìm kiếm tác vụ...", maxLines = 1) },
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
                LazyColumn(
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

private data class BannerInfo(
    val bg: Color,
    val fg: Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val message: String,
    val clickableToSettings: Boolean = false,
)

@Composable
private fun SyncBanner(
    uiState: TaskListUiState,
    onOpenServerSettings: () -> Unit,
) {
    val summary = uiState.syncSummary
    val bannerInfo = when {
        !uiState.isOnline -> BannerInfo(
            bg = BlueprintColors.OfflineBlueSoft,
            fg = BlueprintColors.OfflineBlue,
            icon = Icons.Default.CloudOff,
            message = "Chế độ Offline: Mọi thay đổi được lưu Room & xếp hàng Outbox (${summary.pendingCount} chờ sync).",
        )
        summary.conflictCount > 0 -> BannerInfo(
            bg = BlueprintColors.ConflictRedSoft,
            fg = BlueprintColors.ConflictRed,
            icon = Icons.Default.Warning,
            message = "Có ${summary.conflictCount} tác vụ xung đột với Server. Vui lòng chọn bản giữ lại.",
        )
        !summary.lastError.isNullOrBlank() -> BannerInfo(
            bg = BlueprintColors.ConflictRedSoft,
            fg = BlueprintColors.ConflictRed,
            icon = Icons.Default.Warning,
            message = "Lỗi đồng bộ: ${summary.lastError}. Chạm để kiểm tra cấu hình Server.",
            clickableToSettings = true,
        )
        summary.pendingCount > 0 -> BannerInfo(
            bg = BlueprintColors.PendingAmberSoft,
            fg = BlueprintColors.PendingAmber,
            icon = Icons.Default.CloudUpload,
            message = "Đang có ${summary.pendingCount} thao tác trong Outbox chờ WorkManager đồng bộ.",
        )
        else -> null
    }

    if (bannerInfo != null) {
        Surface(
            onClick = if (bannerInfo.clickableToSettings) onOpenServerSettings else ({}),
            enabled = bannerInfo.clickableToSettings,
            shape = RoundedCornerShape(10.dp),
            color = bannerInfo.bg,
            border = BorderStroke(1.dp, bannerInfo.fg.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(bannerInfo.icon, contentDescription = null, tint = bannerInfo.fg, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = bannerInfo.message,
                    color = bannerInfo.fg,
                    style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}
