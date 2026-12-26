package com.planner.tracker.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal object CsvExport {
    private fun quote(value: String) = "\"" + value.replace("\"", "\"\"") + "\""

    fun write(entries: List<Entry>, output: Appendable) {
        val format = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT)
        output.appendLine("date,category,minutes,durationSeconds,count,entryType,note,startTime,endTime,latitude,longitude,locationName")
        for (e in entries) {
            val seconds = e.effectiveDurationSeconds
            output.appendLine(
                listOf(
                    format.format(Date(e.date)),
                    quote(e.category),
                    e.minutes,
                    seconds,
                    e.count,
                    quote(e.entryType),
                    quote(e.note),
                    e.startTime,
                    e.endTime,
                    e.latitude ?: "",
                    e.longitude ?: "",
                    quote(e.locationName.orEmpty())
                ).joinToString(",")
            )
        }
    }
}
