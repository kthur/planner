package com.planner.tracker.domain

import com.planner.tracker.data.Entry
import com.planner.tracker.data.PlanItem
import com.planner.tracker.data.Reflection
import com.planner.tracker.data.ReflectionDao
import com.planner.tracker.data.Repository
import kotlinx.coroutines.flow.Flow

data class TimelineBlock(
    val id: String,
    val title: String,
    val category: String,
    val startMs: Long,
    val endMs: Long,
    val isPlan: Boolean,
    val isSpillover: Boolean,
    val entry: Entry? = null,
    val planItem: PlanItem? = null
)

data class PlanVsActualSummary(
    val plannedTotalMinutes: Int,
    val actualTotalSeconds: Int,
    val plannedCount: Int,
    val completedPlans: Int
) {
    val actualTotalMinutes: Int get() = actualTotalSeconds / 60
    val completionRatio: Float
        get() = if (plannedCount > 0) (completedPlans.toFloat() / plannedCount).coerceIn(0f, 1f) else 0f
}

class InsightsUseCase(private val reflectionDao: ReflectionDao) {
    fun observeReflection(periodType: String, periodKey: String): Flow<Reflection?> =
        reflectionDao.observeByPeriod(periodType, periodKey)

    suspend fun saveReflection(
        periodType: String,
        periodKey: String,
        rating: Int,
        wins: String,
        blockers: String,
        nextAction: String
    ) {
        val existing = reflectionDao.getByPeriodOnce(periodType, periodKey)
        val now = System.currentTimeMillis()
        reflectionDao.upsert(
            Reflection(
                id = existing?.id ?: 0L,
                periodType = periodType,
                periodKey = periodKey,
                rating = rating.coerceIn(1, 5),
                wins = wins.trim(),
                blockers = blockers.trim(),
                nextAction = nextAction.trim(),
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
        )
    }

    /**
     * Build clipped 24h vertical timeline blocks including midnight-crossing spillover entries.
     */
    fun buildDailyTimelineBlocks(
        dayMs: Long,
        entries: List<Entry>,
        planItems: List<PlanItem>,
        categoryNames: Map<String, String>
    ): List<TimelineBlock> {
        val (dayStart, dayEnd) = Repository.getDayRange(dayMs)
        val blocks = mutableListOf<TimelineBlock>()

        planItems.forEach { plan ->
            val s = plan.scheduledStartTime ?: return@forEach
            val e = plan.scheduledEndTime ?: (s + plan.plannedMinutes.coerceAtLeast(15) * 60_000L)
            if (e <= s) return@forEach
            if (s < dayEnd && e > dayStart) {
                blocks.add(
                    TimelineBlock(
                        id = "plan_${plan.id}",
                        title = plan.title.ifBlank { categoryNames[plan.category] ?: plan.category },
                        category = plan.category,
                        startMs = maxOf(s, dayStart),
                        endMs = minOf(e, dayEnd),
                        isPlan = true,
                        isSpillover = s < dayStart,
                        planItem = plan
                    )
                )
            }
        }

        entries.forEach { entry ->
            val rawStart = entry.startTime
            val rawEnd = entry.endTime
            if (rawStart > 0L && rawEnd > rawStart && rawStart < dayEnd && rawEnd > dayStart) {
                blocks.add(
                    TimelineBlock(
                        id = "entry_${entry.id}",
                        title = entry.note.ifBlank { categoryNames[entry.category] ?: entry.category },
                        category = entry.category,
                        startMs = maxOf(rawStart, dayStart),
                        endMs = minOf(rawEnd, dayEnd),
                        isPlan = false,
                        isSpillover = rawStart < dayStart,
                        entry = entry
                    )
                )
            }
        }

        return blocks.sortedBy { it.startMs }
    }

    fun summarizePlanVsActual(planItems: List<PlanItem>, entries: List<Entry>): PlanVsActualSummary {
        val activePlans = planItems.filter { it.status != "SKIPPED" }
        val plannedMinutes = activePlans.sumOf { it.plannedMinutes.coerceAtLeast(0) }
        val actualSeconds = entries.sumOf { it.effectiveDurationSeconds.coerceAtLeast(0) }
        val completed = activePlans.count { it.status == "DONE" }
        return PlanVsActualSummary(
            plannedTotalMinutes = plannedMinutes,
            actualTotalSeconds = actualSeconds,
            plannedCount = activePlans.size,
            completedPlans = completed
        )
    }
}
