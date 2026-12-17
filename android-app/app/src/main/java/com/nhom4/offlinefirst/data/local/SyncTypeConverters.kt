package com.nhom4.offlinefirst.data.local

import androidx.room.TypeConverter
import com.nhom4.offlinefirst.data.local.entity.OutboxOpType
import com.nhom4.offlinefirst.domain.model.SyncStatus
import com.nhom4.offlinefirst.domain.model.TaskPriority

class SyncTypeConverters {
    @TypeConverter
    fun fromTaskPriority(value: TaskPriority): String = value.name

    @TypeConverter
    fun toTaskPriority(value: String): TaskPriority =
        runCatching { TaskPriority.valueOf(value) }.getOrDefault(TaskPriority.MEDIUM)

    @TypeConverter
    fun fromSyncStatus(value: SyncStatus): String = value.name

    @TypeConverter
    fun toSyncStatus(value: String): SyncStatus =
        runCatching { SyncStatus.valueOf(value) }.getOrDefault(SyncStatus.SYNCED)

    @TypeConverter
    fun fromOutboxOpType(value: OutboxOpType): String = value.name

    @TypeConverter
    fun toOutboxOpType(value: String): OutboxOpType = OutboxOpType.valueOf(value)
}
