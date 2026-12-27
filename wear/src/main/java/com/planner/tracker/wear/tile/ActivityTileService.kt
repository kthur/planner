package com.planner.tracker.wear.tile

import android.net.Uri
import android.util.Log
import androidx.wear.tiles.ActionBuilders
import androidx.wear.tiles.ColorBuilders
import androidx.wear.tiles.DimensionBuilders
import androidx.wear.tiles.LayoutElementBuilders
import androidx.wear.tiles.ModifiersBuilders
import androidx.wear.tiles.RequestBuilders
import androidx.wear.tiles.ResourceBuilders
import androidx.wear.tiles.TileBuilders
import androidx.wear.tiles.TimelineBuilders
import androidx.wear.tiles.TileService
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.wearable.DataMapItem
import com.google.android.gms.wearable.Wearable
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class ActivityTileService : TileService() {
    companion object {
        private const val TAG = "ActivityTileService"
        private const val COLOR_PRIMARY = 0xFF52B788.toInt()
        private const val COLOR_TRACK = 0xFF1E2420.toInt()
        private const val COLOR_TEXT_PRIMARY = 0xFFF2F4F1.toInt()
        private const val COLOR_TEXT_SECONDARY = 0xFF9AA59C.toInt()
        private const val COLOR_WARNING = 0xFFFBBF24.toInt()
    }

    private val executor: ExecutorService = Executors.newSingleThreadExecutor()

    override fun onTileRequest(
        requestParams: RequestBuilders.TileRequest
    ): ListenableFuture<TileBuilders.Tile> {
        val future = SettableFuture.create<TileBuilders.Tile>()
        executor.execute {
            try {
                future.set(buildTile())
            } catch (e: Exception) {
                Log.e(TAG, "Failed to build tile", e)
                future.set(buildTileFallback())
            }
        }
        return future
    }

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
        } catch (e: Exception) {
            Log.w(TAG, "Failed to read today summary for tile", e)
        }

        return renderTile(totalSeconds, goalPercent, streak)
    }

    private fun buildTileFallback(): TileBuilders.Tile = renderTile(0, 0, 0)

    private fun renderTile(totalSeconds: Int, goalPercent: Int, streak: Int): TileBuilders.Tile {
        val timeText = when {
            totalSeconds == 0 -> "0분"
            totalSeconds < 60 -> "${totalSeconds}초"
            totalSeconds < 3600 -> "${totalSeconds / 60}분"
            else -> "${totalSeconds / 3600}시간 ${(totalSeconds % 3600) / 60}분"
        }

        val launchAction = ActionBuilders.LaunchAction.Builder()
            .setAndroidActivity(
                ActionBuilders.AndroidActivity.Builder()
                    .setPackageName(packageName)
                    .setClassName("com.planner.tracker.wear.WearMainActivity")
                    .build()
            )
            .build()

        val rootClickable = ModifiersBuilders.Modifiers.Builder()
            .setClickable(
                ModifiersBuilders.Clickable.Builder()
                    .setId("open_planner_wear")
                    .setOnClick(launchAction)
                    .build()
            )
            .build()

        val sweepDeg = (goalPercent.coerceIn(0, 100) / 100f) * 360f

        val trackArc = LayoutElementBuilders.Arc.Builder()
            .setAnchorAngle(DimensionBuilders.degrees(0f))
            .setAnchorType(LayoutElementBuilders.ARC_ANCHOR_CENTER)
            .addContent(
                LayoutElementBuilders.ArcLine.Builder()
                    .setLength(DimensionBuilders.degrees(360f))
                    .setThickness(DimensionBuilders.dp(6f))
                    .setColor(ColorBuilders.argb(COLOR_TRACK))
                    .build()
            )
            .build()

        val progressArc = LayoutElementBuilders.Arc.Builder()
            .setAnchorAngle(DimensionBuilders.degrees(0f))
            .setAnchorType(LayoutElementBuilders.ARC_ANCHOR_START)
            .addContent(
                LayoutElementBuilders.ArcLine.Builder()
                    .setLength(DimensionBuilders.degrees(sweepDeg.coerceAtLeast(if (goalPercent > 0) 6f else 0f)))
                    .setThickness(DimensionBuilders.dp(6f))
                    .setColor(ColorBuilders.argb(COLOR_PRIMARY))
                    .build()
            )
            .build()

        val centerColumn = LayoutElementBuilders.Column.Builder()
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .addContent(
                LayoutElementBuilders.Text.Builder()
                    .setText("오늘 집중")
                    .setFontStyle(
                        LayoutElementBuilders.FontStyle.Builder()
                            .setSize(DimensionBuilders.sp(12f))
                            .setColor(ColorBuilders.argb(COLOR_TEXT_SECONDARY))
                            .build()
                    )
                    .build()
            )
            .addContent(LayoutElementBuilders.Spacer.Builder().setHeight(DimensionBuilders.dp(4f)).build())
            .addContent(
                LayoutElementBuilders.Text.Builder()
                    .setText(timeText)
                    .setFontStyle(
                        LayoutElementBuilders.FontStyle.Builder()
                            .setSize(DimensionBuilders.sp(22f))
                            .setWeight(LayoutElementBuilders.FONT_WEIGHT_BOLD)
                            .setColor(ColorBuilders.argb(COLOR_TEXT_PRIMARY))
                            .build()
                    )
                    .build()
            )
            .addContent(LayoutElementBuilders.Spacer.Builder().setHeight(DimensionBuilders.dp(4f)).build())
            .addContent(
                LayoutElementBuilders.Text.Builder()
                    .setText("목표 ${goalPercent}%")
                    .setFontStyle(
                        LayoutElementBuilders.FontStyle.Builder()
                            .setSize(DimensionBuilders.sp(13f))
                            .setWeight(LayoutElementBuilders.FONT_WEIGHT_BOLD)
                            .setColor(ColorBuilders.argb(COLOR_PRIMARY))
                            .build()
                    )
                    .build()
            )
            .apply {
                if (streak > 0) {
                    addContent(LayoutElementBuilders.Spacer.Builder().setHeight(DimensionBuilders.dp(3f)).build())
                    addContent(
                        LayoutElementBuilders.Text.Builder()
                            .setText("${streak}일 연속")
                            .setFontStyle(
                                LayoutElementBuilders.FontStyle.Builder()
                                    .setSize(DimensionBuilders.sp(11f))
                                    .setColor(ColorBuilders.argb(COLOR_WARNING))
                                    .build()
                            )
                            .build()
                    )
                }
            }
            .build()

        val rootBox = LayoutElementBuilders.Box.Builder()
            .setWidth(DimensionBuilders.expand())
            .setHeight(DimensionBuilders.expand())
            .setHorizontalAlignment(LayoutElementBuilders.HORIZONTAL_ALIGN_CENTER)
            .setVerticalAlignment(LayoutElementBuilders.VERTICAL_ALIGN_CENTER)
            .setModifiers(rootClickable)
            .addContent(trackArc)
            .apply {
                if (goalPercent > 0) {
                    addContent(progressArc)
                }
            }
            .addContent(centerColumn)
            .build()

        val layout = LayoutElementBuilders.Layout.Builder().setRoot(rootBox).build()
        val entry = TimelineBuilders.TimelineEntry.Builder().setLayout(layout).build()
        val timeline = TimelineBuilders.Timeline.Builder().addTimelineEntry(entry).build()

        return TileBuilders.Tile.Builder()
            .setResourcesVersion("3")
            .setFreshnessIntervalMillis(30 * 60 * 1000L)
            .setTimeline(timeline)
            .build()
    }

    override fun onResourcesRequest(
        requestParams: RequestBuilders.ResourcesRequest
    ): ListenableFuture<ResourceBuilders.Resources> {
        return Futures.immediateFuture(ResourceBuilders.Resources.Builder().setVersion("3").build())
    }

    override fun onDestroy() {
        executor.shutdownNow()
        super.onDestroy()
    }
}
