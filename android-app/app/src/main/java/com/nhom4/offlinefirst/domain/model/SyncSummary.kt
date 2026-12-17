package com.nhom4.offlinefirst.domain.model

data class SyncSummary(
    val pendingCount: Int = 0,
    val conflictCount: Int = 0,
    val isSyncing: Boolean = false,
    val lastSyncedAt: Long? = null,
    val lastError: String? = null,
)

enum class ConflictResolution {
    KEEP_LOCAL,
    KEEP_SERVER,
    MERGE_BOTH,
}
