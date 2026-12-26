package com.planner.tracker.domain

import com.planner.tracker.data.EntryDao
import com.planner.tracker.data.Goal
import com.planner.tracker.data.PlanItem
import com.planner.tracker.data.PlanItemDao
import com.planner.tracker.data.Repository
import kotlinx.coroutines.flow.Flow

class PlanUseCase(
    private val planItemDao: PlanItemDao,
    private val entryDao: EntryDao? = null
) {
    fun observeForDate(dateMs: Long): Flow<List<PlanItem>> {
        val dayStart = Repository.getDayRange(dateMs).first
        return planItemDao.getByDate(dayStart)
    }

    fun observeBetween(startMs: Long, endMs: Long): Flow<List<PlanItem>> =
        planItemDao.getBetween(startMs, endMs)

    fun observeCarryOverCandidates(dateMs: Long): Flow<List<PlanItem>> {
        val dayStart = Repository.getDayRange(dateMs).first
        return planItemDao.getCarryOverCandidates(dayStart)
    }

    suspend fun addPlanItem(
        dateMs: Long,
        category: String,
        title: String,
        plannedMinutes: Int = 0,
        plannedCount: Int = 0,
        goalId: Long? = null,
        scheduledStartTime: Long? = null,
        scheduledEndTime: Long? = null
    ): Long {
        val dayStart = Repository.getDayRange(dateMs).first
        val existing = planItemDao.getByDateOnce(dayStart)
        return planItemDao.insert(
            PlanItem(
                date = dayStart,
                goalId = goalId,
                category = category,
                title = title.trim(),
                plannedMinutes = plannedMinutes.coerceAtLeast(0),
                plannedCount = plannedCount.coerceAtLeast(0),
                scheduledStartTime = scheduledStartTime,
                scheduledEndTime = scheduledEndTime,
                status = "PENDING",
                sortOrder = existing.size,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun addFromGoal(goal: Goal, dateMs: Long, categoryDisplayName: String): Long {
        val dayStart = Repository.getDayRange(dateMs).first
        val existing = planItemDao.getByDateOnce(dayStart)
        // Compute suggested daily portion for weekly/monthly goals
        val suggestedMinutes = when {
            goal.targetMinutes <= 0 -> 0
            goal.periodType == "DAILY" -> goal.targetMinutes
            goal.periodType == "WEEKLY" -> ((goal.targetMinutes + 6) / 7).coerceAtLeast(10)
            goal.periodType == "MONTHLY" -> ((goal.targetMinutes + 29) / 30).coerceAtLeast(10)
            else -> goal.targetMinutes.coerceAtMost(60)
        }
        val suggestedCount = when {
            goal.targetCount <= 0 -> 0
            goal.periodType == "DAILY" -> goal.targetCount
            goal.periodType == "WEEKLY" -> ((goal.targetCount + 6) / 7).coerceAtLeast(1)
            else -> 1
        }
        return planItemDao.insert(
            PlanItem(
                date = dayStart,
                goalId = goal.id,
                category = goal.category,
                title = goal.displayTitle.ifBlank { categoryDisplayName },
                plannedMinutes = suggestedMinutes,
                plannedCount = suggestedCount,
                status = "PENDING",
                sortOrder = existing.size,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun carryOverToDate(item: PlanItem, targetDateMs: Long) {
        val dayStart = Repository.getDayRange(targetDateMs).first
        val shiftedStart = item.scheduledStartTime?.let { TimeUtils.bindTimeToDate(dayStart, it) }
        val shiftedEnd = if (item.scheduledStartTime != null && item.scheduledEndTime != null && shiftedStart != null) {
            val durMs = (item.scheduledEndTime - item.scheduledStartTime).coerceAtLeast(0L)
            shiftedStart + durMs
        } else null
        planItemDao.update(
            item.copy(
                date = dayStart,
                scheduledStartTime = shiftedStart,
                scheduledEndTime = shiftedEnd,
                status = "PENDING",
                linkedEntryId = null
            )
        )
    }

    suspend fun toggleDoneManual(item: PlanItem) {
        val next = if (item.status == "DONE") "PENDING" else "DONE"
        planItemDao.updateStatus(item.id, next)
    }

    suspend fun skipItem(item: PlanItem) {
        planItemDao.updateStatus(item.id, "SKIPPED")
    }

    suspend fun updateItem(item: PlanItem) = planItemDao.update(item)

    suspend fun deleteItem(id: Long) {
        entryDao?.clearPlanItemId(id)
        planItemDao.deleteById(id)
    }

    suspend fun markDone(planItemId: Long, entryId: Long) = planItemDao.markDone(planItemId, entryId)

    suspend fun resetByLinkedEntryId(entryId: Long) = planItemDao.resetByLinkedEntryId(entryId)

    suspend fun getById(id: Long): PlanItem? = planItemDao.getById(id)

    /**
     * Suggest daily goals that do not yet have a PlanItem for the given day.
     */
    fun suggestGoalsForToday(goals: List<Goal>, todayItems: List<PlanItem>): List<Goal> {
        val plannedGoalIds = todayItems.mapNotNull { it.goalId }.toSet()
        return goals.filter { goal ->
            goal.status == "ACTIVE" &&
                !goal.isCompleted &&
                goal.id !in plannedGoalIds &&
                (goal.periodType == "DAILY" || goal.periodType == "WEEKLY")
        }
    }
}
