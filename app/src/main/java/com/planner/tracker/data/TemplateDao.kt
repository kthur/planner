package com.planner.tracker.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TemplateDao {
    @Query("SELECT * FROM templates ORDER BY sortOrder ASC, usageCount DESC, createdAt DESC")
    suspend fun allForBackup(): List<Template>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(template: Template): Long

    @Insert
    suspend fun restore(templates: List<Template>)

    @Update
    suspend fun update(template: Template)

    @Delete
    suspend fun delete(template: Template)

    @Query("SELECT * FROM templates ORDER BY sortOrder ASC, usageCount DESC, createdAt DESC")
    fun getAll(): Flow<List<Template>>

    @Query("UPDATE templates SET usageCount = usageCount + 1 WHERE id = :id")
    suspend fun incrementUsage(id: Long)

    @Query("UPDATE templates SET goalId = NULL WHERE goalId = :goalId")
    suspend fun clearGoalId(goalId: Long)
}
