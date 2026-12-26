package com.planner.tracker.wear.presentation

import android.content.ComponentName
import android.util.Log
import androidx.wear.tiles.TileService
import androidx.wear.watchface.complications.datasource.ComplicationDataSourceUpdateRequester
import com.google.android.gms.wearable.DataEvent
import com.google.android.gms.wearable.DataEventBuffer
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import com.planner.tracker.wear.complication.TodayTimeComplicationService
import com.planner.tracker.wear.tile.ActivityTileService

class WearService : WearableListenerService() {
    companion object {
        private const val TAG = "WearService"
    }

    override fun onDataChanged(dataEvents: DataEventBuffer) {
        super.onDataChanged(dataEvents)
        var summaryChanged = false
        for (event in dataEvents) {
            if (event.type == DataEvent.TYPE_CHANGED && event.dataItem.uri.path == "/today_total_minutes") {
                summaryChanged = true
            }
        }
        if (summaryChanged) {
            runCatching {
                TileService.getUpdater(applicationContext).requestUpdate(ActivityTileService::class.java)
            }.onFailure { e ->
                Log.w(TAG, "Failed to request tile update", e)
            }
            runCatching {
                ComplicationDataSourceUpdateRequester.create(
                    applicationContext,
                    ComponentName(applicationContext, TodayTimeComplicationService::class.java)
                ).requestUpdateAll()
            }.onFailure { e ->
                Log.w(TAG, "Failed to request complication update", e)
            }
        }
        Log.d(TAG, "WearService onDataChanged triggered. summaryChanged=$summaryChanged")
    }

    override fun onMessageReceived(messageEvent: MessageEvent) {
        super.onMessageReceived(messageEvent)
        Log.d(TAG, "WearService onMessageReceived: path=${messageEvent.path}")
    }
}
