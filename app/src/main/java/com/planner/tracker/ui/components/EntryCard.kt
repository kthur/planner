package com.planner.tracker.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Numbers
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.Entry
import com.planner.tracker.domain.TimeUtils
import com.planner.tracker.ui.components.design.StatusBadge
import com.planner.tracker.ui.theme.PlannerMotion
import com.planner.tracker.ui.theme.PlannerRadius
import com.planner.tracker.ui.theme.PlannerTheme
import com.planner.tracker.ui.theme.categoryColorFromHex
import com.planner.tracker.ui.theme.tabular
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
    val colors = PlannerTheme.colors
    val haptic = LocalHapticFeedback.current
    val cat = categoryInfo[entry.category]
    val displayName = cat?.displayName ?: entry.category
    val catColor = if (cat != null) categoryColorFromHex(cat.colorHex) else colors.primary
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val isCount = entry.entryType == "COUNT" || (entry.entryType != "EVENT" && entry.count > 0 && entry.effectiveDurationSeconds == 0)
    val isEvent = entry.entryType == "EVENT"
    var showFullPhoto by remember { mutableStateOf(false) }

    val typeIcon = when {
        isCount -> Icons.Rounded.Tag
        isEvent -> Icons.Rounded.LocationOn
        else -> Icons.Rounded.Schedule
    }

    val shape = RoundedCornerShape(PlannerRadius.card)
    val borderColor = if (isSelected) catColor.copy(alpha = 0.7f) else colors.hairline
    val bgColor = if (isSelected) colors.cardElevated else colors.card

    if (showFullPhoto && !entry.photoUri.isNullOrEmpty()) {
        val context = LocalContext.current
        val photoFile = remember(entry.photoUri) { File(File(context.filesDir, "photos"), entry.photoUri) }
        if (photoFile.exists()) {
            Dialog(
                onDismissRequest = { showFullPhoto = false },
                properties = DialogProperties(usePlatformDefaultWidth = false)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.scrim.copy(alpha = 0.94f))
                        .clickable { showFullPhoto = false }
                ) {
                    AsyncImage(
                        model = photoFile,
                        contentDescription = "첨부 사진 전체 보기",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding(16.dp)
                    )
                    IconButton(
                        onClick = { showFullPhoto = false },
                        modifier = Modifier.align(Alignment.TopEnd).padding(16.dp).size(48.dp)
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "닫기", tint = colors.white)
                    }
                }
            }
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = PlannerMotion.gentleSpring())
            .clip(shape)
            .let { if (onToggleSelect != null) it.clickable { onToggleSelect() } else it },
        shape = shape,
        color = bgColor,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Sleek left category accent bar
                Box(
                    modifier = Modifier
                        .width(3.5.dp)
                        .height(38.dp)
                        .clip(RoundedCornerShape(PlannerRadius.pill))
                        .background(catColor)
                )
                Spacer(modifier = Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = typeIcon,
                            contentDescription = null,
                            tint = catColor,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = displayName,
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isSpillover) {
                            StatusBadge(label = "전날 이어짐", tint = colors.spillover)
                        }
                    }

                    val timeLine = when {
                        isEvent && entry.startTime > 0L -> timeFormat.format(Date(entry.startTime))
                        entry.startTime > 0L && entry.endTime > 0L -> {
                            val crossed = !TimeUtils.isSameDay(entry.startTime, entry.endTime)
                            val suffix = if (crossed) " (+1일)" else ""
                            "${timeFormat.format(Date(entry.startTime))} – ${timeFormat.format(Date(entry.endTime))}$suffix"
                        }
                        else -> null
                    }
                    if (timeLine != null) {
                        Text(
                            text = timeLine,
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.bodySmall.tabular(),
                            maxLines = 1
                        )
                    }

                    if (!goalTitle.isNullOrBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Flag,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = goalTitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (entry.note.isNotBlank()) {
                        Text(
                            text = entry.note,
                            color = colors.textSecondary,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = if (isSelected) 6 else 1,
                            overflow = TextOverflow.Ellipsis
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
                                .clip(RoundedCornerShape(6.dp))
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
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = "지도에서 보기",
                                tint = colors.success,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = locationDisplay,
                                color = colors.success,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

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
                                .padding(end = 8.dp)
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showFullPhoto = true },
                            contentScale = ContentScale.Crop
                        )
                    }
                }

                if (isCount) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onDecrement != null) {
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onDecrement()
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Rounded.Remove, contentDescription = "횟수 감소", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(PlannerRadius.badge))
                                .background(colors.cardElevated)
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "${entry.count}회",
                                color = colors.textPrimary,
                                style = MaterialTheme.typography.labelLarge.tabular(),
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (onIncrement != null) {
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onIncrement()
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "횟수 증가", tint = colors.primary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                } else if (isEvent) {
                    StatusBadge(
                        label = "체크",
                        tint = colors.primary,
                        icon = Icons.Rounded.Numbers
                    )
                } else {
                    val label = TimeUtils.formatDurationSeconds(entry.effectiveDurationSeconds)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(PlannerRadius.badge))
                            .background(colors.cardElevated)
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = label,
                            color = colors.textPrimary,
                            style = MaterialTheme.typography.labelLarge.tabular(),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            if (isSelected && !entry.photoUri.isNullOrEmpty()) {
                val context = LocalContext.current
                val photoFile = remember(entry.photoUri) {
                    File(File(context.filesDir, "photos"), entry.photoUri)
                }
                if (photoFile.exists()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    AsyncImage(
                        model = photoFile,
                        contentDescription = "첨부 사진 확대 보기",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(168.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showFullPhoto = true },
                        contentScale = ContentScale.Crop
                    )
                }
            }

            if (isSelected && (onEdit != null || onDelete != null)) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onEdit != null) {
                        TextButton(
                            onClick = onEdit,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.primary)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("수정", style = MaterialTheme.typography.labelMedium, color = colors.primary)
                        }
                    }
                    if (onDelete != null) {
                        TextButton(
                            onClick = onDelete,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp), tint = colors.danger)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("삭제", style = MaterialTheme.typography.labelMedium, color = colors.danger)
                        }
                    }
                }
            }
        }
    }
}
