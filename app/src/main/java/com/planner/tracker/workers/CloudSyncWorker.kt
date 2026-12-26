package com.planner.tracker.workers

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.planner.tracker.PlannerApp

class CloudSyncWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as PlannerApp
        val ok = app.container.syncManager.syncPending()
        return if (ok) Result.success() else Result.retry()
    }
}
