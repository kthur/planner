package com.planner.tracker.domain

import com.planner.tracker.data.Entry
import com.planner.tracker.data.Goal
import com.planner.tracker.data.Repository
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class GoalProgressUseCaseTest {
    private val useCase = GoalProgressUseCase()
    private val zone = ZoneId.systemDefault()
    private fun dayMs(iso: String) = LocalDate.parse(iso).atStartOfDay(zone).toInstant().toEpochMilli()

    @Test fun dailyDurationSupportsUnder60Seconds() {
        val ref = dayMs("2026-12-26")
        val goal = Goal(id = 1, yearMonth = "2026-12", category = "exercise", periodType = "DAILY", targetType = "DURATION", targetMinutes = 1)
        val entries = listOf(
            Entry(id = 1, date = ref, category = "exercise", minutes = 0, durationSeconds = 45, goalId = 1),
            Entry(id = 2, date = ref, category = "exercise", minutes = 0, durationSeconds = 20, goalId = 1)
        )
        val p = useCase.calculateProgress(goal, entries, ref, 2026, 12, zone)
        assertEquals(65, p.currentSeconds)
        assertEquals(1, p.currentMinutes)
        assertTrue(p.isAchieved)
        assertEquals(PaceStatus.COMPLETED, p.paceStatus)
        assertTrue(useCase.shouldAutoComplete(goal, p))
    }

    @Test fun goalIdTakesPrecedenceOverCategoryFallback() {
        val ref = dayMs("2026-12-26")
        val g1 = Goal(id = 1, yearMonth = "2026-12", category = "study", periodType = "DAILY", targetMinutes = 60)
        val entries = listOf(
            Entry(id = 1, date = ref, category = "study", minutes = 20, durationSeconds = 1200, goalId = 99), // belongs to another goal
            Entry(id = 2, date = ref, category = "study", minutes = 15, durationSeconds = 900, goalId = null)  // fallback match
        )
        val p = useCase.calculateProgress(g1, entries, ref, 2026, 12, zone)
        assertEquals(15, p.currentMinutes)
    }

    @Test fun bothTargetRequiresTimeAndCount() {
        val ref = dayMs("2026-12-23") // Wednesday of week
        val (wStart, wEnd) = Repository.getWeekRange(ref)
        val goal = Goal(id = 1, yearMonth = "2026-12", category = "reading", periodType = "WEEKLY", targetType = "BOTH", targetMinutes = 60, targetCount = 3)
        val partialEntries = listOf(
            Entry(id = 1, date = wStart, category = "reading", minutes = 60, durationSeconds = 3600, count = 0, goalId = 1),
            Entry(id = 2, date = wStart, category = "reading", entryType = "COUNT", count = 2, goalId = 1)
        )
        val partial = useCase.calculateProgress(goal, partialEntries, ref, 2026, 12, zone)
        assertFalse(partial.isAchieved)
        assertEquals(1.0f, partial.timeRatio, 0.01f)
        assertEquals(2f / 3f, partial.countRatio, 0.01f)
        assertEquals(2f / 3f, partial.progressRatio, 0.01f)

        val doneEntries = partialEntries + Entry(id = 3, date = wEnd, category = "reading", entryType = "COUNT", count = 1, goalId = 1)
        val done = useCase.calculateProgress(goal, doneEntries, ref, 2026, 12, zone)
        assertTrue(done.isAchieved)
    }

    @Test fun weeklyPaceDetectsOnTrackAndBehind() {
        val wednesday = dayMs("2026-12-23")
        val monday = Repository.getWeekRange(wednesday).first
        val goal = Goal(id = 1, yearMonth = "2026-12", category = "work", periodType = "WEEKLY", targetMinutes = 700)

        val onTrack = useCase.calculateProgress(goal, listOf(Entry(id = 1, date = monday, category = "work", minutes = 400, durationSeconds = 24000)), wednesday, 2026, 12, zone)
        assertEquals(PaceStatus.ON_TRACK, onTrack.paceStatus)

        val behind = useCase.calculateProgress(goal, listOf(Entry(id = 1, date = monday, category = "work", minutes = 60, durationSeconds = 3600)), wednesday, 2026, 12, zone)
        assertEquals(PaceStatus.BEHIND, behind.paceStatus)
    }

    @Test fun customDateRangeAndSuggestAdjustment() {
        val start = dayMs("2026-12-01")
        val end = dayMs("2026-12-10") + 86_399_999L
        val goal = Goal(id = 5, category = "study", periodType = "CUSTOM", startDate = start, endDate = end, targetMinutes = 100)
        val ref = dayMs("2026-12-05")
        val p = useCase.calculateProgress(goal, listOf(Entry(id = 1, date = dayMs("2026-12-02"), category = "study", minutes = 50, durationSeconds = 3000)), ref, 2026, 12, zone)
        assertEquals(50, p.currentMinutes)
        assertEquals(85, useCase.suggestAdjustedTarget(100))
    }

    @Test fun bothTargetRejectsZeroTargets() {
        val ref = dayMs("2026-12-26")
        val goal = Goal(id = 2, yearMonth = "2026-12", category = "reading", periodType = "DAILY", targetType = "BOTH", targetMinutes = 0, targetCount = 0)
        val p = useCase.calculateProgress(goal, emptyList(), ref, 2026, 12, zone)
        assertFalse(p.isAchieved)
        assertEquals(0f, p.progressRatio, 0.001f)
        assertEquals(PaceStatus.NOT_STARTED, p.paceStatus)
    }

    @Test fun largeTargetMinutesDoesNotOverflowAndNegativeEntriesClamped() {
        val ref = dayMs("2026-12-26")
        val goal = Goal(id = 3, yearMonth = "2026-12", category = "work", periodType = "MONTHLY", targetMinutes = 40_000_000)
        val entries = listOf(
            Entry(id = 1, date = ref, category = "work", minutes = -10, durationSeconds = -600, count = -3, goalId = 3),
            Entry(id = 2, date = ref, category = "work", minutes = 60, durationSeconds = 3600, count = 2, goalId = 3)
        )
        val p = useCase.calculateProgress(goal, entries, ref, 2026, 12, zone)
        assertEquals(3600, p.currentSeconds)
        assertEquals(2, p.currentCount)
        assertFalse(p.isAchieved)
        assertTrue(p.timeRatio > 0f && p.timeRatio < 0.01f)
    }

    @Test fun buildGoalCoercesNegativeAndReopensCompletedWhenTargetIncreased() {
        val ref = dayMs("2026-12-26")
        val existing = Goal(
            id = 4,
            yearMonth = "2026-12",
            category = "exercise",
            periodType = "MONTHLY",
            targetMinutes = 60,
            status = "COMPLETED",
            isCompleted = true,
            completedAt = ref
        )
        val reopened = useCase.buildGoal(
            existing = existing,
            yearMonth = "2026-12",
            category = "exercise",
            title = "운동 늘리기",
            periodType = "MONTHLY",
            targetMinutes = 120,
            targetCount = -5,
            deadline = 0L,
            referenceDateMs = ref,
            zone = zone
        )
        assertEquals("DURATION", reopened.targetType)
        assertEquals(0, reopened.targetCount)
        assertEquals("ACTIVE", reopened.status)
        assertFalse(reopened.isCompleted)
        assertNull(reopened.completedAt)
    }

    @Test fun explicitZoneControlsRangeBoundaries() {
        val utc = ZoneId.of("UTC")
        val seoul = ZoneId.of("Asia/Seoul")
        val ref = LocalDate.parse("2026-12-26").atStartOfDay(utc).toInstant().toEpochMilli()
        val goal = Goal(id = 5, category = "study", periodType = "DAILY", targetMinutes = 30)
        val utcRange = useCase.resolveRange(goal, ref, 2026, 12, utc)
        val seoulRange = useCase.resolveRange(goal, ref, 2026, 12, seoul)
        assertEquals(9 * 3600_000L, utcRange.first - seoulRange.first)
    }
}
