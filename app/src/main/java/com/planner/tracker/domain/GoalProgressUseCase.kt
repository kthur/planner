package com.planner.tracker.domain

import com.planner.tracker.data.Entry
import com.planner.tracker.data.Goal
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters
import kotlin.math.ceil

enum class PaceStatus {
    COMPLETED,
    ON_TRACK,
    BEHIND,
    NOT_STARTED
}

data class GoalProgress(
    val goalId: Long,
    val currentSeconds: Int,
    val currentMinutes: Int,
    val targetMinutes: Int,
    val currentCount: Int,
    val targetCount: Int,
    val timeRatio: Float,
    val countRatio: Float,
    val progressRatio: Float,
    val isAchieved: Boolean,
    val paceStatus: PaceStatus,
    val paceMessage: String,
    val requiredPerDayMinutes: Int = 0,
    val requiredPerDayCount: Int = 0,
    val rangeStartMs: Long = 0L,
    val rangeEndMs: Long = 0L,
    val expectedRatio: Float = 0f
)

class GoalProgressUseCase {
    private fun dayRange(ms: Long, zone: ZoneId): Pair<Long, Long> {
        val localDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
        val start = localDate.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = localDate.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L
        return start to maxOf(start, end)
    }

    private fun weekRange(ms: Long, zone: ZoneId): Pair<Long, Long> {
        val localDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
        val monday = localDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val start = monday.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = monday.plusDays(7).atStartOfDay(zone).toInstant().toEpochMilli() - 1L
        return start to maxOf(start, end)
    }

    private fun monthRange(year: Int, month: Int, zone: ZoneId): Pair<Long, Long> {
        val safeMonth = month.coerceIn(1, 12)
        val firstDay = LocalDate.of(year, safeMonth, 1)
        val start = firstDay.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = firstDay.plusMonths(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L
        return start to maxOf(start, end)
    }

    fun resolveRange(
        goal: Goal,
        referenceDateMs: Long,
        currentYear: Int,
        currentMonth: Int,
        zone: ZoneId = ZoneId.systemDefault()
    ): Pair<Long, Long> {
        return when (goal.periodType) {
            "DAILY" -> dayRange(referenceDateMs, zone)
            "WEEKLY" -> weekRange(referenceDateMs, zone)
            "CUSTOM" -> {
                if (goal.startDate > 0L && goal.endDate >= goal.startDate) {
                    goal.startDate to goal.endDate
                } else if (goal.deadline > 0L) {
                    val start = if (goal.createdAt > 0L) goal.createdAt else monthRange(currentYear, currentMonth, zone).first
                    val end = dayRange(goal.deadline, zone).second
                    start to maxOf(start, end)
                } else {
                    monthRange(currentYear, currentMonth, zone)
                }
            }
            else -> monthRange(currentYear, currentMonth, zone)
        }
    }

    fun calculateProgress(
        goal: Goal,
        entries: List<Entry>,
        referenceDateMs: Long,
        currentYear: Int,
        currentMonth: Int,
        zone: ZoneId = ZoneId.systemDefault()
    ): GoalProgress {
        val (rangeStart, rangeEnd) = resolveRange(goal, referenceDateMs, currentYear, currentMonth, zone)
        val matched = entries.filter { entry ->
            val inRange = entry.date in rangeStart..rangeEnd
            val matchesGoal = if (entry.goalId != null) {
                entry.goalId == goal.id
            } else {
                entry.category == goal.category
            }
            inRange && matchesGoal
        }

        val currentSecondsLong = matched.sumOf { it.effectiveDurationSeconds.coerceAtLeast(0).toLong() }
        val currentSeconds = currentSecondsLong.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val currentMinutes = (currentSecondsLong / 60L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val currentCountLong = matched.sumOf { it.count.coerceAtLeast(0).toLong() }
        val currentCount = currentCountLong.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

        val safeTargetMinutes = goal.targetMinutes.coerceAtLeast(0)
        val safeTargetCount = goal.targetCount.coerceAtLeast(0)
        val targetType = goal.effectiveTargetType
        val targetSecondsLong = safeTargetMinutes.toLong() * 60L
        val timeRatio = if (safeTargetMinutes > 0) (currentSecondsLong.toDouble() / targetSecondsLong.toDouble()).toFloat().coerceAtLeast(0f) else 0f
        val countRatio = if (safeTargetCount > 0) (currentCountLong.toDouble() / safeTargetCount.toDouble()).toFloat().coerceAtLeast(0f) else 0f

        val progressRatio = when (targetType) {
            "BOTH" -> when {
                safeTargetMinutes > 0 && safeTargetCount > 0 -> minOf(timeRatio, countRatio)
                safeTargetMinutes > 0 -> timeRatio
                safeTargetCount > 0 -> countRatio
                else -> 0f
            }
            "COUNT" -> countRatio
            else -> timeRatio
        }.coerceAtLeast(0f)

        val isAchieved = when (targetType) {
            "BOTH" -> (safeTargetMinutes > 0 || safeTargetCount > 0) &&
                (safeTargetMinutes <= 0 || currentSecondsLong >= targetSecondsLong) &&
                (safeTargetCount <= 0 || currentCountLong >= safeTargetCount.toLong())
            "COUNT" -> safeTargetCount > 0 && currentCountLong >= safeTargetCount.toLong()
            else -> safeTargetMinutes > 0 && currentSecondsLong >= targetSecondsLong
        }

        val today = Instant.ofEpochMilli(referenceDateMs).atZone(zone).toLocalDate()
        val startLocal = Instant.ofEpochMilli(rangeStart).atZone(zone).toLocalDate()
        val endLocal = Instant.ofEpochMilli(rangeEnd).atZone(zone).toLocalDate()
        val totalDays = (ChronoUnit.DAYS.between(startLocal, endLocal) + 1).coerceAtLeast(1)
        val elapsedDays = (ChronoUnit.DAYS.between(startLocal, today) + 1).coerceIn(1, totalDays)
        val remainingDays = (ChronoUnit.DAYS.between(today, endLocal) + 1).coerceAtLeast(1)
        val expectedRatio = (elapsedDays.toFloat() / totalDays.toFloat()).coerceIn(0f, 1f)

        val remainSecLong = (targetSecondsLong - currentSecondsLong).coerceAtLeast(0L)
        val remainMin = ((remainSecLong + 59L) / 60L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val remainCnt = (safeTargetCount.toLong() - currentCountLong).coerceAtLeast(0L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val reqPerDayMin = if (remainMin > 0) ceil(remainMin.toDouble() / remainingDays.toDouble()).toInt() else 0
        val reqPerDayCnt = if (remainCnt > 0) ceil(remainCnt.toDouble() / remainingDays.toDouble()).toInt() else 0

        val (paceStatus, paceMessage) = when {
            goal.effectiveCompleted || isAchieved -> PaceStatus.COMPLETED to "달성 완료"
            safeTargetMinutes == 0 && safeTargetCount == 0 -> PaceStatus.NOT_STARTED to "목표치 미설정"
            goal.periodType == "DAILY" -> {
                val msg = buildString {
                    if (targetType != "COUNT" && remainMin > 0) append("오늘 ${TimeUtils.formatDurationMinutes(remainMin)} 남음")
                    if (targetType == "BOTH" && remainMin > 0 && remainCnt > 0) append(" · ")
                    if (targetType != "DURATION" && remainCnt > 0) append("${remainCnt}회 남음")
                }
                val st = if (progressRatio > 0f) PaceStatus.BEHIND else PaceStatus.NOT_STARTED
                st to msg.ifEmpty { "오늘 미달성" }
            }
            currentSecondsLong == 0L && currentCountLong == 0L -> {
                val need = when (targetType) {
                    "COUNT" -> "하루 ${reqPerDayCnt}회 필요"
                    "BOTH" -> "하루 ${reqPerDayMin}분·${reqPerDayCnt}회 필요"
                    else -> "하루 ${reqPerDayMin}분 필요"
                }
                PaceStatus.NOT_STARTED to "시작 전 · $need"
            }
            progressRatio >= expectedRatio -> {
                val diffMsg = when (targetType) {
                    "COUNT" -> {
                        val expectedCnt = (safeTargetCount * expectedRatio).toInt()
                        val ahead = (currentCount - expectedCnt).coerceAtLeast(0)
                        if (ahead > 0) "순조 +${ahead}회" else "순조롭게 진행 중"
                    }
                    "BOTH" -> {
                        val expectedMin = (safeTargetMinutes * expectedRatio).toInt()
                        val expectedCnt = (safeTargetCount * expectedRatio).toInt()
                        val aheadMin = (currentMinutes - expectedMin).coerceAtLeast(0)
                        val aheadCnt = (currentCount - expectedCnt).coerceAtLeast(0)
                        val parts = buildList {
                            if (safeTargetMinutes > 0 && aheadMin > 0) add("+${aheadMin}분")
                            if (safeTargetCount > 0 && aheadCnt > 0) add("+${aheadCnt}회")
                        }
                        if (parts.isNotEmpty()) "순조 ${parts.joinToString("·")}" else "순조롭게 진행 중"
                    }
                    else -> {
                        val expectedMin = (safeTargetMinutes * expectedRatio).toInt()
                        val ahead = (currentMinutes - expectedMin).coerceAtLeast(0)
                        if (ahead > 0) "순조 +${ahead}분" else "순조롭게 진행 중"
                    }
                }
                PaceStatus.ON_TRACK to diffMsg
            }
            else -> {
                val need = when (targetType) {
                    "COUNT" -> "하루 ${reqPerDayCnt}회 필요"
                    "BOTH" -> "하루 ${reqPerDayMin}분·${reqPerDayCnt}회 필요"
                    else -> "하루 ${reqPerDayMin}분 필요"
                }
                PaceStatus.BEHIND to "지연 · $need"
            }
        }

        return GoalProgress(
            goalId = goal.id,
            currentSeconds = currentSeconds,
            currentMinutes = currentMinutes,
            targetMinutes = safeTargetMinutes,
            currentCount = currentCount,
            targetCount = safeTargetCount,
            timeRatio = timeRatio,
            countRatio = countRatio,
            progressRatio = progressRatio,
            isAchieved = isAchieved,
            paceStatus = paceStatus,
            paceMessage = paceMessage,
            requiredPerDayMinutes = reqPerDayMin,
            requiredPerDayCount = reqPerDayCnt,
            rangeStartMs = rangeStart,
            rangeEndMs = rangeEnd,
            expectedRatio = expectedRatio
        )
    }

    fun calculateAll(
        goals: List<Goal>,
        entries: List<Entry>,
        referenceDateMs: Long,
        currentYear: Int,
        currentMonth: Int,
        zone: ZoneId = ZoneId.systemDefault()
    ): Map<Long, GoalProgress> {
        return goals.associate { goal ->
            goal.id to calculateProgress(goal, entries, referenceDateMs, currentYear, currentMonth, zone)
        }
    }

    fun defaultStartEndFor(
        periodType: String,
        referenceDateMs: Long,
        yearMonth: String,
        deadlineMs: Long = 0L,
        zone: ZoneId = ZoneId.systemDefault()
    ): Pair<Long, Long> {
        return when (periodType) {
            "DAILY" -> dayRange(referenceDateMs, zone)
            "WEEKLY" -> weekRange(referenceDateMs, zone)
            "CUSTOM" -> {
                val (s, e) = if (deadlineMs > 0L) {
                    dayRange(referenceDateMs, zone).first to dayRange(deadlineMs, zone).second
                } else {
                    dayRange(referenceDateMs, zone)
                }
                s to maxOf(s, e)
            }
            else -> {
                val parts = yearMonth.split("-")
                val fallback = Instant.ofEpochMilli(referenceDateMs).atZone(zone).toLocalDate()
                val y = parts.getOrNull(0)?.toIntOrNull() ?: fallback.year
                val m = parts.getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..12 } ?: fallback.monthValue
                monthRange(y, m, zone)
            }
        }
    }

    fun buildGoal(
        existing: Goal?,
        yearMonth: String,
        category: String,
        title: String,
        periodType: String,
        targetMinutes: Int,
        targetCount: Int,
        deadline: Long,
        referenceDateMs: Long,
        autoComplete: Boolean = true,
        customStartDate: Long = 0L,
        customEndDate: Long = 0L,
        zone: ZoneId = ZoneId.systemDefault()
    ): Goal {
        val safeMinutes = targetMinutes.coerceAtLeast(0)
        val safeCount = targetCount.coerceAtLeast(0)
        val targetType = when {
            safeMinutes > 0 && safeCount > 0 -> "BOTH"
            safeCount > 0 && safeMinutes == 0 -> "COUNT"
            else -> "DURATION"
        }
        val (startDate, endDate) = if (periodType == "CUSTOM" && customStartDate > 0L && customEndDate >= customStartDate) {
            dayRange(customStartDate, zone).first to dayRange(customEndDate, zone).second
        } else {
            defaultStartEndFor(periodType, referenceDateMs, yearMonth, deadline, zone)
        }
        val periodKey = if (periodType == "MONTHLY") yearMonth else TimeUtils.periodKeyFor(periodType, startDate)
        val cleanTitle = title.trim()
        val targetIncreased = existing != null && (safeMinutes > existing.targetMinutes || safeCount > existing.targetCount)
        val reopenCompleted = existing != null && existing.effectiveCompleted && targetIncreased
        val nextStatus = if (reopenCompleted) "ACTIVE" else (existing?.status ?: "ACTIVE")
        val nextCompleted = if (reopenCompleted) false else (existing?.isCompleted ?: false)
        val nextCompletedAt = if (reopenCompleted) null else existing?.completedAt
        return (existing ?: Goal(yearMonth = yearMonth, category = category, createdAt = System.currentTimeMillis())).copy(
            yearMonth = yearMonth,
            category = category,
            description = cleanTitle,
            title = cleanTitle,
            periodType = periodType,
            periodKey = periodKey,
            startDate = startDate,
            endDate = endDate,
            targetType = targetType,
            targetMinutes = safeMinutes,
            targetCount = safeCount,
            deadline = deadline,
            autoComplete = autoComplete,
            status = nextStatus,
            isCompleted = nextCompleted,
            completedAt = nextCompletedAt
        )
    }

    fun shouldAutoComplete(goal: Goal, progress: GoalProgress): Boolean {
        return goal.autoComplete && goal.status == "ACTIVE" && !goal.isCompleted && progress.isAchieved
    }

    fun suggestAdjustedTarget(currentTarget: Int): Int {
        if (currentTarget <= 0) return 0
        return ((currentTarget * 0.85).toInt()).coerceAtLeast(1)
    }
}
