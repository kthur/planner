package com.planner.tracker.wear.complication

import android.net.Uri
import android.util.Log
import androidx.wear.watchface.complications.data.ComplicationData
import androidx.wear.watchface.complications.data.ComplicationType
import androidx.wear.watchface.complications.data.PlainComplicationText
import androidx.wear.watchface.complications.data.ShortTextComplicationData
import androidx.wear.watchface.complications.datasource.ComplicationRequest
import androidx.wear.watchface.complications.datasource.SuspendingComplicationDataSourceService
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class TodayTimeComplicationService : SuspendingComplicationDataSourceService() {
    companion object {
        private const val TAG = "TodayTimeComplication"
    }

    override fun getPreviewData(type: ComplicationType): ComplicationData? {
        if (type != ComplicationType.SHORT_TEXT) return null
        return ShortTextComplicationData.Builder(
            text = PlainComplicationText.Builder("1h20m").build(),
            contentDescription = PlainComplicationText.Builder("오늘의 Planner 누적 기록 시간").build()
        ).build()
    }

    override suspend fun onComplicationRequest(request: ComplicationRequest): ComplicationData? {
        if (request.complicationType != ComplicationType.SHORT_TEXT) return null

        var totalSeconds = 0
        var goalPercent = 0
        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())

        withContext<Unit>(Dispatchers.IO) {
            try {
                val dataClient = Wearable.getDataClient(applicationContext)
                val uri = Uri.Builder().scheme("wear").path("/today_total_minutes").build()
                val dataItem = Tasks.await(dataClient.getDataItem(uri), 2, TimeUnit.SECONDS)
                if (dataItem != null) {
                    val dataMap = DataMapItem.fromDataItem(dataItem).dataMap
                    val remoteDay = dataMap.getString("day_key", "")
                    if (remoteDay.isEmpty() || remoteDay == todayKey) {
                        totalSeconds = dataMap.getInt("total_seconds", dataMap.getInt("total_minutes", 0) * 60).coerceAtLeast(0)
                        goalPercent = dataMap.getInt("goal_percent", 0).coerceIn(0, 100)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to read today summary for complication", e)
            }
        }

        val compact = when {
            totalSeconds == 0 -> "0분"
            totalSeconds < 60 -> "${totalSeconds}초"
            totalSeconds < 3600 -> "${totalSeconds / 60}분"
            else -> "${totalSeconds / 3600}h${(totalSeconds % 3600) / 60}m"
        }

        return ShortTextComplicationData.Builder(
            text = PlainComplicationText.Builder(compact).build(),
            contentDescription = PlainComplicationText.Builder("오늘 기록 $compact · 목표 $goalPercent%").build()
        ).build()
    }
}
