package com.planner.tracker.domain

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.room.withTransaction
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.planner.tracker.data.AppDatabase
import com.planner.tracker.data.CloudService
import com.planner.tracker.data.Entry
import com.planner.tracker.data.Goal
import com.planner.tracker.data.UserPreferencesRepository
import com.planner.tracker.widget.GoalWidgetProvider
import com.planner.tracker.workers.CloudSyncWorker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File

class SyncManager(
    private val context: Context,
    private val db: AppDatabase,
    private val prefsRepo: UserPreferencesRepository,
    private val goalProgressUseCase: GoalProgressUseCase
) {
    private val syncMutex = Mutex()

    fun refreshWidgets() {
        try {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, GoalWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                val intent = Intent(context, GoalWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                context.sendBroadcast(intent)
            }
        } catch (e: Exception) {
            Log.w("SyncManager", "Widget update broadcast failed", e)
        }
    }

    fun enqueueCloudSync() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<CloudSyncWorker>()
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "cloud_sync_work",
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    suspend fun syncPending(specificEntryId: Long? = null): Boolean {
        val user = CloudService.auth.currentUser ?: return true
        val profile = try {
            CloudService.firestore.collection("users").document(user.uid).get().await()
                .toObject(CloudService.UserProfile::class.java)
        } catch (e: Exception) {
            Log.w("SyncManager", "Failed to load user profile for sync", e)
            return false
        } ?: return true
        val group = profile.groupId?.takeIf { it.isNotBlank() } ?: return true
        if (profile.uid.isNotBlank() && profile.uid != user.uid) return true

        val userPrefs = prefsRepo.getPreferencesOnce()
        return syncMutex.withLock {
            var allSucceeded = true
            val dao = db.entryDao()

            for (item in dao.pending(user.uid, group)) {
                val stub = Entry(date = 0, category = "", syncId = item.syncId, legacyId = item.legacyId)
                try {
                    CloudService.writeEntry(group, user.uid, "", stub, delete = true)
                    dao.complete(item)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("SyncManager", "Delete sync pending", e)
                    allSucceeded = false
                }
            }

            val ids = if (specificEntryId == null) dao.getUnsyncedEntries().map { it.id } else listOf(specificEntryId)
            val now = System.currentTimeMillis()
            val allGoals = db.goalDao().getActiveGoalsOnce()

            for (key in ids) {
                if (CloudService.auth.currentUser?.uid != user.uid) return@withLock false
                val entry = dao.getEntryById(key) ?: continue
                if (entry.isSynced) continue
                try {
                    val fileName = entry.photoUri
                    val ready = if (!fileName.isNullOrEmpty() && entry.photoUrl.isNullOrBlank()) {
                        val file = File(context.filesDir, "photos/$fileName")
                        check(file.isFile) { "사진 파일이 없습니다." }
                        val url = CloudService.uploadPhoto(group, Uri.fromFile(file), entry.syncId)
                        entry.copy(photoUrl = url)
                    } else entry

                    val snapshot = buildGoalSnapshot(ready, allGoals, now)
                    if (dao.getEntryById(key) != entry) continue
                    CloudService.writeEntry(
                        groupId = group,
                        uid = user.uid,
                        name = profile.displayName.ifBlank { "멤버" },
                        entry = ready,
                        shareLocation = userPrefs.shareLocationEnabled,
                        goalProgressSnapshot = snapshot
                    )
                    db.withTransaction {
                        if (dao.getEntryById(key) == entry) dao.update(ready.copy(isSynced = true))
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("SyncManager", "Entry sync pending: id=$key", e)
                    allSucceeded = false
                }
            }

            if (allSucceeded) {
                prefsRepo.setLastSyncedAt(System.currentTimeMillis())
            }
            allSucceeded
        }
    }

    private suspend fun buildGoalSnapshot(entry: Entry, activeGoals: List<Goal>, now: Long): Map<String, Any>? {
        val matchedGoal = entry.goalId?.let { id -> activeGoals.find { it.id == id } }
            ?: activeGoals.firstOrNull { it.category == entry.category && it.status == "ACTIVE" }
            ?: return null
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = now }
        val y = cal.get(java.util.Calendar.YEAR)
        val m = cal.get(java.util.Calendar.MONTH) + 1
        val (rStart, rEnd) = goalProgressUseCase.resolveRange(matchedGoal, now, y, m)
        val entries = db.entryDao().getEntriesBetweenOnce(rStart, rEnd)
        val progress = goalProgressUseCase.calculateProgress(matchedGoal, entries, now, y, m)
        return mapOf(
            "goalId" to matchedGoal.id,
            "title" to matchedGoal.displayTitle.take(120),
            "category" to matchedGoal.category.take(100),
            "periodType" to matchedGoal.periodType,
            "targetType" to matchedGoal.effectiveTargetType,
            "targetMinutes" to matchedGoal.targetMinutes,
            "targetCount" to matchedGoal.targetCount,
            "currentMinutes" to progress.currentMinutes,
            "currentCount" to progress.currentCount,
            "progressRatio" to progress.progressRatio.toDouble().coerceIn(0.0, 1000.0),
            "status" to matchedGoal.status
        )
    }
}
