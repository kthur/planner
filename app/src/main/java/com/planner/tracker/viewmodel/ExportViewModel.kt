package com.planner.tracker.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.withTransaction
import com.planner.tracker.PlannerApp
import com.planner.tracker.data.BackupCodec
import com.planner.tracker.data.BackupDataV3
import com.planner.tracker.data.CsvExport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class ExportViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as PlannerApp
    private val db = app.database

    companion object {
        private const val TAG = "ExportViewModel"
        private const val SHARE_CACHE_TTL_MS = 24 * 60 * 60 * 1000L
        private const val MAX_IMPORT_BYTES = 25L * 1024L * 1024L
    }

    fun shareStatsCard(
        @Suppress("UNUSED_PARAMETER") context: Context,
        dateText: String,
        totalMinutes: Int,
        streak: Int,
        topCategory: String?,
        onError: ((String) -> Unit)? = null
    ) {
        val appContext = getApplication<Application>().applicationContext
        viewModelScope.launch(Dispatchers.IO) {
            var bitmap: android.graphics.Bitmap? = null
            try {
                val width = 800
                val height = 1000
                bitmap = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(bitmap)

                val bgPaint = android.graphics.Paint().apply {
                    color = android.graphics.Color.parseColor("#101311")
                    style = android.graphics.Paint.Style.FILL
                }
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

                val cardPaint = android.graphics.Paint().apply {
                    color = android.graphics.Color.parseColor("#141715")
                    style = android.graphics.Paint.Style.FILL
                    isAntiAlias = true
                }
                val cardBorderPaint = android.graphics.Paint().apply {
                    color = android.graphics.Color.parseColor("#28302A")
                    style = android.graphics.Paint.Style.STROKE
                    strokeWidth = 3f
                    isAntiAlias = true
                }
                val rectF = android.graphics.RectF(50f, 60f, (width - 50).toFloat(), (height - 60).toFloat())
                canvas.drawRoundRect(rectF, 48f, 48f, cardPaint)
                canvas.drawRoundRect(rectF, 48f, 48f, cardBorderPaint)

                val textPaint = android.graphics.Paint().apply {
                    isAntiAlias = true
                    color = android.graphics.Color.parseColor("#F2F4F1")
                    textAlign = android.graphics.Paint.Align.CENTER
                }

                textPaint.textSize = 30f
                textPaint.color = android.graphics.Color.parseColor("#52B788")
                textPaint.isFakeBoldText = true
                canvas.drawText("PLANNER · 집중 리포트", width / 2f, 155f, textPaint)

                textPaint.textSize = 42f
                textPaint.isFakeBoldText = true
                textPaint.color = android.graphics.Color.parseColor("#F2F4F1")
                canvas.drawText(dateText, width / 2f, 232f, textPaint)

                val linePaint = android.graphics.Paint().apply {
                    color = android.graphics.Color.parseColor("#28302A")
                    strokeWidth = 3f
                }
                canvas.drawLine(120f, 286f, (width - 120).toFloat(), 286f, linePaint)

                val hours = totalMinutes / 60
                val mins = totalMinutes % 60
                val timeStr = if (hours > 0) "${hours}시간 ${mins}분" else "${mins}분"

                textPaint.textSize = 32f
                textPaint.isFakeBoldText = false
                textPaint.color = android.graphics.Color.parseColor("#9AA59C")
                canvas.drawText("총 집중 시간", width / 2f, 390f, textPaint)

                textPaint.textSize = 74f
                textPaint.isFakeBoldText = true
                textPaint.color = android.graphics.Color.parseColor("#52B788")
                canvas.drawText(timeStr, width / 2f, 482f, textPaint)

                if (streak > 0) {
                    textPaint.textSize = 36f
                    textPaint.isFakeBoldText = true
                    textPaint.color = android.graphics.Color.parseColor("#FBBF24")
                    canvas.drawText("${streak}일 연속 기록 중", width / 2f, 580f, textPaint)
                }

                if (!topCategory.isNullOrBlank()) {
                    textPaint.textSize = 34f
                    textPaint.isFakeBoldText = false
                    textPaint.color = android.graphics.Color.parseColor("#F2F4F1")
                    canvas.drawText("가장 많은 활동: $topCategory", width / 2f, 668f, textPaint)
                }

                textPaint.textSize = 26f
                textPaint.color = android.graphics.Color.parseColor("#9AA59C")
                textPaint.isFakeBoldText = false
                canvas.drawText("Planner 앱에서 기록됨", width / 2f, 855f, textPaint)

                val shareDir = File(appContext.cacheDir, "share").apply { if (!exists()) mkdirs() }
                // Cleanup stale shared images older than 24h
                val cutoff = System.currentTimeMillis() - SHARE_CACHE_TTL_MS
                shareDir.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }
                val imageFile = File(shareDir, "planner_share_${System.currentTimeMillis()}.png")
                FileOutputStream(imageFile).use { out ->
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
                }

                val authority = "${appContext.packageName}.fileprovider"
                val contentUri = FileProvider.getUriForFile(appContext, authority, imageFile)

                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, contentUri)
                    putExtra(Intent.EXTRA_TEXT, "$dateText · $timeStr 동안 집중했어요! 🎯 #Planner #시간기록")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(shareIntent, "통계 카드 공유하기").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                withContext(Dispatchers.Main) {
                    appContext.startActivity(chooser)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed sharing stats card", e)
                withContext(Dispatchers.Main) {
                    onError?.invoke("공유 카드 생성 실패: ${e.message}")
                }
            } finally {
                bitmap?.recycle()
            }
        }
    }

    fun exportDataAsCsv(uri: Uri, onResult: (String) -> Unit) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val stream = checkNotNull(getApplication<Application>().contentResolver.openOutputStream(uri, "wt"))
                    stream.bufferedWriter(Charsets.UTF_8).use { writer ->
                        writer.write('\uFEFF'.code)
                        CsvExport.write(db.entryDao().allForBackup(), writer)
                    }
                }
                onResult("CSV 내보내기 완료")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onResult("내보내기 실패: ${e.message}")
            }
        }
    }

    fun exportDataAsJson(uri: Uri, onResult: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val counts = withContext(Dispatchers.IO) {
                    val data = db.withTransaction {
                        BackupDataV3(
                            categories = db.categoryDao().getAllOnce(),
                            goals = db.goalDao().allForBackup(),
                            templates = db.templateDao().allForBackup(),
                            entries = db.entryDao().allForBackup(),
                            planItems = db.planItemDao().allForBackup(),
                            reflections = db.reflectionDao().allForBackup()
                        )
                    }
                    val json = BackupCodec.encodeV3(data)
                    checkNotNull(getApplication<Application>().contentResolver.openOutputStream(uri, "wt"))
                        .bufferedWriter(Charsets.UTF_8).use { it.write(json) }
                    Triple(data.entries.size, data.goals.size, data.planItems.size)
                }
                onResult("JSON v3 백업 완료 (기록 ${counts.first}, 목표 ${counts.second}, 계획 ${counts.third} · 사진 파일 제외)")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onResult("내보내기 실패: ${e.message}")
            }
        }
    }

    fun importDataFromJson(uri: Uri, onResult: (String) -> Unit) {
        viewModelScope.launch {
            try {
                val summary = withContext(Dispatchers.IO) {
                    val resolver = getApplication<Application>().contentResolver
                    val json = checkNotNull(resolver.openInputStream(uri))
                        .bufferedReader(Charsets.UTF_8).use { reader ->
                            val sb = StringBuilder()
                            val buf = CharArray(8192)
                            var total = 0L
                            while (true) {
                                val read = reader.read(buf)
                                if (read == -1) break
                                total += read
                                require(total <= MAX_IMPORT_BYTES) { "백업 파일이 너무 큽니다 (최대 25MB)" }
                                sb.append(buf, 0, read)
                            }
                            sb.toString()
                        }
                    val data = BackupCodec.decodeV3(json)
                    var addedEntries = 0
                    var updatedEntries = 0
                    var skippedEntries = 0
                    var addedGoals = 0
                    var addedPlans = 0
                    var addedTemplates = 0
                    var addedReflections = 0

                    db.withTransaction {
                        // 1. Categories (preserve existing isDefault flag on merge)
                        if (data.categories.isNotEmpty()) {
                            val existingCatMap = db.categoryDao().getAllOnce().associateBy { it.name }
                            val mergedCats = data.categories.map { incoming ->
                                val existing = existingCatMap[incoming.name]
                                if (existing != null) incoming.copy(isDefault = existing.isDefault) else incoming
                            }
                            db.categoryDao().upsertAll(mergedCats)
                        }

                        // 2. Goals (remapping oldId -> newId)
                        val existingGoals = db.goalDao().allForBackup().toMutableList()
                        val goalIdMap = mutableMapOf<Long, Long>()
                        for (g in data.goals) {
                            val match = existingGoals.firstOrNull {
                                it.yearMonth == g.yearMonth &&
                                    it.category == g.category &&
                                    it.periodType == g.periodType &&
                                    it.periodKey == g.periodKey &&
                                    it.displayTitle == g.displayTitle &&
                                    it.targetMinutes == g.targetMinutes &&
                                    it.targetCount == g.targetCount
                            }
                            if (match != null) {
                                goalIdMap[g.id] = match.id
                            } else {
                                val inserted = g.copy(id = 0L)
                                val newId = db.goalDao().upsert(inserted)
                                goalIdMap[g.id] = newId
                                existingGoals.add(inserted.copy(id = newId))
                                addedGoals++
                            }
                        }

                        // 3. Templates (skip identical existing template)
                        val existingTemplates = db.templateDao().allForBackup().toMutableList()
                        for (t in data.templates) {
                            val duplicate = existingTemplates.any {
                                it.name == t.name &&
                                    it.category == t.category &&
                                    it.note == t.note &&
                                    it.durationMinutes == t.durationMinutes &&
                                    it.entryType == t.entryType &&
                                    it.defaultCount == t.defaultCount
                            }
                            if (!duplicate) {
                                val inserted = t.copy(
                                    id = 0L,
                                    goalId = t.goalId?.let { goalIdMap[it] }
                                )
                                val newId = db.templateDao().insert(inserted)
                                existingTemplates.add(inserted.copy(id = newId))
                                addedTemplates++
                            }
                        }

                        // 4. Entries (idempotent by syncId with updatedAt LWW)
                        val existingSyncMap = mutableMapOf<String, Long>()
                        for (chunk in data.entries.map { it.syncId }.chunked(500)) {
                            db.entryDao().existingSyncIds(chunk).forEach { pair ->
                                existingSyncMap[pair.syncId] = pair.id
                            }
                        }
                        val entryIdMap = mutableMapOf<Long, Long>()
                        val insertedEntryPairs = mutableListOf<Pair<Long, Long>>() // (newEntryId, oldPlanItemId)
                        for (e in data.entries) {
                            val existingId = existingSyncMap[e.syncId]
                            if (existingId != null) {
                                entryIdMap[e.id] = existingId
                                val current = db.entryDao().getEntryById(existingId)
                                if (current != null && e.updatedAt > current.updatedAt) {
                                    db.entryDao().update(
                                        e.copy(
                                            id = existingId,
                                            goalId = e.goalId?.let { goalIdMap[it] } ?: current.goalId,
                                            planItemId = current.planItemId,
                                            photoUrl = e.photoUrl ?: current.photoUrl,
                                            isSynced = false
                                        )
                                    )
                                    updatedEntries++
                                } else {
                                    skippedEntries++
                                }
                            } else {
                                val newId = db.entryDao().insert(
                                    e.copy(
                                        id = 0L,
                                        goalId = e.goalId?.let { goalIdMap[it] },
                                        planItemId = null,
                                        isSynced = false
                                    )
                                )
                                entryIdMap[e.id] = newId
                                existingSyncMap[e.syncId] = newId
                                if (e.planItemId != null) {
                                    insertedEntryPairs.add(newId to e.planItemId)
                                }
                                addedEntries++
                            }
                        }

                        // 5. PlanItems (remapping goalId and linkedEntryId)
                        val planItemIdMap = mutableMapOf<Long, Long>()
                        val existingPlans = db.planItemDao().allForBackup().toMutableList()
                        for (p in data.planItems) {
                            val dup = existingPlans.firstOrNull {
                                it.date == p.date &&
                                    it.category == p.category &&
                                    it.title == p.title &&
                                    it.plannedMinutes == p.plannedMinutes &&
                                    it.plannedCount == p.plannedCount &&
                                    it.scheduledStartTime == p.scheduledStartTime
                            }
                            if (dup != null) {
                                planItemIdMap[p.id] = dup.id
                            } else {
                                val inserted = p.copy(
                                    id = 0L,
                                    goalId = p.goalId?.let { goalIdMap[it] },
                                    linkedEntryId = p.linkedEntryId?.let { entryIdMap[it] }
                                )
                                val newId = db.planItemDao().insert(inserted)
                                planItemIdMap[p.id] = newId
                                existingPlans.add(inserted.copy(id = newId))
                                addedPlans++
                            }
                        }

                        // 6. Patch planItemId back onto newly inserted entries
                        for ((newEntryId, oldPlanId) in insertedEntryPairs) {
                            val newPlanId = planItemIdMap[oldPlanId] ?: continue
                            val entry = db.entryDao().getEntryById(newEntryId) ?: continue
                            db.entryDao().update(entry.copy(planItemId = newPlanId))
                        }

                        // 7. Reflections (merge by unique periodType+periodKey)
                        for (r in data.reflections) {
                            val existing = db.reflectionDao().getByPeriodOnce(r.periodType, r.periodKey)
                            if (existing == null) {
                                db.reflectionDao().upsert(r.copy(id = 0L))
                                addedReflections++
                            } else if (r.updatedAt > existing.updatedAt) {
                                db.reflectionDao().upsert(r.copy(id = existing.id))
                                addedReflections++
                            }
                        }
                    }

                    app.container.syncManager.refreshWidgets()
                    if (addedEntries > 0 || updatedEntries > 0) {
                        app.container.syncManager.enqueueCloudSync()
                    }
                    buildString {
                        append("복원 완료 · 기록 +${addedEntries}")
                        if (updatedEntries > 0) append(" (갱신 ${updatedEntries})")
                        if (skippedEntries > 0) append(" (중복 ${skippedEntries} 제외)")
                        append(", 목표 +${addedGoals}")
                        if (addedPlans > 0) append(", 계획 +${addedPlans}")
                        if (addedTemplates > 0) append(", 템플릿 +${addedTemplates}")
                        if (addedReflections > 0) append(", 회고 +${addedReflections}")
                    }
                }
                onResult(summary)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                onResult("복원 실패: ${e.message}")
            }
        }
    }
}
