package com.planner.tracker.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "entries", indices = [androidx.room.Index(value = ["date"])])
data class Entry(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val date: Long,
    val category: String,
    val minutes: Int = 0,
    val note: String = "",
    val startTime: Long = 0,
    val endTime: Long = 0,
    val entryType: String = "DURATION",
    val count: Int = 0,
    val calendarEventId: Long? = null,
    val photoUri: String? = null,
    val photoUrl: String? = null,
    val isSynced: Boolean = false,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val locationName: String? = null,
    @androidx.room.ColumnInfo(defaultValue = "''")
    val syncId: String = java.util.UUID.randomUUID().toString(),
    val legacyId: Long? = null
)

data class DailyCategoryStat(
    val date: Long,
    val category: String,
    val totalMinutes: Int,
    val totalCount: Int
)

@Entity(tableName = "pending_deletes", primaryKeys = ["syncId", "uid", "groupId"])
data class PendingDelete(
    val syncId: String,
    val legacyId: Long?,
    val uid: String,
    val groupId: String
)
