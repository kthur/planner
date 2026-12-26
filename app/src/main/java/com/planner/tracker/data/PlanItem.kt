package com.planner.tracker.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "plan_items",
    indices = [Index(value = ["date"]), Index(value = ["goalId"])]
)
data class PlanItem(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val date: Long,
    val goalId: Long? = null,
    val category: String,
    val title: String,
    @ColumnInfo(defaultValue = "0")
    val plannedMinutes: Int = 0,
    @ColumnInfo(defaultValue = "0")
    val plannedCount: Int = 0,
    val scheduledStartTime: Long? = null,
    val scheduledEndTime: Long? = null,
    @ColumnInfo(defaultValue = "'PENDING'")
    val status: String = "PENDING", // PENDING, IN_PROGRESS, DONE, SKIPPED
    val linkedEntryId: Long? = null,
    @ColumnInfo(defaultValue = "0")
    val sortOrder: Int = 0,
    @ColumnInfo(defaultValue = "0")
    val createdAt: Long = System.currentTimeMillis()
)
