package com.planner.tracker.domain

import com.planner.tracker.data.Entry
import com.planner.tracker.data.Goal
import com.planner.tracker.data.Repository
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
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
    val rangeEndMs: Long = 0L
)

class GoalProgressUseCase {
    fun resolveRange(
        goal: Goal,
        referenceDateMs: Long,
        currentYear: Int,
        currentMonth: Int
    ): Pair<Long, Long> {
        return when (goal.periodType) {
            "DAILY" -> Repository.getDayRange(referenceDateMs)
            "WEEKLY" -> Repository.getWeekRange(referenceDateMs)
            "CUSTOM" -> {
                if (goal.startDate > 0L && goal.endDate >= goal.startDate) {
                    goal.startDate to goal.endDate
                } else if (goal.deadline > 0L) {
                    val start = if (goal.createdAt > 0L) goal.createdAt else Repository.getMonthRange(currentYear, currentMonth).first
                    start to Repository.getDayRange(goal.deadline).second
                } else {
                    Repository.getMonthRange(currentYear, currentMonth)
                }
            }
            else -> Repository.getMonthRange(currentYear, currentMonth)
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
        val (rangeStart, rangeEnd) = resolveRange(goal, referenceDateMs, currentYear, currentMonth)
        val matched = entries.filter { entry ->
            val inRange = entry.date in rangeStart..rangeEnd
            val matchesGoal = if (entry.goalId != null) {
                entry.goalId == goal.id
            } else {
                entry.category == goal.category
            }
            inRange && matchesGoal
        }

        val currentSeconds = matched.sumOf { it.effectiveDurationSeconds }
        val currentMinutes = currentSeconds / 60
        val currentCount = matched.sumOf { it.count }

        val targetType = goal.effectiveTargetType
        val targetSeconds = (goal.targetMinutes * 60).coerceAtLeast(0)
        val timeRatio = if (goal.targetMinutes > 0) (currentSeconds.toFloat() / targetSeconds).coerceAtLeast(0f) else 0f
        val countRatio = if (goal.targetCount > 0) (currentCount.toFloat() / goal.targetCount).coerceAtLeast(0f) else 0f

        val progressRatio = when (targetType) {
            "BOTH" -> minOf(timeRatio, countRatio)
            "COUNT" -> countRatio
            else -> timeRatio
        }.coerceAtLeast(0f)

        val isAchieved = when (targetType) {
            "BOTH" -> (goal.targetMinutes <= 0 || currentSeconds >= targetSeconds) &&
                (goal.targetCount <= 0 || currentCount >= goal.targetCount)
            "COUNT" -> goal.targetCount > 0 && currentCount >= goal.targetCount
            else -> goal.targetMinutes > 0 && currentSeconds >= targetSeconds
        }

        val today = Instant.ofEpochMilli(referenceDateMs).atZone(zone).toLocalDate()
        val startLocal = Instant.ofEpochMilli(rangeStart).atZone(zone).toLocalDate()
        val endLocal = Instant.ofEpochMilli(rangeEnd).atZone(zone).toLocalDate()
        val totalDays = (ChronoUnit.DAYS.between(startLocal, endLocal) + 1).coerceAtLeast(1)
        val elapsedDays = (ChronoUnit.DAYS.between(startLocal, today) + 1).coerceIn(1, totalDays)
        val remainingDays = (ChronoUnit.DAYS.between(today, endLocal) + 1).coerceAtLeast(1)
        val expectedRatio = (elapsedDays.toFloat() / totalDays.toFloat()).coerceIn(0f, 1f)

        val remainMin = ((targetSeconds - currentSeconds).coerceAtLeast(0) + 59) / 60
        val remainCnt = (goal.targetCount - currentCount).coerceAtLeast(0)
        val reqPerDayMin = if (remainMin > 0) ceil(remainMin.toDouble() / remainingDays.toDouble()).toInt() else 0
        val reqPerDayCnt = if (remainCnt > 0) ceil(remainCnt.toDouble() / remainingDays.toDouble()).toInt() else 0

        val (paceStatus, paceMessage) = when {
            goal.effectiveCompleted || isAchieved -> PaceStatus.COMPLETED to "달성 완료 🎉"
            goal.targetMinutes == 0 && goal.targetCount == 0 -> PaceStatus.NOT_STARTED to "목표치 미설정"
            goal.periodType == "DAILY" -> {
                val msg = buildString {
                    if (targetType != "COUNT" && remainMin > 0) append("오늘 ${TimeUtils.formatDurationMinutes(remainMin)} 남음")
                    if (targetType == "BOTH" && remainMin > 0 && remainCnt > 0) append(" · ")
                    if (targetType != "DURATION" && remainCnt > 0) append("${remainCnt}회 남음")
                }
                val st = if (progressRatio > 0f) PaceStatus.BEHIND else PaceStatus.NOT_STARTED
                st to msg.ifEmpty { "오늘 미달성" }
            }
            currentSeconds == 0 && currentCount == 0 -> {
                val need = when (targetType) {
                    "COUNT" -> "하루 ${reqPerDayCnt}회 필요"
                    "BOTH" -> "하루 ${reqPerDayMin}분·${reqPerDayCnt}회 필요"
                    else -> "하루 ${reqPerDayMin}분 필요"
                }
                PaceStatus.NOT_STARTED to "시작 전 · $need"
            }
            progressRatio >= expectedRatio -> {
                val diffMsg = if (targetType == "COUNT") {
                    val expectedCnt = (goal.targetCount * expectedRatio).toInt()
                    val ahead = (currentCount - expectedCnt).coerceAtLeast(0)
                    if (ahead > 0) "순조 +${ahead}회" else "순조롭게 진행 중"
                } else {
                    val expectedMin = (goal.targetMinutes * expectedRatio).toInt()
                    val ahead = (currentMinutes - expectedMin).coerceAtLeast(0)
                    if (ahead > 0) "순조 +${ahead}분" else "순조롭게 진행 중"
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
            targetMinutes = goal.targetMinutes,
            currentCount = currentCount,
            targetCount = goal.targetCount,
            timeRatio = timeRatio,
            countRatio = countRatio,
            progressRatio = progressRatio,
            isAchieved = isAchieved,
            paceStatus = paceStatus,
            paceMessage = paceMessage,
            requiredPerDayMinutes = reqPerDayMin,
            requiredPerDayCount = reqPerDayCnt,
            rangeStartMs = rangeStart,
            rangeEndMs = rangeEnd
        )
    }

    fun calculateAll(
        goals: List<Goal>,
        entries: List<Entry>,
        referenceDateMs: Long,
        currentYear: Int,
        currentMonth: Int
    ): Map<Long, GoalProgress> {
        return goals.associate { goal ->
            goal.id to calculateProgress(goal, entries, referenceDateMs, currentYear, currentMonth)
        }
    }

    fun defaultStartEndFor(
        periodType: String,
        referenceDateMs: Long,
        yearMonth: String,
        deadlineMs: Long = 0L
    ): Pair<Long, Long> {
        return when (periodType) {
            "DAILY" -> Repository.getDayRange(referenceDateMs)
            "WEEKLY" -> Repository.getWeekRange(referenceDateMs)
            "CUSTOM" -> {
                val (s, e) = if (deadlineMs > 0L) {
                    Repository.getDayRange(referenceDateMs).first to Repository.getDayRange(deadlineMs).second
                } else {
                    Repository.getDayRange(referenceDateMs)
                }
                s to maxOf(s, e)
            }
            else -> {
                val parts = yearMonth.split("-")
                val y = parts.getOrNull(0)?.toIntOrNull() ?: java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
                val m = parts.getOrNull(1)?.toIntOrNull() ?: (java.util.Calendar.getInstance().get(java.util.Calendar.MONTH) + 1)
                Repository.getMonthRange(y, m)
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
        customEndDate: Long = 0L
    ): Goal {
        val targetType = when {
            targetMinutes > 0 && targetCount > 0 -> "BOTH"
            targetCount > 0 && targetMinutes == 0 -> "COUNT"
            else -> "DURATION"
        }
        val (startDate, endDate) = if (periodType == "CUSTOM" && customStartDate > 0L && customEndDate >= customStartDate) {
            Repository.getDayRange(customStartDate).first to Repository.getDayRange(customEndDate).second
        } else {
            defaultStartEndFor(periodType, referenceDateMs, yearMonth, deadline)
        }
        val periodKey = if (periodType == "MONTHLY") yearMonth else TimeUtils.periodKeyFor(periodType, startDate)
        val cleanTitle = title.trim()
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
            targetMinutes = targetMinutes.coerceAtLeast(0),
            targetCount = targetCount.coerceAtLeast(0),
            deadline = deadline,
            autoComplete = autoComplete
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
