package com.planner.tracker.wear.tile

import android.net.Uri
import androidx.wear.tiles.LayoutElementBuilders
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.ResourceBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TileService
import androidx.wear.tiles.TimelineBuilders
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class ActivityTileService : TileService() {

    override fun onTileRequest(
        requestParams: RequestBuilders.TileRequest
    ): ListenableFuture<TileBuilders.Tile> = Futures.immediateFuture(buildTile())

    private fun buildTile(): TileBuilders.Tile {
        var totalSeconds = 0
        var goalPercent = 0
        var streak = 0
        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())

        try {
            val dataClient = Wearable.getDataClient(applicationContext)
            val uri = Uri.Builder().scheme("wear").path("/today_total_minutes").build()
            val dataItem = Tasks.await(dataClient.getDataItem(uri), 2, TimeUnit.SECONDS)
            if (dataItem != null) {
                val dataMap = DataMapItem.fromDataItem(dataItem).dataMap
                val remoteDay = dataMap.getString("day_key", "")
                streak = dataMap.getInt("current_streak", 0).coerceAtLeast(0)
                if (remoteDay.isEmpty() || remoteDay == todayKey) {
                    totalSeconds = dataMap.getInt("total_seconds", dataMap.getInt("total_minutes", 0) * 60).coerceAtLeast(0)
                    goalPercent = dataMap.getInt("goal_percent", 0).coerceIn(0, 100)
                }
            }
        } catch (_: Exception) {
        }

        val timeText = when {
            totalSeconds == 0 -> "0분"
            totalSeconds < 60 -> "${totalSeconds}초"
            totalSeconds < 3600 -> "${totalSeconds / 60}분"
            else -> "${totalSeconds / 3600}시간 ${(totalSeconds % 3600) / 60}분"
        }

        val column = LayoutElementBuilders.Column.Builder()
            .addContent(LayoutElementBuilders.Text.Builder().setText("오늘 누적: $timeText").build())
            .addContent(
                LayoutElementBuilders.Text.Builder()
                    .setText("목표 ${goalPercent}%" + if (streak > 0) " · 🔥 ${streak}일" else "")
                    .build()
            )
            .build()

        val layout = LayoutElementBuilders.Layout.Builder().setRoot(column).build()
        val entry = TimelineBuilders.TimelineEntry.Builder().setLayout(layout).build()
        val timeline = TimelineBuilders.Timeline.Builder().addTimelineEntry(entry).build()

        return TileBuilders.Tile.Builder()
            .setResourcesVersion("2")
            .setTimeline(timeline)
            .build()
    }

    override fun onResourcesRequest(
        requestParams: RequestBuilders.ResourcesRequest
    ): ListenableFuture<ResourceBuilders.Resources> {
        return Futures.immediateFuture(ResourceBuilders.Resources.Builder().setVersion("2").build())
    }
}
