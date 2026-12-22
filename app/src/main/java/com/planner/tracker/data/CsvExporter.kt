package com.planner.tracker.data

import java.io.OutputStream
import java.io.OutputStreamWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CsvExporter {
    private fun escapeCsv(value: String): String {
        val cleaned = value.replace("\r\n", " ").replace("\n", " ")
        val escaped = cleaned.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    fun export(entries: List<Entry>, outputStream: OutputStream) {
        val writer = OutputStreamWriter(outputStream, "UTF-8")
        // UTF-8 BOM을 헤더 맨 앞에 명시적으로 써주어, 엑셀에서 한글 인코딩이 정상적으로 디코딩되도록 처리합니다.
        writer.write('\ufeff'.code)
        writer.write("날짜,카테고리,기록시간(분),횟수,메모,구분,위도,경도,위치\n")

        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        for (entry in entries) {
            val dateStr = sdf.format(Date(entry.date))
            val category = escapeCsv(entry.category)
            val note = escapeCsv(entry.note)
            val type = escapeCsv(entry.entryType)
            val lat = entry.latitude?.toString() ?: ""
            val lng = entry.longitude?.toString() ?: ""
            val locName = escapeCsv(entry.locationName ?: "")
            writer.write("$dateStr,$category,${entry.minutes},${entry.count},$note,$type,$lat,$lng,$locName\n")
        }
        writer.flush()
        writer.close()
    }
}
