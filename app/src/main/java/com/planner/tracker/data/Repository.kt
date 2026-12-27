package com.planner.tracker.data

import kotlinx.coroutines.flow.Flow
import java.util.Calendar

class Repository(
    private val entryDao: EntryDao,
    private val goalDao: GoalDao,
    private val categoryDao: CategoryDao,
    private val planItemDao: PlanItemDao? = null,
    private val reflectionDao: ReflectionDao? = null,
    private val templateDao: TemplateDao? = null
) {

    fun getEntriesByDate(date: Long): Flow<List<Entry>> = entryDao.getEntriesByDate(date)

    fun getEntriesWithSpillover(dayStart: Long, dayEnd: Long): Flow<List<Entry>> =
        entryDao.getEntriesWithSpillover(dayStart, dayEnd)

    suspend fun getEntriesWithSpilloverOnce(dayStart: Long, dayEnd: Long): List<Entry> =
        entryDao.getEntriesWithSpilloverOnce(dayStart, dayEnd)

    suspend fun deletePendingDeletesBySyncId(syncId: String) =
        entryDao.deletePendingDeletesBySyncId(syncId)

    fun getEntriesBetween(start: Long, end: Long): Flow<List<Entry>> =
        entryDao.getEntriesBetween(start, end)

    suspend fun getEntriesBetweenOnce(start: Long, end: Long): List<Entry> =
        entryDao.getEntriesBetweenOnce(start, end)

    fun getStatsInRange(start: Long, end: Long): Flow<List<CategoryStat>> =
        entryDao.getStatsInRange(start, end)

    fun getDurationStatsInRange(start: Long, end: Long): Flow<List<CategoryDurationStat>> =
        entryDao.getDurationStatsInRange(start, end)

    fun getCategoryTotalInRange(categoryName: String, start: Long, end: Long): Flow<Int?> =
        entryDao.getCategoryTotalInRange(categoryName, start, end)

    fun getDailyStatsInRange(start: Long, end: Long): Flow<List<DailyStat>> =
        entryDao.getDailyStatsInRange(start, end)

    fun getDailyCategoryStatsInRange(start: Long, end: Long): Flow<List<DailyCategoryDurationStat>> =
        entryDao.getDailyCategoryStatsInRange(start, end)

    suspend fun insertEntry(entry: Entry): Long = entryDao.insert(entry)

    suspend fun updateEntry(entry: Entry) = entryDao.update(entry)

    suspend fun deleteEntry(entry: Entry) = entryDao.delete(entry)

    suspend fun deleteEntryById(id: Long) = entryDao.deleteById(id)

    suspend fun getEntryById(id: Long): Entry? = entryDao.getEntryById(id)

    suspend fun getUnsyncedEntries(): List<Entry> = entryDao.getUnsyncedEntries()

    fun getAllGoals(): Flow<List<Goal>> = goalDao.getAllGoals()

    fun getNonArchivedGoals(): Flow<List<Goal>> = goalDao.getNonArchivedGoals()

    fun getArchivedGoals(): Flow<List<Goal>> = goalDao.getArchivedGoals()

    suspend fun getActiveGoalsOnce(): List<Goal> = goalDao.getActiveGoalsOnce()

    fun getGoalsOverlappingRange(rangeStart: Long, rangeEnd: Long, yearMonth: String): Flow<List<Goal>> =
        goalDao.getGoalsOverlappingRange(rangeStart, rangeEnd, yearMonth)

    fun getGoalsByMonth(yearMonth: String): Flow<List<Goal>> = goalDao.getGoalsByMonth(yearMonth)

    fun getGoalsByCategory(categoryName: String): Flow<List<Goal>> =
        goalDao.getGoalsByCategory(categoryName)

    suspend fun getGoalById(id: Long): Goal? = goalDao.getGoalById(id)

    suspend fun upsertGoal(goal: Goal): Long = goalDao.upsert(goal)

    suspend fun archiveGoal(id: Long) = goalDao.archiveById(id)

    suspend fun unarchiveGoal(id: Long) = goalDao.unarchiveById(id)

    suspend fun deleteGoal(id: Long) {
        entryDao.clearGoalId(id)
        planItemDao?.clearGoalId(id)
        templateDao?.clearGoalId(id)
        goalDao.deleteById(id)
    }

    fun getActiveCategories(): Flow<List<CategoryEntity>> = categoryDao.getActiveCategories()

    fun getAllCategories(): Flow<List<CategoryEntity>> = categoryDao.getAllCategoriesIncludingArchived()

    suspend fun getAllCategoriesOnce(): List<CategoryEntity> = categoryDao.getAllOnce()

    suspend fun getActiveCategoriesOnce(): List<CategoryEntity> = categoryDao.getActiveOnce()

    suspend fun getCategoryByName(name: String): CategoryEntity? = categoryDao.getByName(name)

    suspend fun upsertCategory(category: CategoryEntity) = categoryDao.upsert(category)

    suspend fun upsertCategoryPreservingDefault(category: CategoryEntity) {
        val existing = categoryDao.getByName(category.name)
        val merged = if (existing != null) {
            category.copy(isDefault = existing.isDefault)
        } else {
            category
        }
        categoryDao.upsert(merged)
    }

    suspend fun deleteCategory(name: String) = categoryDao.archive(name)

    suspend fun unarchiveCategory(name: String) = categoryDao.unarchive(name)

    fun observeDates(): Flow<List<Long>> = entryDao.observeDates()

    suspend fun getDistinctDatesOnce(): List<Long> = entryDao.getDistinctDatesOnce()

    fun getGpsEntries(): Flow<List<Entry>> = entryDao.getGpsEntries()

    fun getHourlyStatsInRange(start: Long, end: Long): Flow<List<HourStat>> =
        entryDao.getHourlyStatsInRange(start, end)

    companion object {
        fun getMonthRange(year: Int, month: Int): Pair<Long, Long> {
            val cal = Calendar.getInstance().apply {
                set(year, month - 1, 1, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val start = cal.timeInMillis
            cal.add(Calendar.MONTH, 1)
            cal.add(Calendar.DAY_OF_MONTH, -1)
            cal.set(Calendar.HOUR_OF_DAY, 23)
            cal.set(Calendar.MINUTE, 59)
            cal.set(Calendar.SECOND, 59)
            cal.set(Calendar.MILLISECOND, 999)
            val end = cal.timeInMillis
            return start to end
        }

        fun getDayRange(date: Long): Pair<Long, Long> {
            val cal = Calendar.getInstance().apply {
                timeInMillis = date
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val start = cal.timeInMillis
            cal.set(Calendar.HOUR_OF_DAY, 23)
            cal.set(Calendar.MINUTE, 59)
            cal.set(Calendar.SECOND, 59)
            cal.set(Calendar.MILLISECOND, 999)
            val end = cal.timeInMillis
            return start to end
        }

        fun getWeekRange(now: Long = System.currentTimeMillis()): Pair<Long, Long> {
            val cal = Calendar.getInstance().apply {
                timeInMillis = now
                add(Calendar.DAY_OF_MONTH, -((get(Calendar.DAY_OF_WEEK) + 5) % 7))
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val start = cal.timeInMillis
            cal.add(Calendar.DAY_OF_WEEK, 6)
            cal.set(Calendar.HOUR_OF_DAY, 23)
            cal.set(Calendar.MINUTE, 59)
            cal.set(Calendar.SECOND, 59)
            cal.set(Calendar.MILLISECOND, 999)
            val end = cal.timeInMillis
            return start to end
        }

        fun getDayRange24h(now: Long = System.currentTimeMillis()): Pair<Long, Long> {
            val end = now
            val start = end - 24 * 60 * 60 * 1000
            return start to end
        }
    }
}
