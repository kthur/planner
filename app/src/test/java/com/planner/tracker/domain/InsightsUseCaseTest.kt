package com.planner.tracker.domain

import com.planner.tracker.data.Entry
import com.planner.tracker.data.PlanItem
import com.planner.tracker.data.Reflection
import com.planner.tracker.data.ReflectionDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class InsightsUseCaseTest {
    private val fakeReflectionDao = object : ReflectionDao {
        override suspend fun allForBackup(): List<Reflection> = emptyList()
        override suspend fun restore(reflections: List<Reflection>) {}
        override suspend fun upsert(reflection: Reflection): Long = 1L
        override fun observeByPeriod(periodType: String, periodKey: String): Flow<Reflection?> = flowOf(null)
        override suspend fun getByPeriodOnce(periodType: String, periodKey: String): Reflection? = null
        override fun getAll(): Flow<List<Reflection>> = flowOf(emptyList())
    }

    private val useCase = InsightsUseCase(fakeReflectionDao)

    @Test fun summarizePlanVsActualExcludesSkippedAndClampsNegatives() {
        val plans = listOf(
            PlanItem(id = 1, date = 100L, category = "study", title = "A", plannedMinutes = 60, status = "DONE"),
            PlanItem(id = 2, date = 100L, category = "study", title = "B", plannedMinutes = -20, status = "PENDING"),
            PlanItem(id = 3, date = 100L, category = "study", title = "C", plannedMinutes = 90, status = "SKIPPED")
        )
        val entries = listOf(
            Entry(id = 1, date = 100L, category = "study", minutes = 30, durationSeconds = 1800),
            Entry(id = 2, date = 100L, category = "study", minutes = -5, durationSeconds = -300)
        )
        val summary = useCase.summarizePlanVsActual(plans, entries)
        assertEquals(60, summary.plannedTotalMinutes)
        assertEquals(2, summary.plannedCount)
        assertEquals(1, summary.completedPlans)
        assertEquals(1800, summary.actualTotalSeconds)
        assertEquals(0.5f, summary.completionRatio, 0.001f)
    }

    @Test fun buildDailyTimelineBlocksClipsSpilloverEntries() {
        val zone = ZoneId.systemDefault()
        val dayStart = LocalDate.parse("2026-12-26").atStartOfDay(zone).toInstant().toEpochMilli()
        val prevNight = dayStart - 30 * 60_000L
        val afterMidnight = dayStart + 45 * 60_000L
        val entry = Entry(
            id = 10,
            date = prevNight,
            category = "study",
            note = "야간 학습",
            startTime = prevNight,
            endTime = afterMidnight
        )
        val blocks = useCase.buildDailyTimelineBlocks(dayStart, listOf(entry), emptyList(), mapOf("study" to "공부"))
        assertEquals(1, blocks.size)
        assertTrue(blocks.single().isSpillover)
        assertEquals(dayStart, blocks.single().startMs)
        assertEquals(afterMidnight, blocks.single().endMs)
    }
}
