package com.planner.tracker.data

import com.planner.tracker.viewmodel.Streaks
import java.time.LocalDate
import java.time.ZoneId
import java.util.TimeZone
import org.junit.Assert.*
import org.junit.Test

class PlannerCoreTest {
    private val zone = ZoneId.of("Asia/Seoul")
    private fun ms(date: String, z: ZoneId = zone) = LocalDate.parse(date).atStartOfDay(z).toInstant().toEpochMilli()

    @Test fun sundayBelongsToPreviousMonday() {
        val z = ZoneId.systemDefault()
        val sunday = ms("2025-01-05", z)
        assertEquals(ms("2024-12-30", z) to ms("2025-01-06", z) - 1, Repository.getWeekRange(sunday))
    }

    @Test fun leapMonth() {
        val z = ZoneId.systemDefault()
        assertEquals(ms("2024-02-01", z) to ms("2024-03-01", z) - 1, Repository.getMonthRange(2024, 2))
    }

    @Test fun daylightSavingDays() {
        val previous = TimeZone.getDefault()
        try {
            val ny = ZoneId.of("America/New_York")
            TimeZone.setDefault(TimeZone.getTimeZone(ny))
            for ((day, hours) in listOf("2024-03-10" to 23, "2024-11-03" to 25)) {
                val (start, end) = Repository.getDayRange(ms(day, ny))
                assertEquals(hours * 3600000L, end - start + 1)
            }
        } finally { TimeZone.setDefault(previous) }
    }

    @Test fun streakIgnoresDuplicatesAndFutureDates() {
        val today = LocalDate.parse("2024-03-01")
        val dates = listOf(ms("2024-03-02"), ms("2024-02-29"), ms("2024-03-01"), ms("2024-03-01") + 100)
        assertEquals(Streaks(2, 2), Streaks.calculate(dates, zone, today))
    }

    @Test fun longestSurvivesGap() {
        val today = LocalDate.parse("2024-03-04")
        assertEquals(Streaks(0, 0), Streaks.calculate(emptyList(), zone, today))
        val dates = listOf(ms("2024-02-28"), ms("2024-02-29"), ms("2024-03-01"), ms("2024-03-04"))
        assertEquals(Streaks(1, 3), Streaks.calculate(dates, zone, today))
    }

    @Test fun csvQuotesFreeText() {
        val row = Entry(date = 1, category = "a,b", note = "a\"b\nc")
        val csv = buildString { CsvExport.write(listOf(row), this) }
        assertTrue(csv.contains("\"a,b\""))
        assertTrue(csv.contains("\"a\"\"b\nc\""))
    }

    @Test fun csvSanitizesFormulaInjection() {
        val row = Entry(date = 1, category = "=SUM(1,2)", note = "+cmd|'/C calc'!A0", locationName = "@evil")
        val csv = buildString { CsvExport.write(listOf(row), this) }
        assertTrue(csv.contains("\"'=SUM(1,2)\""))
        assertTrue(csv.contains("\"'+cmd|'/C calc'!A0\""))
        assertTrue(csv.contains("\"'@evil\""))
    }

    @Test fun streakTracksAtRiskWhenYesterdayLogged() {
        val today = LocalDate.parse("2024-03-03")
        val dates = listOf(ms("2024-03-01"), ms("2024-03-02"))
        assertEquals(Streaks(current = 0, longest = 2, atRisk = 2), Streaks.calculate(dates, zone, today))
    }

    @Test fun syncIdentitySurvivesEdit() {
        val row = Entry(id = 1, date = 1, category = "a")
        assertEquals(row.syncId, row.copy(minutes = 20).syncId)
        assertNotEquals(row.syncId, Entry(id = 1, date = 1, category = "b").syncId)
    }
}
