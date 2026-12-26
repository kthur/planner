package com.planner.tracker.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "templates")
data class Template(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val category: String,
    val note: String = "",
    val durationMinutes: Int = 0,
    val entryType: String = "DURATION",
    val defaultCount: Int = 1,
    val locationName: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val goalId: Long? = null,
    @ColumnInfo(defaultValue = "0")
    val sortOrder: Int = 0,
    val usageCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)
