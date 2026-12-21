package com.nhom4.offlinefirst.domain.model

enum class TaskPriority(val labelVi: String) {
    LOW("Thấp"),
    MEDIUM("Trung bình"),
    HIGH("Cao"),
}

enum class SyncStatus(val labelVi: String) {
    SYNCED("Đã đồng bộ"),
    PENDING_CREATE("Chờ tạo mới"),
    PENDING_UPDATE("Chờ đồng bộ"),
    PENDING_DELETE("Chờ xóa"),
    CONFLICT("Xung đột"),
    SYNC_FAILED("Lỗi đồng bộ"),
}

data class ConflictSnapshot(
    val serverTitle: String,
    val serverDescription: String,
    val serverVersion: Int,
    val serverPriority: TaskPriority? = null,
    val serverIsCompleted: Boolean? = null,
    val serverUpdatedAt: Long? = null,
    val serverIsDeleted: Boolean? = null,
)

data class Task(
    val id: String,
    val title: String,
    val description: String,
    val priority: TaskPriority,
    val isCompleted: Boolean,
    val version: Int,
    val updatedAt: Long,
    val syncStatus: SyncStatus,
    val conflict: ConflictSnapshot? = null,
    val lastSyncError: String? = null,
)
