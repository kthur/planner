package com.planner.tracker.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocationOff
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.planner.tracker.ui.theme.PlannerRadius
import com.planner.tracker.ui.theme.PlannerTheme
import com.planner.tracker.util.LocationResult
import java.util.Locale

@Composable
internal fun LocationRow(
    isGpsDefaultEnabled: Boolean,
    hasPermission: Boolean,
    skipLocationOnce: Boolean,
    locationState: LocationResult?,
    isFetchingLocation: Boolean,
    onToggleGpsDefault: (Boolean) -> Unit,
    onFetchLocation: () -> Unit,
    onSkipOnce: () -> Unit,
    onUndoSkipOnce: () -> Unit,
    onClearLocation: () -> Unit
) {
    val colors = PlannerTheme.colors
    val active = isGpsDefaultEnabled && !skipLocationOnce && locationState != null
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(PlannerRadius.innerItem),
        color = colors.cardElevated,
        border = BorderStroke(1.dp, colors.hairline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (active || (isGpsDefaultEnabled && !skipLocationOnce)) Icons.Rounded.LocationOn else Icons.Rounded.LocationOff,
                contentDescription = "GPS 위치",
                tint = when {
                    active -> colors.success
                    isGpsDefaultEnabled && !skipLocationOnce -> colors.primary
                    else -> colors.textSecondary
                },
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when {
                        !isGpsDefaultEnabled && locationState == null -> "GPS 기본 기록 꺼짐"
                        skipLocationOnce -> "이번 기록 위치 제외됨"
                        isGpsDefaultEnabled && !hasPermission -> "GPS 위치 권한 필요"
                        isFetchingLocation -> "GPS 위치 확인 중..."
                        locationState != null -> locationState.locationName ?: String.format(Locale.US, "%.4f, %.4f", locationState.latitude, locationState.longitude)
                        else -> "GPS 위치 대기 중"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (active || isFetchingLocation) colors.textPrimary else colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isGpsDefaultEnabled) "위치 자동 첨부 ON" else "수동 기록 모드",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
            }
            if (isGpsDefaultEnabled) {
                when {
                    !hasPermission -> TextButton(onClick = onFetchLocation, contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Text("권한", style = MaterialTheme.typography.labelSmall, color = colors.primary)
                    }
                    skipLocationOnce -> TextButton(onClick = onUndoSkipOnce, contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Text("포함", style = MaterialTheme.typography.labelSmall, color = colors.primary)
                    }
                    else -> {
                        IconButton(onClick = onFetchLocation, enabled = !isFetchingLocation, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "위치 새로고침", modifier = Modifier.size(18.dp))
                        }
                        if (locationState != null) {
                            IconButton(onClick = onSkipOnce, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "이번 기록 위치 제외", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            } else {
                if (locationState != null) {
                    IconButton(onClick = onClearLocation, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "위치 지우기", modifier = Modifier.size(18.dp))
                    }
                } else {
                    TextButton(onClick = onFetchLocation, enabled = !isFetchingLocation, contentPadding = PaddingValues(horizontal = 8.dp)) {
                        Text("추가", style = MaterialTheme.typography.labelSmall, color = colors.primary)
                    }
                }
            }
            Switch(
                checked = isGpsDefaultEnabled,
                onCheckedChange = onToggleGpsDefault
            )
        }
    }
}
