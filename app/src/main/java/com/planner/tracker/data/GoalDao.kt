package com.planner.tracker.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface GoalDao {
    @Query("SELECT * FROM goals")
    suspend fun allForBackup(): List<Goal>

    @Insert
    suspend fun restore(goals: List<Goal>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(goal: Goal): Long

    @Query("SELECT * FROM goals ORDER BY id DESC")
    fun getAllGoals(): Flow<List<Goal>>

    @Query("SELECT * FROM goals WHERE status = 'ACTIVE' ORDER BY id DESC")
    suspend fun getActiveGoalsOnce(): List<Goal>

    @Query("SELECT * FROM goals WHERE status != 'ARCHIVED' ORDER BY id DESC")
    fun getNonArchivedGoals(): Flow<List<Goal>>

    @Query("SELECT * FROM goals WHERE status = 'ARCHIVED' ORDER BY id DESC")
    fun getArchivedGoals(): Flow<List<Goal>>

    @Query("""
        SELECT * FROM goals
        WHERE status != 'ARCHIVED' AND (
            (startDate > 0 AND endDate > 0 AND startDate <= :rangeEnd AND endDate >= :rangeStart)
            OR ((startDate = 0 OR endDate = 0) AND yearMonth = :yearMonth)
        )
        ORDER BY id DESC
    """)
    fun getGoalsOverlappingRange(rangeStart: Long, rangeEnd: Long, yearMonth: String): Flow<List<Goal>>

    @Query("SELECT * FROM goals WHERE yearMonth = :yearMonth ORDER BY id DESC")
    fun getGoalsByMonth(yearMonth: String): Flow<List<Goal>>

    @Query("SELECT * FROM goals WHERE yearMonth = :yearMonth AND periodType = :periodType ORDER BY id DESC")
    fun getGoalsByMonthAndPeriod(yearMonth: String, periodType: String): Flow<List<Goal>>

    @Query("SELECT * FROM goals WHERE category = :categoryName ORDER BY id DESC")
    fun getGoalsByCategory(categoryName: String): Flow<List<Goal>>

    @Query("SELECT * FROM goals WHERE id = :id LIMIT 1")
    suspend fun getGoalById(id: Long): Goal?

    @Query("UPDATE goals SET status = 'ARCHIVED' WHERE id = :id")
    suspend fun archiveById(id: Long)

    @Query("UPDATE goals SET status = 'ACTIVE', isCompleted = 0, completedAt = NULL WHERE id = :id")
    suspend fun unarchiveById(id: Long)

    @Query("DELETE FROM goals WHERE id = :id")
    suspend fun deleteById(id: Long)
}
