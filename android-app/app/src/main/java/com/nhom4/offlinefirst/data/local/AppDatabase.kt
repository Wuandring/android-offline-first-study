package com.nhom4.offlinefirst.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.nhom4.offlinefirst.data.local.dao.OutboxDao
import com.nhom4.offlinefirst.data.local.dao.TaskDao
import com.nhom4.offlinefirst.data.local.entity.OutboxOperationEntity
import com.nhom4.offlinefirst.data.local.entity.TaskEntity

@Database(
    entities = [TaskEntity::class, OutboxOperationEntity::class],
    version = 2,
    exportSchema = true,
)
@TypeConverters(SyncTypeConverters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun outboxDao(): OutboxDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN conflictServerPriority TEXT")
                db.execSQL("ALTER TABLE tasks ADD COLUMN conflictServerIsCompleted INTEGER")
                db.execSQL("ALTER TABLE tasks ADD COLUMN conflictServerUpdatedAt INTEGER")
                db.execSQL("ALTER TABLE tasks ADD COLUMN conflictServerIsDeleted INTEGER")
            }
        }
    }
}
