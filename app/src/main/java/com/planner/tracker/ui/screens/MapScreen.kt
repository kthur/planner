package com.planner.tracker.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import coil.compose.AsyncImage
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.Entry
import com.planner.tracker.data.Repository
import com.planner.tracker.ui.theme.Accent
import com.planner.tracker.ui.theme.categoryColorFromHex
import com.planner.tracker.util.LocationResult
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

private enum class MapPeriodFilter(val label: String) {
    ALL("전체"),
    DAY("선택일"),
    WEEK("이번 주"),
    MONTH("이번 달")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    gpsEntries: List<Entry>,
    categories: List<CategoryEntity>,
    selectedDate: Long,
    currentYear: Int,
    currentMonth: Int,
    locationState: LocationResult?,
    onFetchLocation: () -> Unit,
    focusedEntryId: Long? = null,
    onConsumeFocusedEntry: () -> Unit = {},
    onStartRecordAtLocation: ((Double, Double, String?) -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val categoryMap = remember(categories) { categories.associateBy { it.name } }

    var periodFilter by remember { mutableStateOf(MapPeriodFilter.ALL) }
    var selectedCategoryFilter by remember { mutableStateOf<String?>(null) }
    var selectedLocationFilter by remember { mutableStateOf<String?>(null) }
    var selectedEntryId by remember { mutableStateOf<Long?>(null) }
    var cameraTrigger by remember { mutableIntStateOf(0) }

    // osmdroid 초기화 (외부 저장소 권한 없이 앱 캐시 사용)
    remember(context) {
        val osmdroidBase = File(context.cacheDir, "osmdroid")
        val osmdroidTiles = File(osmdroidBase, "tiles")
        if (!osmdroidTiles.exists()) osmdroidTiles.mkdirs()
        Configuration.getInstance().apply {
            userAgentValue = context.packageName
            osmdroidBasePath = osmdroidBase
            osmdroidTileCache = osmdroidTiles
        }
        true
    }

    val locationSummaries = remember(gpsEntries, periodFilter, selectedCategoryFilter, selectedDate, currentYear, currentMonth) {
        val timeRange = when (periodFilter) {
            MapPeriodFilter.ALL -> null
            MapPeriodFilter.DAY -> Repository.getDayRange(selectedDate)
            MapPeriodFilter.WEEK -> Repository.getWeekRange(selectedDate)
            MapPeriodFilter.MONTH -> Repository.getMonthRange(currentYear, currentMonth)
        }
        gpsEntries
            .filter { entry ->
                val inTimeRange = if (timeRange == null) true else entry.date in timeRange.first..timeRange.second
                val inCategory = selectedCategoryFilter == null || entry.category == selectedCategoryFilter
                inTimeRange && inCategory && entry.latitude != null && entry.longitude != null && !entry.locationName.isNullOrBlank()
            }
            .groupBy { it.locationName!! }
            .map { (loc, list) -> Triple(loc, list.size, list.sumOf { it.minutes }) }
            .sortedByDescending { it.second }
    }

    val filteredEntries = remember(gpsEntries, periodFilter, selectedCategoryFilter, selectedLocationFilter, selectedDate, currentYear, currentMonth) {
        val timeRange = when (periodFilter) {
            MapPeriodFilter.ALL -> null
            MapPeriodFilter.DAY -> Repository.getDayRange(selectedDate)
            MapPeriodFilter.WEEK -> Repository.getWeekRange(selectedDate)
            MapPeriodFilter.MONTH -> Repository.getMonthRange(currentYear, currentMonth)
        }
        gpsEntries.filter { entry ->
            val inTimeRange = if (timeRange == null) true else entry.date in timeRange.first..timeRange.second
            val inCategory = selectedCategoryFilter == null || entry.category == selectedCategoryFilter
            val inLocation = selectedLocationFilter == null || entry.locationName == selectedLocationFilter
            inTimeRange && inCategory && inLocation && entry.latitude != null && entry.longitude != null
        }
    }

    val availableCategories = remember(gpsEntries, categoryMap) {
        gpsEntries.map { it.category }.distinct().mapNotNull { catName ->
            catName to (categoryMap[catName]?.displayName ?: catName)
        }
    }

    // 다른 탭(통계 등)에서 특정 GPS 기록을 눌러 이동한 경우
    LaunchedEffect(focusedEntryId, gpsEntries) {
        if (focusedEntryId != null && gpsEntries.isNotEmpty()) {
            val target = gpsEntries.find { it.id == focusedEntryId }
            if (target != null) {
                periodFilter = MapPeriodFilter.ALL
                selectedCategoryFilter = null
                selectedEntryId = target.id
            }
            onConsumeFocusedEntry()
        }
    }

    // 필터 변경 시 선택 항목 유지 여부 확인
    LaunchedEffect(filteredEntries) {
        if (selectedEntryId != null && filteredEntries.none { it.id == selectedEntryId }) {
            selectedEntryId = null
        }
    }

    val mapView = remember {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(14.0)
            controller.setCenter(
                locationState?.let { GeoPoint(it.latitude, it.longitude) }
                    ?: GeoPoint(37.5665, 126.9780)
            )
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }

    // 마커 갱신 및 선택 상태 반영
    LaunchedEffect(filteredEntries, selectedEntryId, locationState, categoryMap) {
        mapView.overlays.clear()

        // 현재 위치 마커 (파란 점)
        if (locationState != null) {
            val currentMarker = Marker(mapView).apply {
                position = GeoPoint(locationState.latitude, locationState.longitude)
                title = "현재 위치"
                snippet = locationState.locationName ?: String.format(
                    Locale.US, "%.4f, %.4f", locationState.latitude, locationState.longitude
                )
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                icon = createCurrentLocationDrawable(context)
            }
            mapView.overlays.add(currentMarker)
        }

        val timeFmt = SimpleDateFormat("M/d HH:mm", Locale.KOREAN)
        val coordCountMap = mutableMapOf<String, Int>()

        filteredEntries.forEach { entry ->
            val rawLat = entry.latitude ?: return@forEach
            val rawLng = entry.longitude ?: return@forEach
            val coordKey = String.format(Locale.US, "%.5f,%.5f", rawLat, rawLng)
            val dupIdx = coordCountMap.getOrDefault(coordKey, 0)
            coordCountMap[coordKey] = dupIdx + 1

            // 동일 좌표에 여러 기록이 겹칠 때 살짝 분산
            val (lat, lng) = if (dupIdx == 0) {
                rawLat to rawLng
            } else {
                val angle = dupIdx * (2.0 * Math.PI / 6.0)
                val offset = 0.00012 * ((dupIdx - 1) / 6 + 1)
                (rawLat + offset * cos(angle)) to (rawLng + offset * sin(angle))
            }

            val catInfo = categoryMap[entry.category]
            val pinColor = if (catInfo != null) categoryColorFromHex(catInfo.colorHex) else Accent
            val displayName = catInfo?.displayName ?: entry.category
            val isSelected = entry.id == selectedEntryId

            val timeTs = if (entry.startTime > 0) entry.startTime else entry.date
            val valueLabel = when {
                entry.count > 0 || entry.entryType == "COUNT" -> "${entry.count}회"
                entry.entryType == "EVENT" -> "이벤트"
                else -> "${entry.minutes}분"
            }

            val marker = Marker(mapView).apply {
                position = GeoPoint(lat, lng)
                title = "$displayName ($valueLabel)"
                snippet = buildString {
                    append(timeFmt.format(Date(timeTs)))
                    val loc = entry.locationName?.takeIf { it.isNotBlank() }
                    if (loc != null) append(" · $loc")
                    if (entry.note.isNotBlank()) append("\n${entry.note}")
                }
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                icon = createPinDrawable(context, pinColor.toArgb(), isSelected)
                setOnMarkerClickListener { clickedMarker, _ ->
                    selectedEntryId = entry.id
                    clickedMarker.showInfoWindow()
                    mapView.controller.animateTo(clickedMarker.position)
                    true
                }
            }
            mapView.overlays.add(marker)
            if (isSelected) {
                marker.showInfoWindow()
            }
        }
        mapView.invalidate()
    }

    // 선택된 마커로 이동 또는 전체 마커 뷰 맞추기
    LaunchedEffect(selectedEntryId) {
        val sel = filteredEntries.find { it.id == selectedEntryId }
        if (sel?.latitude != null && sel.longitude != null) {
            mapView.post {
                val pt = GeoPoint(sel.latitude, sel.longitude)
                if (mapView.zoomLevelDouble < 15.0) {
                    mapView.controller.setZoom(15.5)
                }
                mapView.controller.animateTo(pt)
            }
        }
    }

    LaunchedEffect(filteredEntries, cameraTrigger) {
        if (selectedEntryId == null) {
            fitMapToEntries(mapView, filteredEntries, locationState)
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(selectedEntryId, filteredEntries) {
        if (selectedEntryId != null) {
            val idx = filteredEntries.indexOfFirst { it.id == selectedEntryId }
            if (idx >= 0) {
                listState.animateScrollToItem(idx)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // ── 상단 필터 영역 ──
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MapPeriodFilter.entries.forEach { period ->
                    FilterChip(
                        selected = periodFilter == period,
                        onClick = {
                            periodFilter = period
                            selectedEntryId = null
                            cameraTrigger++
                        },
                        label = { Text(period.label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Accent.copy(alpha = 0.2f),
                            selectedLabelColor = Accent
                        )
                    )
                }
            }

            if (availableCategories.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = selectedCategoryFilter == null,
                        onClick = {
                            selectedCategoryFilter = null
                            selectedEntryId = null
                            cameraTrigger++
                        },
                        label = { Text("전체 활동", fontSize = 11.sp) }
                    )
                    availableCategories.forEach { (catKey, displayName) ->
                        val catColor = categoryMap[catKey]?.let { categoryColorFromHex(it.colorHex) } ?: Accent
                        FilterChip(
                            selected = selectedCategoryFilter == catKey,
                            onClick = {
                                selectedCategoryFilter = if (selectedCategoryFilter == catKey) null else catKey
                                selectedEntryId = null
                                cameraTrigger++
                            },
                            label = { Text(displayName, fontSize = 11.sp) },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(catColor)
                                )
                            }
                        )
                    }
                }
            }
        }

        // ── 지도 영역 ──
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.55f)
        ) {
            AndroidView(
                factory = { mapView },
                modifier = Modifier.fillMaxSize()
            )

            // 지도 우측 하단 컨트롤 버튼
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (filteredEntries.isNotEmpty()) {
                    SmallFloatingActionButton(
                        onClick = {
                            selectedEntryId = null
                            fitMapToEntries(mapView, filteredEntries, locationState)
                        },
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = Accent
                    ) {
                        Icon(Icons.Default.CenterFocusStrong, contentDescription = "전체 보기")
                    }
                }
                SmallFloatingActionButton(
                    onClick = {
                        if (locationState != null) {
                            mapView.controller.setZoom(16.0)
                            mapView.controller.animateTo(GeoPoint(locationState.latitude, locationState.longitude))
                        } else {
                            onFetchLocation()
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    Icon(Icons.Default.MyLocation, contentDescription = "내 위치")
                }
            }

            // 기록 없음 배너
            if (filteredEntries.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    tonalElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp, start = 16.dp, end = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = Accent, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "선택한 조건에 GPS가 기록된 활동이 없습니다.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // ── 하단 GPS 기록 목록 ──
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.45f)
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "📍 GPS 기록 (${filteredEntries.size}건)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                if (selectedEntryId != null) {
                    TextButton(
                        onClick = {
                            selectedEntryId = null
                            fitMapToEntries(mapView, filteredEntries, locationState)
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                    ) {
                        Text("전체 보기", fontSize = 12.sp, color = Accent)
                    }
                }
            }

            if (locationSummaries.isNotEmpty()) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                ) {
                    item {
                        FilterChip(
                            selected = selectedLocationFilter == null,
                            onClick = { selectedLocationFilter = null },
                            label = { Text("전체 장소", fontSize = 11.sp) }
                        )
                    }
                    items(locationSummaries) { (loc, cnt, mins) ->
                        val summaryLabel = if (mins > 0) "📍 $loc (${cnt}건·${mins}분)" else "📍 $loc (${cnt}건)"
                        FilterChip(
                            selected = selectedLocationFilter == loc,
                            onClick = { selectedLocationFilter = if (selectedLocationFilter == loc) null else loc },
                            label = { Text(summaryLabel, fontSize = 11.sp) }
                        )
                    }
                }
            }

            if (filteredEntries.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "기록 탭에서 활동을 저장하면 GPS 위치가 지도와 목록에 표시됩니다.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(filteredEntries, key = { it.id }) { entry ->
                        GpsEntryListItem(
                            entry = entry,
                            categoryInfo = categoryMap[entry.category],
                            isSelected = entry.id == selectedEntryId,
                            onClick = {
                                selectedEntryId = entry.id
                                if (entry.latitude != null && entry.longitude != null) {
                                    mapView.controller.setZoom(16.0)
                                    mapView.controller.animateTo(GeoPoint(entry.latitude, entry.longitude))
                                }
                            },
                            onOpenExternalMap = {
                                val lat = entry.latitude ?: return@GpsEntryListItem
                                val lng = entry.longitude ?: return@GpsEntryListItem
                                val label = Uri.encode(
                                    entry.locationName?.takeIf { it.isNotBlank() }
                                        ?: (categoryMap[entry.category]?.displayName ?: entry.category)
                                )
                                val uri = Uri.parse("geo:$lat,$lng?q=$lat,$lng($label)")
                                val intent = Intent(Intent.ACTION_VIEW, uri)
                                try {
                                    context.startActivity(intent)
                                } catch (_: Exception) {
                                }
                            },
                            onStartRecord = if (onStartRecordAtLocation != null && entry.latitude != null && entry.longitude != null) {
                                { onStartRecordAtLocation(entry.latitude, entry.longitude, entry.locationName) }
                            } else null
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GpsEntryListItem(
    entry: Entry,
    categoryInfo: CategoryEntity?,
    isSelected: Boolean,
    onClick: () -> Unit,
    onOpenExternalMap: () -> Unit,
    onStartRecord: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val color = if (categoryInfo != null) categoryColorFromHex(categoryInfo.colorHex) else Accent
    val displayName = categoryInfo?.displayName ?: entry.category
    val dateFmt = remember { SimpleDateFormat("yyyy.M.d (E) HH:mm", Locale.KOREAN) }
    val timeTs = if (entry.startTime > 0) entry.startTime else entry.date
    val valueText = when {
        entry.count > 0 || entry.entryType == "COUNT" -> "${entry.count}회"
        entry.entryType == "EVENT" -> "이벤트"
        else -> "${entry.minutes}분"
    }
    val locationText = entry.locationName?.takeIf { it.isNotBlank() }
        ?: String.format(Locale.US, "%.4f, %.4f", entry.latitude ?: 0.0, entry.longitude ?: 0.0)

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) color.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isSelected) Modifier.border(1.5.dp, color, RoundedCornerShape(12.dp))
                else Modifier
            )
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(44.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(color)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = displayName,
                        color = color,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = valueText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = dateFmt.format(Date(timeTs)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = Color(0xFF4CAF50),
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = locationText,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF4CAF50),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (entry.note.isNotBlank()) {
                    Text(
                        text = entry.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (!entry.photoUri.isNullOrEmpty()) {
                val photoFile = remember(entry.photoUri) {
                    File(File(context.filesDir, "photos"), entry.photoUri)
                }
                if (photoFile.exists()) {
                    AsyncImage(
                        model = photoFile,
                        contentDescription = "첨부 사진",
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(6.dp)),
                        contentScale = ContentScale.Crop
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
            }

            if (onStartRecord != null) {
                IconButton(
                    onClick = onStartRecord,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "이 위치에서 기록 시작",
                        tint = Accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            IconButton(
                onClick = onOpenExternalMap,
                modifier = Modifier.size(32.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.OpenInNew,
                    contentDescription = "외부 지도 앱으로 열기",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

private fun fitMapToEntries(
    mapView: MapView,
    entries: List<Entry>,
    locationState: LocationResult?
) {
    val points = entries.mapNotNull { e ->
        if (e.latitude != null && e.longitude != null) GeoPoint(e.latitude, e.longitude) else null
    }
    mapView.post {
        if (points.isEmpty()) {
            val fallback = locationState?.let { GeoPoint(it.latitude, it.longitude) }
                ?: GeoPoint(37.5665, 126.9780)
            mapView.controller.setZoom(14.0)
            mapView.controller.setCenter(fallback)
        } else if (points.size == 1) {
            mapView.controller.setZoom(15.5)
            mapView.controller.setCenter(points.first())
        } else {
            val bbox = BoundingBox.fromGeoPoints(points)
            if (bbox.latitudeSpan < 0.0005 && bbox.longitudeSpan < 0.0005) {
                mapView.controller.setZoom(15.5)
                mapView.controller.setCenter(points.first())
            } else {
                mapView.zoomToBoundingBox(bbox, true, 90)
            }
        }
    }
}

private fun createPinDrawable(context: Context, colorArgb: Int, isSelected: Boolean): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val widthPx = ((if (isSelected) 36 else 28) * density).toInt()
    val heightPx = ((if (isSelected) 44 else 34) * density).toInt()
    val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)

    val cx = widthPx / 2f
    val radius = widthPx * 0.38f
    val cy = radius + 2f * density

    // 하단 포인터 삼각형
    val pointerPath = android.graphics.Path().apply {
        moveTo(cx - radius * 0.65f, cy + radius * 0.45f)
        lineTo(cx + radius * 0.65f, cy + radius * 0.45f)
        lineTo(cx, heightPx - 2f * density)
        close()
    }

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = colorArgb
        style = Paint.Style.FILL
    }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (isSelected) android.graphics.Color.YELLOW else android.graphics.Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = (if (isSelected) 3f else 2f) * density
    }

    canvas.drawPath(pointerPath, fillPaint)
    canvas.drawCircle(cx, cy, radius, fillPaint)
    canvas.drawCircle(cx, cy, radius, strokePaint)

    val innerDot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cy, radius * 0.35f, innerDot)

    return BitmapDrawable(context.resources, bitmap)
}

private fun createCurrentLocationDrawable(context: Context): BitmapDrawable {
    val density = context.resources.displayMetrics.density
    val sizePx = (22 * density).toInt()
    val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val cx = sizePx / 2f

    val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x442196F3
        style = Paint.Style.FILL
    }
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.FILL
    }
    val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF2196F3.toInt()
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, cx, cx * 0.95f, haloPaint)
    canvas.drawCircle(cx, cx, cx * 0.58f, borderPaint)
    canvas.drawCircle(cx, cx, cx * 0.44f, dotPaint)

    return BitmapDrawable(context.resources, bitmap)
}
