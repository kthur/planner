package com.planner.tracker.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PlanItemDao {
    @Query("SELECT * FROM plan_items ORDER BY date DESC, sortOrder ASC, id ASC")
    suspend fun allForBackup(): List<PlanItem>

    @Insert
    suspend fun restore(items: List<PlanItem>)

    @Insert
    suspend fun insert(item: PlanItem): Long

    @Update
    suspend fun update(item: PlanItem)

    @Delete
    suspend fun delete(item: PlanItem)

    @Query("DELETE FROM plan_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM plan_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): PlanItem?

    @Query("SELECT * FROM plan_items WHERE date = :date ORDER BY sortOrder ASC, COALESCE(scheduledStartTime, 9223372036854775807) ASC, id ASC")
    fun getByDate(date: Long): Flow<List<PlanItem>>

    @Query("SELECT * FROM plan_items WHERE date = :date ORDER BY sortOrder ASC, id ASC")
    suspend fun getByDateOnce(date: Long): List<PlanItem>

    @Query("SELECT * FROM plan_items WHERE date >= :start AND date <= :end ORDER BY date ASC, sortOrder ASC, id ASC")
    fun getBetween(start: Long, end: Long): Flow<List<PlanItem>>

    @Query("SELECT * FROM plan_items WHERE date >= :start AND date <= :end ORDER BY date ASC, sortOrder ASC, id ASC")
    suspend fun getBetweenOnce(start: Long, end: Long): List<PlanItem>

    @Query("SELECT * FROM plan_items WHERE date < :dayStart AND status = 'PENDING' ORDER BY date DESC, sortOrder ASC LIMIT 20")
    fun getCarryOverCandidates(dayStart: Long): Flow<List<PlanItem>>

    @Query("UPDATE plan_items SET goalId = NULL WHERE goalId = :goalId")
    suspend fun clearGoalId(goalId: Long)

    @Query("UPDATE plan_items SET status = 'PENDING', linkedEntryId = NULL WHERE linkedEntryId = :entryId")
    suspend fun resetByLinkedEntryId(entryId: Long)

    @Query("UPDATE plan_items SET status = 'DONE', linkedEntryId = :entryId WHERE id = :planItemId")
    suspend fun markDone(planItemId: Long, entryId: Long)

    @Query("UPDATE plan_items SET status = :status WHERE id = :planItemId")
    suspend fun updateStatus(planItemId: Long, status: String)
}
