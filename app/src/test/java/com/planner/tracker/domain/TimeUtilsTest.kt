package com.planner.tracker.domain

import org.junit.Assert.*
import org.junit.Test
import java.time.ZoneId
import java.util.Calendar

class TimeUtilsTest {
    private fun timeAt(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        return Calendar.getInstance().apply {
            set(year, month - 1, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test fun resolvesMidnightCrossingRange() {
        val start = timeAt(2026, 12, 26, 23, 30)
        val endSameDay = timeAt(2026, 12, 26, 0, 30)
        val res = TimeUtils.resolveRange(start, endSameDay)
        assertTrue(res.isValid)
        assertTrue(res.crossedMidnight)
        assertEquals(60, res.durationMinutes)
        assertEquals(start + 60 * 60_000L, res.effectiveEndMs)
    }

    @Test fun rejectsEqualStartAndEndTime() {
        val t = timeAt(2026, 12, 26, 14, 0)
        val res = TimeUtils.resolveRange(t, t)
        assertFalse(res.isValid)
        assertFalse(res.crossedMidnight)
        assertEquals(0, res.durationMinutes)
    }

    @Test fun formatsDurationSecondsAccurately() {
        assertEquals("0분", TimeUtils.formatDurationSeconds(0))
        assertEquals("45초", TimeUtils.formatDurationSeconds(45))
        assertEquals("1분 30초", TimeUtils.formatDurationSeconds(90))
        assertEquals("20분", TimeUtils.formatDurationSeconds(1200))
        assertEquals("1시간 5분", TimeUtils.formatDurationSeconds(3900))
        assertEquals("2시간", TimeUtils.formatDurationSeconds(7200))
    }

    @Test fun computesPeriodKeys() {
        val ms = timeAt(2026, 12, 26, 10, 0)
        val zone = ZoneId.systemDefault()
        assertEquals("2026-12-26", TimeUtils.periodKeyFor("DAILY", ms, zone))
        assertEquals("2026-12", TimeUtils.periodKeyFor("MONTHLY", ms, zone))
        assertTrue(TimeUtils.periodKeyFor("WEEKLY", ms, zone).startsWith("2026-W"))
    }

    @Test fun nextDayDelayIsPositive() {
        val morning = timeAt(2026, 12, 26, 9, 0)
        val delaySameDay = TimeUtils.nextDayDelayMs(20, 0, morning)
        assertEquals(11 * 60 * 60_000L, delaySameDay)

        val night = timeAt(2026, 12, 26, 22, 0)
        val delayNextDay = TimeUtils.nextDayDelayMs(20, 0, night)
        assertEquals(22 * 60 * 60_000L, delayNextDay)
    }
}
