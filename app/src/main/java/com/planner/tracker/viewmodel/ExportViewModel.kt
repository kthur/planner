package com.planner.tracker.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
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

    fun shareStatsCard(context: Context, dateText: String, totalMinutes: Int, streak: Int, topCategory: String?) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val width = 800
                val height = 1000
                val bitmap = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(bitmap)

                val bgPaint = android.graphics.Paint().apply {
                    color = android.graphics.Color.parseColor("#181825")
                    style = android.graphics.Paint.Style.FILL
                }
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

                val cardPaint = android.graphics.Paint().apply {
                    color = android.graphics.Color.parseColor("#252538")
                    style = android.graphics.Paint.Style.FILL
                    isAntiAlias = true
                }
                val rectF = android.graphics.RectF(50f, 60f, (width - 50).toFloat(), (height - 60).toFloat())
                canvas.drawRoundRect(rectF, 40f, 40f, cardPaint)

                val textPaint = android.graphics.Paint().apply {
                    isAntiAlias = true
                    color = android.graphics.Color.WHITE
                    textAlign = android.graphics.Paint.Align.CENTER
                }

                textPaint.textSize = 32f
                textPaint.color = android.graphics.Color.parseColor("#A6ADC8")
                canvas.drawText("PLANNER · 집중 기록", width / 2f, 150f, textPaint)

                textPaint.textSize = 42f
                textPaint.isFakeBoldText = true
                textPaint.color = android.graphics.Color.WHITE
                canvas.drawText(dateText, width / 2f, 230f, textPaint)

                val linePaint = android.graphics.Paint().apply {
                    color = android.graphics.Color.parseColor("#45475A")
                    strokeWidth = 3f
                }
                canvas.drawLine(120f, 280f, (width - 120).toFloat(), 280f, linePaint)

                val hours = totalMinutes / 60
                val mins = totalMinutes % 60
                val timeStr = if (hours > 0) "${hours}시간 ${mins}분" else "${mins}분"

                textPaint.textSize = 34f
                textPaint.isFakeBoldText = false
                textPaint.color = android.graphics.Color.parseColor("#BAC2DE")
                canvas.drawText("총 집중 시간", width / 2f, 380f, textPaint)

                textPaint.textSize = 68f
                textPaint.isFakeBoldText = true
                textPaint.color = android.graphics.Color.parseColor("#89B4FA")
                canvas.drawText(timeStr, width / 2f, 470f, textPaint)

                if (streak > 0) {
                    textPaint.textSize = 38f
                    textPaint.isFakeBoldText = true
                    textPaint.color = android.graphics.Color.parseColor("#FAB387")
                    canvas.drawText("🔥 ${streak}일 연속 기록 중!", width / 2f, 570f, textPaint)
                }

                if (!topCategory.isNullOrBlank()) {
                    textPaint.textSize = 34f
                    textPaint.isFakeBoldText = false
                    textPaint.color = android.graphics.Color.parseColor("#CDD6F4")
                    canvas.drawText("가장 많은 활동: $topCategory", width / 2f, 660f, textPaint)
                }

                textPaint.textSize = 28f
                textPaint.color = android.graphics.Color.parseColor("#585B70")
                textPaint.isFakeBoldText = false
                canvas.drawText("Planner 앱에서 기록됨", width / 2f, 850f, textPaint)

                val shareDir = File(context.cacheDir, "share").apply { if (!exists()) mkdirs() }
                val imageFile = File(shareDir, "planner_share_${System.currentTimeMillis()}.png")
                FileOutputStream(imageFile).use { out ->
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
                }

                val authority = "${context.packageName}.fileprovider"
                val contentUri = FileProvider.getUriForFile(context, authority, imageFile)

                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "image/png"
                    putExtra(Intent.EXTRA_STREAM, contentUri)
                    putExtra(Intent.EXTRA_TEXT, "오늘 $timeStr 동안 집중했어요! 🎯 #Planner #시간기록")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                val chooser = Intent.createChooser(shareIntent, "통계 카드 공유하기").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
            } catch (e: Exception) {
                e.printStackTrace()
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
                    val json = checkNotNull(getApplication<Application>().contentResolver.openInputStream(uri))
                        .bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val data = BackupCodec.decodeV3(json)
                    var addedEntries = 0
                    var skippedEntries = 0
                    var addedGoals = 0
                    var addedPlans = 0
                    var addedTemplates = 0
                    var addedReflections = 0

                    db.withTransaction {
                        // 1. Categories (upsert by primary key name)
                        if (data.categories.isNotEmpty()) {
                            db.categoryDao().upsertAll(data.categories)
                        }

                        // 2. Goals (remapping oldId -> newId)
                        val existingGoals = db.goalDao().allForBackup()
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
                                val newId = db.goalDao().upsert(g.copy(id = 0L))
                                goalIdMap[g.id] = newId
                                addedGoals++
                            }
                        }

                        // 3. Templates (skip identical existing template)
                        val existingTemplates = db.templateDao().allForBackup()
                        for (t in data.templates) {
                            val duplicate = existingTemplates.any {
                                it.name == t.name &&
                                    it.category == t.category &&
                                    it.note == t.note &&
                                    it.durationMinutes == t.durationMinutes
                            }
                            if (!duplicate) {
                                db.templateDao().insert(
                                    t.copy(
                                        id = 0L,
                                        goalId = t.goalId?.let { goalIdMap[it] }
                                    )
                                )
                                addedTemplates++
                            }
                        }

                        // 4. Entries (idempotent by syncId; patch planItemId in step 6)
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
                                skippedEntries++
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
                                if (e.planItemId != null) {
                                    insertedEntryPairs.add(newId to e.planItemId)
                                }
                                addedEntries++
                            }
                        }

                        // 5. PlanItems (remapping goalId and linkedEntryId)
                        val planItemIdMap = mutableMapOf<Long, Long>()
                        val existingPlans = db.planItemDao().allForBackup()
                        for (p in data.planItems) {
                            val dup = existingPlans.firstOrNull {
                                it.date == p.date &&
                                    it.category == p.category &&
                                    it.title == p.title &&
                                    it.plannedMinutes == p.plannedMinutes &&
                                    it.scheduledStartTime == p.scheduledStartTime
                            }
                            if (dup != null) {
                                planItemIdMap[p.id] = dup.id
                            } else {
                                val newId = db.planItemDao().insert(
                                    p.copy(
                                        id = 0L,
                                        goalId = p.goalId?.let { goalIdMap[it] },
                                        linkedEntryId = p.linkedEntryId?.let { entryIdMap[it] }
                                    )
                                )
                                planItemIdMap[p.id] = newId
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
                    buildString {
                        append("복원 완료 · 기록 +${addedEntries}")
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
