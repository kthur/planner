package com.planner.tracker.viewmodel

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal data class Streaks(val current: Int, val longest: Int, val atRisk: Int = 0) {
    companion object {
        fun calculate(dates: List<Long>, zone: ZoneId = ZoneId.systemDefault(),
                      today: LocalDate = LocalDate.now(zone)): Streaks {
            val days = dates.mapTo(HashSet<Long>()) { Instant.ofEpochMilli(it).atZone(zone).toLocalDate().toEpochDay() }
            val end = today.toEpochDay()
            var current = 0
            var longest = 0
            var atRisk = 0
            for (last in days) {
                if (last > end || (last < end && last + 1 in days)) continue
                var length = 1
                while (last - length in days) length++
                if (last == end) current = length
                else if (last == end - 1) atRisk = length
                longest = maxOf(longest, length)
            }
            return Streaks(current, longest, atRisk)
        }
    }
}
