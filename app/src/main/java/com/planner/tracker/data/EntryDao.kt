package com.planner.tracker.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface EntryDao {
    @Insert
    suspend fun restore(entries: List<Entry>)

    @Insert(onConflict = androidx.room.OnConflictStrategy.IGNORE)
    suspend fun enqueue(item: PendingDelete)

    @Delete
    suspend fun complete(item: PendingDelete)

    @Query("SELECT * FROM pending_deletes WHERE uid = :uid AND groupId = :groupId")
    suspend fun pending(uid: String, groupId: String): List<PendingDelete>

    @Query("SELECT * FROM entries")
    suspend fun allForBackup(): List<Entry>

    @Query("SELECT COUNT(*) FROM entries WHERE syncId IN (:keys)")
    suspend fun existing(keys: List<String>): Int

    @Insert
    suspend fun insert(entry: Entry): Long

    @Update
    suspend fun update(entry: Entry)

    @Delete
    suspend fun delete(entry: Entry)

    @Query("SELECT * FROM entries WHERE date = :date ORDER BY id ASC")
    fun getEntriesByDate(date: Long): Flow<List<Entry>>

    @Query("SELECT * FROM entries WHERE date >= :start AND date <= :end")
    fun getEntriesBetween(start: Long, end: Long): Flow<List<Entry>>

    @Query("SELECT * FROM entries WHERE date >= :start AND date <= :end")
    suspend fun getEntriesBetweenOnce(start: Long, end: Long): List<Entry>

    @Query("SELECT category, SUM(minutes) as totalMinutes, SUM(count) as totalCount FROM entries WHERE date >= :start AND date <= :end GROUP BY category")
    fun getStatsInRange(start: Long, end: Long): Flow<List<CategoryStat>>

    @Query("SELECT date, SUM(minutes) as totalMinutes, SUM(count) as totalCount FROM entries WHERE date >= :start AND date <= :end GROUP BY date ORDER BY date ASC")
    fun getDailyStatsInRange(start: Long, end: Long): Flow<List<DailyStat>>

    // DB 변경 시 자동 갱신되는 Flow 기반 일별×카테고리 집계 쿼리
    @Query("""
        SELECT date, category,
               SUM(minutes) AS totalMinutes,
               SUM(count)   AS totalCount
        FROM entries
        WHERE date >= :start AND date <= :end
        GROUP BY date, category
        ORDER BY date ASC
    """)
    fun getDailyCategoryStatsInRange(start: Long, end: Long): Flow<List<DailyCategoryStat>>

    @Query("SELECT SUM(minutes) FROM entries WHERE date >= :start AND date <= :end AND category = :categoryName")
    fun getCategoryTotalInRange(categoryName: String, start: Long, end: Long): Flow<Int?>

    @Query("DELETE FROM entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM entries WHERE id = :id")
    suspend fun getEntryById(id: Long): Entry?

    @Query("SELECT * FROM entries WHERE isSynced = 0")
    suspend fun getUnsyncedEntries(): List<Entry>

    @Query("SELECT DISTINCT date FROM entries ORDER BY date DESC")
    fun observeDates(): Flow<List<Long>>

    @Query("SELECT * FROM entries WHERE latitude IS NOT NULL AND longitude IS NOT NULL ORDER BY CASE WHEN startTime > 0 THEN startTime ELSE date END DESC, id DESC")
    fun getGpsEntries(): Flow<List<Entry>>

    @Query("""
        SELECT CAST(strftime('%H', datetime((CASE WHEN startTime > 0 THEN startTime ELSE date END) / 1000, 'unixepoch', 'localtime')) AS INTEGER) as hour,
               SUM(minutes) as totalMinutes
        FROM entries
        WHERE date >= :start AND date <= :end AND minutes > 0
        GROUP BY hour
        ORDER BY hour ASC
    """)
    fun getHourlyStatsInRange(start: Long, end: Long): Flow<List<HourStat>>
}

data class CategoryStat(
    val category: String,
    val totalMinutes: Int,
    val totalCount: Int
)

data class DailyStat(
    val date: Long,
    val totalMinutes: Int,
    val totalCount: Int
)

data class HourStat(
    val hour: Int,
    val totalMinutes: Int
)
