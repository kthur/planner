package com.planner.tracker.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "goals",
    indices = [Index(value = ["category"])]
)
data class Goal(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val yearMonth: String = "",
    val category: String,
    val description: String = "",
    val targetMinutes: Int = 0,
    val targetCount: Int = 0,
    val periodType: String = "MONTHLY", // DAILY, WEEKLY, MONTHLY, CUSTOM
    val deadline: Long = 0,
    val isCompleted: Boolean = false,
    @ColumnInfo(defaultValue = "''")
    val title: String = "",
    @ColumnInfo(defaultValue = "''")
    val periodKey: String = "",
    @ColumnInfo(defaultValue = "0")
    val startDate: Long = 0,
    @ColumnInfo(defaultValue = "0")
    val endDate: Long = 0,
    @ColumnInfo(defaultValue = "'DURATION'")
    val targetType: String = "DURATION", // DURATION, COUNT, BOTH
    @ColumnInfo(defaultValue = "1")
    val autoComplete: Boolean = true,
    @ColumnInfo(defaultValue = "'ACTIVE'")
    val status: String = "ACTIVE", // ACTIVE, COMPLETED, ARCHIVED
    val completedAt: Long? = null,
    @ColumnInfo(defaultValue = "0")
    val createdAt: Long = 0
) {
    val displayTitle: String
        get() = title.ifBlank { description }

    val effectiveCompleted: Boolean
        get() = status == "COMPLETED" || isCompleted

    val effectiveTargetType: String
        get() = when {
            targetMinutes > 0 && targetCount > 0 -> "BOTH"
            targetCount > 0 && targetMinutes == 0 -> "COUNT"
            targetType == "COUNT" || targetType == "BOTH" || targetType == "DURATION" -> targetType
            else -> "DURATION"
        }
}
