package com.planner.tracker.ui.screens.map

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.Entry
import com.planner.tracker.domain.TimeUtils
import com.planner.tracker.ui.theme.PlannerRadius
import com.planner.tracker.ui.theme.PlannerTheme
import com.planner.tracker.ui.theme.categoryColorFromHex
import com.planner.tracker.ui.theme.tabular
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun PlaceInsightStrip(
    totalSeconds: Int,
    visitCount: Int,
    topCategory: String,
    modifier: Modifier = Modifier
) {
    val colors = PlannerTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        InsightMetricBox("총 시간", TimeUtils.formatDurationSeconds(totalSeconds), Modifier.weight(1f))
        InsightMetricBox("방문", "${visitCount}회", Modifier.weight(1f))
        InsightMetricBox("주 활동", topCategory, Modifier.weight(1f), color = colors.primary)
    }
}

@Composable
private fun InsightMetricBox(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    color: androidx.compose.ui.graphics.Color = PlannerTheme.colors.textPrimary
) {
    val colors = PlannerTheme.colors
    Surface(
        shape = RoundedCornerShape(PlannerRadius.innerItem),
        color = colors.cardElevated,
        border = BorderStroke(1.dp, colors.hairline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
            Text(
                value,
                style = MaterialTheme.typography.labelLarge.tabular(),
                fontWeight = FontWeight.Bold,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun GpsEntryListItem(
    entry: Entry,
    categoryInfo: CategoryEntity?,
    isSelected: Boolean,
    onClick: () -> Unit,
    onOpenExternalMap: () -> Unit,
    onStartRecord: (() -> Unit)?
) {
    val colors = PlannerTheme.colors
    val catColor = if (categoryInfo != null) categoryColorFromHex(categoryInfo.colorHex) else colors.primary
    val displayName = categoryInfo?.displayName ?: entry.category
    val dateFmt = remember { SimpleDateFormat("M/d (E) HH:mm", Locale.KOREAN) }
    val timeTs = if (entry.startTime > 0) entry.startTime else entry.date
    val valueText = when {
        entry.entryType == "COUNT" || (entry.entryType != "EVENT" && entry.count > 0 && entry.effectiveDurationSeconds == 0) -> "${entry.count}회"
        entry.entryType == "EVENT" -> "이벤트"
        else -> TimeUtils.formatDurationSeconds(entry.effectiveDurationSeconds)
    }
    val locationText = entry.locationName?.takeIf { it.isNotBlank() }
        ?: String.format(Locale.US, "%.4f, %.4f", entry.latitude ?: 0.0, entry.longitude ?: 0.0)
    val shape = RoundedCornerShape(PlannerRadius.innerItem)

    Surface(
        shape = shape,
        color = if (isSelected) colors.cardElevated else colors.card,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) catColor else colors.hairline),
        modifier = Modifier.fillMaxWidth().clip(shape).clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.width(3.5.dp).height(40.dp).clip(RoundedCornerShape(PlannerRadius.pill)).background(catColor))
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(displayName, color = colors.textPrimary, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(valueText, style = MaterialTheme.typography.labelMedium.tabular(), color = colors.primary, fontWeight = FontWeight.SemiBold)
                }
                Text(dateFmt.format(Date(timeTs)), style = MaterialTheme.typography.labelSmall.tabular(), color = colors.textSecondary)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = colors.success, modifier = Modifier.size(13.dp))
                    Text(locationText, style = MaterialTheme.typography.labelSmall, color = colors.success, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (onStartRecord != null) {
                IconButton(onClick = onStartRecord, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Add, contentDescription = "이 장소에서 기록 시작", tint = colors.primary, modifier = Modifier.size(20.dp))
                }
            }
            IconButton(onClick = onOpenExternalMap, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "외부 지도 앱", tint = colors.textSecondary, modifier = Modifier.size(18.dp))
            }
        }
    }
}
