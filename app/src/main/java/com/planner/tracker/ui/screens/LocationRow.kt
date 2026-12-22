package com.planner.tracker.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import com.planner.tracker.util.LocationResult
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.planner.tracker.ui.theme.Accent
import java.util.Locale

// ─── 위치 행 Composable ────────────────────────────────────────────────────────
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
    val active = isGpsDefaultEnabled && !skipLocationOnce && locationState != null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                RoundedCornerShape(8.dp)
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (active || (isGpsDefaultEnabled && !skipLocationOnce)) Icons.Default.LocationOn else Icons.Default.LocationOff,
            contentDescription = "GPS 위치",
            tint = if (active) Color(0xFF4CAF50)
            else if (isGpsDefaultEnabled && !skipLocationOnce) Accent
            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = when {
                    !isGpsDefaultEnabled && locationState == null -> "GPS 기본 기록 꺼짐"
                    skipLocationOnce -> "이번 기록 위치 제외됨"
                    isGpsDefaultEnabled && !hasPermission -> "GPS 위치 권한 필요"
                    isFetchingLocation -> "📍 GPS 위치 확인 중..."
                    locationState != null -> "📍 ${locationState.locationName ?: String.format(Locale.US, "%.4f, %.4f", locationState.latitude, locationState.longitude)}"
                    else -> "📍 GPS 위치 대기 중"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (active || isFetchingLocation) 1f else 0.7f),
                maxLines = 1
            )
            Text(
                text = if (isGpsDefaultEnabled) "GPS 기본 기록 ON" else "수동 기록 모드",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (isGpsDefaultEnabled) {
            if (!hasPermission) {
                TextButton(
                    onClick = onFetchLocation,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text("권한", style = MaterialTheme.typography.labelSmall)
                }
            } else if (skipLocationOnce) {
                TextButton(
                    onClick = onUndoSkipOnce,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text("포함", style = MaterialTheme.typography.labelSmall)
                }
            } else {
                IconButton(
                    onClick = onFetchLocation,
                    enabled = !isFetchingLocation,
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "위치 새로고침", modifier = Modifier.size(16.dp))
                }
                if (locationState != null) {
                    IconButton(onClick = onSkipOnce, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "이번 기록 위치 제외", modifier = Modifier.size(16.dp))
                    }
                }
            }
        } else {
            if (locationState != null) {
                IconButton(onClick = onClearLocation, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "위치 지우기", modifier = Modifier.size(16.dp))
                }
            } else {
                TextButton(
                    onClick = onFetchLocation,
                    enabled = !isFetchingLocation,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text("추가", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        Spacer(modifier = Modifier.width(4.dp))
        Switch(
            checked = isGpsDefaultEnabled,
            onCheckedChange = onToggleGpsDefault
        )
    }
}
