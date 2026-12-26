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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import java.io.File
import java.util.Calendar
import java.util.concurrent.TimeUnit

class SyncManager(
    private val context: Context,
    private val db: AppDatabase,
    private val prefsRepo: UserPreferencesRepository,
    private val goalProgressUseCase: GoalProgressUseCase
) {
    private val syncMutex = Mutex()
    private val validStatuses = setOf("ACTIVE", "COMPLETED", "ARCHIVED")
    private val validPeriods = setOf("DAILY", "WEEKLY", "MONTHLY", "CUSTOM")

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
            .setInitialDelay(2, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "cloud_sync_work",
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            request
        )
    }

    private fun resolvePhotoFileSafely(fileName: String): File? {
        if (fileName.contains("/") || fileName.contains("\\") || fileName.contains("..")) return null
        val photosDir = File(context.filesDir, "photos").canonicalFile
        val target = File(photosDir, fileName).canonicalFile
        return if (target.parentFile == photosDir && target.isFile) target else null
    }

    suspend fun syncPending(specificEntryId: Long? = null): Boolean {
        val user = CloudService.auth.currentUser ?: return true
        return syncMutex.withLock {
            val profile = try {
                CloudService.firestore.collection("users").document(user.uid).get().await()
                    .toObject(CloudService.UserProfile::class.java)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("SyncManager", "Failed to load user profile for sync", e)
                return@withLock false
            } ?: return@withLock true
            val group = profile.groupId?.takeIf { it.isNotBlank() } ?: return@withLock true
            if (profile.uid.isNotBlank() && profile.uid != user.uid) return@withLock true

            val userPrefs = prefsRepo.getPreferencesOnce()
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
            if (ids.isEmpty()) {
                if (allSucceeded) prefsRepo.setLastSyncedAt(System.currentTimeMillis())
                return@withLock allSucceeded
            }

            val allGoals = db.goalDao().getActiveGoalsOnce()
            // Batch prefetch entries across goal ranges to avoid N+1 DB queries
            val entryCacheByGoal = mutableMapOf<Pair<Long, Long>, List<Entry>>()

            for (key in ids) {
                if (CloudService.auth.currentUser?.uid != user.uid) return@withLock false
                val entry = dao.getEntryById(key) ?: continue
                if (entry.isSynced) continue
                try {
                    val fileName = entry.photoUri
                    val ready = if (!fileName.isNullOrEmpty() && entry.photoUrl.isNullOrBlank()) {
                        val file = resolvePhotoFileSafely(fileName)
                            ?: error("사진 파일이 없습니다.")
                        val url = CloudService.uploadPhoto(group, Uri.fromFile(file), entry.syncId)
                        // Persist uploaded photoUrl immediately so concurrent edits don't force re-upload
                        db.withTransaction {
                            val latest = dao.getEntryById(key)
                            if (latest != null && latest.photoUri == fileName && latest.photoUrl.isNullOrBlank()) {
                                dao.update(latest.copy(photoUrl = url))
                            }
                        }
                        entry.copy(photoUrl = url)
                    } else entry

                    val refDateMs = if (ready.date > 0L) ready.date else System.currentTimeMillis()
                    val snapshot = buildGoalSnapshot(ready, allGoals, refDateMs, entryCacheByGoal)
                    val currentBeforeWrite = dao.getEntryById(key) ?: continue
                    if (currentBeforeWrite.updatedAt != entry.updatedAt || currentBeforeWrite.note != entry.note) {
                        continue
                    }
                    CloudService.writeEntry(
                        groupId = group,
                        uid = user.uid,
                        name = profile.displayName.ifBlank { "멤버" },
                        entry = ready,
                        shareLocation = userPrefs.shareLocationEnabled,
                        goalProgressSnapshot = snapshot
                    )
                    db.withTransaction {
                        val latest = dao.getEntryById(key)
                        if (latest != null && latest.updatedAt == entry.updatedAt) {
                            dao.update(latest.copy(photoUrl = ready.photoUrl ?: latest.photoUrl, isSynced = true))
                        }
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

    private suspend fun buildGoalSnapshot(
        entry: Entry,
        activeGoals: List<Goal>,
        referenceDateMs: Long,
        rangeCache: MutableMap<Pair<Long, Long>, List<Entry>>
    ): Map<String, Any>? {
        val matchedGoal = entry.goalId?.let { id -> activeGoals.find { it.id == id } }
            ?: activeGoals.firstOrNull { it.category == entry.category && it.status == "ACTIVE" }
            ?: return null
        val cal = Calendar.getInstance().apply { timeInMillis = referenceDateMs }
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        val range = goalProgressUseCase.resolveRange(matchedGoal, referenceDateMs, y, m)
        val entries = rangeCache.getOrPut(range) {
            db.entryDao().getEntriesBetweenOnce(range.first, range.second)
        }
        val progress = goalProgressUseCase.calculateProgress(matchedGoal, entries, referenceDateMs, y, m)
        val safePeriod = if (matchedGoal.periodType in validPeriods) matchedGoal.periodType else "MONTHLY"
        val safeStatus = if (matchedGoal.status in validStatuses) matchedGoal.status else "ACTIVE"
        return mapOf(
            "goalId" to matchedGoal.id,
            "title" to matchedGoal.displayTitle.take(120),
            "category" to matchedGoal.category.take(100),
            "periodType" to safePeriod,
            "targetType" to matchedGoal.effectiveTargetType,
            "targetMinutes" to matchedGoal.targetMinutes.coerceIn(0, 1_000_000),
            "targetCount" to matchedGoal.targetCount.coerceIn(0, 1_000_000),
            "currentMinutes" to progress.currentMinutes.coerceIn(0, 10_000_000),
            "currentCount" to progress.currentCount.coerceIn(0, 10_000_000),
            "progressRatio" to progress.progressRatio.toDouble().coerceIn(0.0, 1000.0),
            "status" to safeStatus
        )
    }
}
