package com.planner.tracker.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "reflections",
    indices = [Index(value = ["periodType", "periodKey"], unique = true, name = "index_reflections_period")]
)
data class Reflection(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val periodType: String, // DAILY, WEEKLY, MONTHLY
    val periodKey: String,  // YYYY-MM-DD, YYYY-Www, YYYY-MM
    @ColumnInfo(defaultValue = "3")
    val rating: Int = 3,
    @ColumnInfo(defaultValue = "''")
    val wins: String = "",
    @ColumnInfo(defaultValue = "''")
    val blockers: String = "",
    @ColumnInfo(defaultValue = "''")
    val nextAction: String = "",
    @ColumnInfo(defaultValue = "0")
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "0")
    val updatedAt: Long = System.currentTimeMillis()
)
