package com.nhom4.offlinefirst.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.nhom4.offlinefirst.data.local.dao.OutboxDao
import com.nhom4.offlinefirst.data.local.dao.TaskDao
import com.nhom4.offlinefirst.data.local.entity.OutboxOperationEntity
import com.nhom4.offlinefirst.data.local.entity.TaskEntity

@Database(
    entities = [TaskEntity::class, OutboxOperationEntity::class],
    version = 1,
    exportSchema = true,
)
@TypeConverters(SyncTypeConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun outboxDao(): OutboxDao
}
