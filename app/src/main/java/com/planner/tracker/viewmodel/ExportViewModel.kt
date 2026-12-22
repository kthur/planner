package com.planner.tracker.viewmodel

import com.planner.tracker.data.CsvExport
import android.app.Application
import androidx.room.withTransaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.catch
import android.content.Context
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import android.net.Uri
import com.planner.tracker.data.AppDatabase
import kotlinx.coroutines.launch
import com.planner.tracker.data.BackupCodec

class ExportViewModel(application: Application) : AndroidViewModel(application) {
    private val db = AppDatabase.getInstance(application)

    fun shareStatsCard(context: Context, dateText: String, totalMinutes: Int, streak: Int, topCategory: String?) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val width = 800
                val height = 1000
                val bitmap = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(bitmap)

                // 배경 채우기
                val bgPaint = android.graphics.Paint().apply {
                    color = android.graphics.Color.parseColor("#181825")
                    style = android.graphics.Paint.Style.FILL
                }
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

                // 카드 영역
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

                // 앱 타이틀
                textPaint.textSize = 32f
                textPaint.color = android.graphics.Color.parseColor("#A6ADC8")
                canvas.drawText("PLANNER · 집중 기록", width / 2f, 150f, textPaint)

                // 날짜
                textPaint.textSize = 42f
                textPaint.isFakeBoldText = true
                textPaint.color = android.graphics.Color.WHITE
                canvas.drawText(dateText, width / 2f, 230f, textPaint)

                // 구분선
                val linePaint = android.graphics.Paint().apply {
                    color = android.graphics.Color.parseColor("#45475A")
                    strokeWidth = 3f
                }
                canvas.drawLine(120f, 280f, (width - 120).toFloat(), 280f, linePaint)

                // 총 시간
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

                // 스트릭
                if (streak > 0) {
                    textPaint.textSize = 38f
                    textPaint.isFakeBoldText = true
                    textPaint.color = android.graphics.Color.parseColor("#FAB387")
                    canvas.drawText("🔥 $streak 일 연속 기록 중!", width / 2f, 570f, textPaint)
                }

                // 주 활동 카테고리
                if (!topCategory.isNullOrBlank()) {
                    textPaint.textSize = 34f
                    textPaint.isFakeBoldText = false
                    textPaint.color = android.graphics.Color.parseColor("#CDD6F4")
                    canvas.drawText("가장 많은 활동: $topCategory", width / 2f, 660f, textPaint)
                }

                // 하단 워터마크
                textPaint.textSize = 28f
                textPaint.color = android.graphics.Color.parseColor("#585B70")
                textPaint.isFakeBoldText = false
                canvas.drawText("Planner 앱에서 기록됨", width / 2f, 850f, textPaint)

                // 파일 저장
                val shareDir = java.io.File(context.cacheDir, "share")
                if (!shareDir.exists()) shareDir.mkdirs()
                val imageFile = java.io.File(shareDir, "planner_share_${System.currentTimeMillis()}.png")
                java.io.FileOutputStream(imageFile).use { out ->
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
                }

                val authority = "${context.packageName}.fileprovider"
                val contentUri = androidx.core.content.FileProvider.getUriForFile(context, authority, imageFile)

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
                    stream.bufferedWriter().use { writer ->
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
                withContext(Dispatchers.IO) {
                    val (entries, goals) = db.withTransaction {
                        db.entryDao().allForBackup() to db.goalDao().allForBackup()
                    }
                    val json = BackupCodec.encode(entries, goals)
                    checkNotNull(getApplication<Application>().contentResolver.openOutputStream(uri, "wt"))
                        .bufferedWriter().use { it.write(json) }
                }
                onResult("JSON 내보내기 완료 (사진 파일 제외)")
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
                        .bufferedReader().use { it.readText() }
                    val (entries, goals) = BackupCodec.decode(json)
                    db.withTransaction {
                        for (keys in entries.map { it.syncId }.chunked(500)) {
                            require(db.entryDao().existing(keys) == 0) { "이미 복원된 기록입니다." }
                        }
                        db.entryDao().restore(entries)
                        db.goalDao().restore(goals)
                    }
                    "기록 ${entries.size}개, 목표 ${goals.size}개 복원 완료 (사진 파일 제외)"
                }
                onResult(summary)
            } catch (e: CancellationException) {
                throw e
            } catch (e: android.database.sqlite.SQLiteConstraintException) {
                onResult("기존 기록 또는 목표와 ID가 겹쳐 복원하지 않았습니다.")
            } catch (e: Exception) {
                onResult("복원 실패: ${e.message}")
            }
        }
    }

}
