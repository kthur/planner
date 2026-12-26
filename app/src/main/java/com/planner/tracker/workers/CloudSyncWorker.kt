package com.planner.tracker.workers

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.planner.tracker.PlannerApp

class CloudSyncWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {
    companion object {
        private const val TAG = "CloudSyncWorker"
        private const val MAX_RETRY_ATTEMPTS = 5
    }

    override suspend fun doWork(): Result {
        val app = applicationContext as PlannerApp
        val ok = app.container.syncManager.syncPending()
        if (ok) return Result.success()
        if (runAttemptCount >= MAX_RETRY_ATTEMPTS) {
            Log.w(TAG, "Cloud sync exhausted $MAX_RETRY_ATTEMPTS retries; giving up until next trigger")
            return Result.failure()
        }
        return Result.retry()
    }
}
