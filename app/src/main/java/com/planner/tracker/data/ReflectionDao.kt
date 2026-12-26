package com.planner.tracker.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ReflectionDao {
    @Query("SELECT * FROM reflections ORDER BY updatedAt DESC")
    suspend fun allForBackup(): List<Reflection>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun restore(reflections: List<Reflection>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(reflection: Reflection): Long

    @Query("SELECT * FROM reflections WHERE periodType = :periodType AND periodKey = :periodKey LIMIT 1")
    fun observeByPeriod(periodType: String, periodKey: String): Flow<Reflection?>

    @Query("SELECT * FROM reflections WHERE periodType = :periodType AND periodKey = :periodKey LIMIT 1")
    suspend fun getByPeriodOnce(periodType: String, periodKey: String): Reflection?

    @Query("SELECT * FROM reflections ORDER BY updatedAt DESC")
    fun getAll(): Flow<List<Reflection>>
}
