package com.planner.tracker.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.WeekFields
import java.util.Calendar
import java.util.Locale

data class TimeRangeResult(
    val effectiveStartMs: Long,
    val effectiveEndMs: Long,
    val durationMinutes: Int,
    val crossedMidnight: Boolean,
    val isValid: Boolean
)

object TimeUtils {
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    /**
     * Bind the hour/minute of [timeSourceMs] onto the calendar day of [targetDateMs].
     */
    fun bindTimeToDate(targetDateMs: Long, timeSourceMs: Long): Long {
        val src = Calendar.getInstance().apply { timeInMillis = timeSourceMs }
        return Calendar.getInstance().apply {
            timeInMillis = targetDateMs
            set(Calendar.HOUR_OF_DAY, src.get(Calendar.HOUR_OF_DAY))
            set(Calendar.MINUTE, src.get(Calendar.MINUTE))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    /**
     * Midnight-crossing range computation:
     * - `endTime < startTime` strictly treats end as next day (`+1 day`).
     * - `endTime == startTime` is invalid (0 min range).
     */
    fun resolveRange(startTimeMs: Long, endTimeMs: Long): TimeRangeResult {
        if (startTimeMs <= 0L || endTimeMs <= 0L) {
            return TimeRangeResult(startTimeMs, endTimeMs, 0, crossedMidnight = false, isValid = false)
        }
        val startCal = Calendar.getInstance().apply {
            timeInMillis = startTimeMs
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endRawCal = Calendar.getInstance().apply {
            timeInMillis = endTimeMs
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        // Compare on the same base day first to handle edits where user changed start/end time pickers
        val endCal = Calendar.getInstance().apply {
            timeInMillis = startCal.timeInMillis
            set(Calendar.HOUR_OF_DAY, endRawCal.get(Calendar.HOUR_OF_DAY))
            set(Calendar.MINUTE, endRawCal.get(Calendar.MINUTE))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val sMs = startCal.timeInMillis
        val eSameDayMs = endCal.timeInMillis
        return when {
            eSameDayMs == sMs -> TimeRangeResult(sMs, eSameDayMs, 0, crossedMidnight = false, isValid = false)
            eSameDayMs < sMs -> {
                endCal.add(Calendar.DAY_OF_MONTH, 1)
                val eNextMs = endCal.timeInMillis
                val mins = ((eNextMs - sMs) / 60_000L).toInt().coerceAtLeast(0)
                TimeRangeResult(sMs, eNextMs, mins, crossedMidnight = mins > 0, isValid = mins > 0)
            }
            else -> {
                val mins = ((eSameDayMs - sMs) / 60_000L).toInt().coerceAtLeast(0)
                TimeRangeResult(sMs, eSameDayMs, mins, crossedMidnight = false, isValid = mins > 0)
            }
        }
    }

    fun formatDurationSeconds(totalSeconds: Int): String {
        val sec = totalSeconds.coerceAtLeast(0)
        return when {
            sec == 0 -> "0분"
            sec < 60 -> "${sec}초"
            sec < 3600 -> {
                val m = sec / 60
                val s = sec % 60
                if (s > 0 && m < 5) "${m}분 ${s}초" else "${m}분"
            }
            else -> {
                val h = sec / 3600
                val m = (sec % 3600) / 60
                if (m > 0) "${h}시간 ${m}분" else "${h}시간"
            }
        }
    }

    fun formatDurationMinutes(totalMinutes: Int): String {
        val min = totalMinutes.coerceAtLeast(0)
        val h = min / 60
        val m = min % 60
        return when {
            h > 0 && m > 0 -> "${h}시간 ${m}분"
            h > 0 -> "${h}시간"
            else -> "${m}분"
        }
    }

    fun formatTimerClock(elapsedSeconds: Long): String {
        val sec = elapsedSeconds.coerceAtLeast(0L)
        val h = sec / 3600L
        val m = (sec % 3600L) / 60L
        val s = sec % 60L
        return String.format(Locale.ROOT, "%02d:%02d:%02d", h, m, s)
    }

    fun periodKeyFor(periodType: String, dateMs: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val date = Instant.ofEpochMilli(dateMs).atZone(zone).toLocalDate()
        return when (periodType) {
            "DAILY" -> date.toString() // YYYY-MM-DD
            "WEEKLY" -> {
                val wf = WeekFields.ISO
                val week = date.get(wf.weekOfWeekBasedYear())
                val year = date.get(wf.weekBasedYear())
                String.format(Locale.ROOT, "%04d-W%02d", year, week)
            }
            "MONTHLY" -> String.format(Locale.ROOT, "%04d-%02d", date.year, date.monthValue)
            else -> "CUSTOM"
        }
    }

    fun millisToLocalDate(millis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    fun isSameDay(a: Long, b: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean =
        millisToLocalDate(a, zone) == millisToLocalDate(b, zone)

    fun nextDayDelayMs(hour: Int, minute: Int, nowMs: Long = System.currentTimeMillis()): Long {
        val now = Calendar.getInstance().apply { timeInMillis = nowMs }
        val target = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (target.timeInMillis <= now.timeInMillis + 1_000L) {
            target.add(Calendar.DAY_OF_MONTH, 1)
        }
        return (target.timeInMillis - now.timeInMillis).coerceAtLeast(60_000L)
    }

    fun millisUntilNextMidnight(nowMs: Long = System.currentTimeMillis()): Long {
        val nextMidnight = Calendar.getInstance().apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 1)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_MONTH, 1)
        }
        return (nextMidnight.timeInMillis - nowMs).coerceAtLeast(1_000L)
    }

    fun approxDayMs(): Long = DAY_MS
}
