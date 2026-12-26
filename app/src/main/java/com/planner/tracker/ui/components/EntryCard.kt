package com.planner.tracker.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.Entry
import com.planner.tracker.domain.TimeUtils
import com.planner.tracker.ui.theme.Accent
import com.planner.tracker.ui.theme.categoryColorFromHex
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun EntryCard(
    entry: Entry,
    categoryInfo: Map<String, CategoryEntity>,
    onIncrement: (() -> Unit)? = null,
    onDecrement: (() -> Unit)? = null,
    isSelected: Boolean = false,
    isSpillover: Boolean = false,
    goalTitle: String? = null,
    onToggleSelect: (() -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onLocationClick: ((Entry) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val cat = categoryInfo[entry.category]
    val displayName = cat?.displayName ?: entry.category
    val color = if (cat != null) categoryColorFromHex(cat.colorHex) else Accent
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val isCount = entry.entryType == "COUNT" || (entry.entryType != "EVENT" && entry.count > 0 && entry.effectiveDurationSeconds == 0)
    val isEvent = entry.entryType == "EVENT"

    val typeLabel = when {
        isCount -> "#"
        isEvent -> "📍"
        else -> "⏱"
    }
    val typeBg = when {
        isCount -> color.copy(alpha = 0.08f)
        isEvent -> Color(0xFFFFF3E0).copy(alpha = 0.15f)
        else -> color.copy(alpha = 0.05f)
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .let { if (onToggleSelect != null) it.clickable { onToggleSelect() } else it },
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) color.copy(alpha = 0.15f)
            else if (isCount) color.copy(alpha = 0.06f)
            else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(40.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
            Spacer(modifier = Modifier.width(8.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(typeBg)
                            .padding(horizontal = 4.dp, vertical = 1.dp)
                    ) {
                        Text(text = typeLabel, fontSize = 10.sp, color = color, fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = displayName, color = color, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    if (isSpillover) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFF9C27B0).copy(alpha = 0.18f))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text("전날 이어짐", fontSize = 10.sp, color = Color(0xFFCE93D8))
                        }
                    }
                    if (!goalTitle.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "🎯 $goalTitle",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1
                        )
                    }
                }
                if (isEvent && entry.startTime > 0L) {
                    Text(
                        text = timeFormat.format(Date(entry.startTime)),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 11.sp
                    )
                } else if (entry.startTime > 0 && entry.endTime > 0) {
                    val crossed = !TimeUtils.isSameDay(entry.startTime, entry.endTime)
                    val endSuffix = if (crossed) " (+1일)" else ""
                    Text(
                        text = "${timeFormat.format(Date(entry.startTime))} - ${timeFormat.format(Date(entry.endTime))}$endSuffix",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 11.sp
                    )
                }
                if (entry.note.isNotBlank()) {
                    Text(
                        text = entry.note,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                        fontSize = 12.sp,
                        maxLines = if (isSelected) 4 else 1
                    )
                }
                val hasGps = entry.latitude != null && entry.longitude != null
                val locationDisplay = entry.locationName?.takeIf { it.isNotBlank() }
                    ?: if (hasGps) String.format(Locale.US, "%.4f, %.4f", entry.latitude, entry.longitude) else null
                if (locationDisplay != null) {
                    val context = LocalContext.current
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable {
                                if (hasGps && onLocationClick != null) {
                                    onLocationClick(entry)
                                } else {
                                    val uriStr = if (hasGps) {
                                        "geo:${entry.latitude},${entry.longitude}?q=${entry.latitude},${entry.longitude}(${Uri.encode(locationDisplay)})"
                                    } else {
                                        "geo:0,0?q=${Uri.encode(locationDisplay)}"
                                    }
                                    try {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uriStr)))
                                    } catch (_: Exception) {
                                        Toast.makeText(context, "지도 앱을 열 수 없습니다", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                            .padding(vertical = 2.dp)
                    ) {
                        Icon(Icons.Default.LocationOn, contentDescription = "지도에서 보기", tint = Color(0xFF4CAF50), modifier = Modifier.size(12.dp))
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(text = locationDisplay, color = Color(0xFF4CAF50), style = MaterialTheme.typography.bodySmall, fontSize = 11.sp, maxLines = 1)
                    }
                }
                if (isSelected && (onEdit != null || onDelete != null)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onEdit != null) {
                            TextButton(
                                onClick = onEdit,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp), tint = Accent)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("수정", fontSize = 12.sp, color = Accent)
                            }
                        }
                        if (onDelete != null) {
                            TextButton(
                                onClick = onDelete,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.error)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("삭제", fontSize = 12.sp, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                if (isSelected && !entry.photoUri.isNullOrEmpty()) {
                    val context = LocalContext.current
                    val photoFile = remember(entry.photoUri) {
                        File(File(context.filesDir, "photos"), entry.photoUri)
                    }
                    if (photoFile.exists()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        AsyncImage(
                            model = photoFile,
                            contentDescription = "첨부 사진",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .clip(RoundedCornerShape(8.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(4.dp))

            if (!isSelected && !entry.photoUri.isNullOrEmpty()) {
                val context = LocalContext.current
                val photoFile = remember(entry.photoUri) {
                    File(File(context.filesDir, "photos"), entry.photoUri)
                }
                if (photoFile.exists()) {
                    AsyncImage(
                        model = photoFile,
                        contentDescription = "첨부 사진",
                        modifier = Modifier
                            .padding(end = 6.dp)
                            .size(38.dp)
                            .clip(RoundedCornerShape(6.dp)),
                        contentScale = ContentScale.Crop
                    )
                }
            }

            if (isCount) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onDecrement != null) {
                        IconButton(onClick = onDecrement, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Remove, contentDescription = "감소", tint = color, modifier = Modifier.size(16.dp))
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(color.copy(alpha = 0.12f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(text = "${entry.count}회", color = color, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    if (onIncrement != null) {
                        IconButton(onClick = onIncrement, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Add, contentDescription = "증가", tint = color, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            } else if (isEvent) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Accent.copy(alpha = 0.14f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(text = "체크", color = Accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            } else {
                val sec = entry.effectiveDurationSeconds
                val label = TimeUtils.formatDurationSeconds(sec)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(color.copy(alpha = 0.10f))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = label,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}
