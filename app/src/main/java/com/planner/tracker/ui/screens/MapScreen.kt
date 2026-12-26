package com.planner.tracker.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.util.LruCache
import android.widget.Toast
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.Entry
import com.planner.tracker.data.Repository
import com.planner.tracker.domain.TimeUtils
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
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.floor

private enum class MapPeriodFilter(val label: String) {
    ALL("전체"),
    WEEK("주간"),
    MONTH("월간")
}

private data class MapCluster(
    val key: String,
    val centerLat: Double,
    val centerLng: Double,
    val entries: List<Entry>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MapScreen(
    gpsEntries: List<Entry>,
    categories: List<CategoryEntity>,
    locationState: LocationResult?,
    onFetchLocation: () -> Unit,
    focusedEntryId: Long? = null,
    onConsumeFocusedEntry: () -> Unit = {},
    onStartRecordAtLocation: ((Double, Double, String?) -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val categoryMap = remember(categories) { categories.associateBy { it.name } }

    // Independent map period state (decoupled from Insights date selector)
    var periodFilter by remember { mutableStateOf(MapPeriodFilter.ALL) }
    var mapAnchorMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var selectedCategoryFilter by remember { mutableStateOf<String?>(null) }
    var selectedEntryId by remember { mutableStateOf<Long?>(null) }
    var activeCluster by remember { mutableStateOf<MapCluster?>(null) }
    var cameraTrigger by remember { mutableIntStateOf(0) }

    val iconCache = remember { LruCache<String, BitmapDrawable>(64) }
    val appContext = remember(context) { context.applicationContext }

    val anchorLabel = remember(periodFilter, mapAnchorMs) {
        val cal = Calendar.getInstance().apply { timeInMillis = mapAnchorMs }
        when (periodFilter) {
            MapPeriodFilter.ALL -> "전체 기간"
            MapPeriodFilter.WEEK -> {
                val (s, e) = Repository.getWeekRange(mapAnchorMs)
                val fmt = SimpleDateFormat("M/d", Locale.KOREA)
                "${fmt.format(Date(s))} ~ ${fmt.format(Date(e))}"
            }
            MapPeriodFilter.MONTH -> "${cal.get(Calendar.YEAR)}년 ${cal.get(Calendar.MONTH) + 1}월"
        }
    }

    val filteredEntries = remember(gpsEntries, periodFilter, mapAnchorMs, selectedCategoryFilter) {
        val cal = Calendar.getInstance().apply { timeInMillis = mapAnchorMs }
        val range = when (periodFilter) {
            MapPeriodFilter.ALL -> null
            MapPeriodFilter.WEEK -> Repository.getWeekRange(mapAnchorMs)
            MapPeriodFilter.MONTH -> Repository.getMonthRange(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
        }
        gpsEntries.filter { e ->
            val inRange = range == null || e.date in range.first..range.second
            val inCat = selectedCategoryFilter == null || e.category == selectedCategoryFilter
            inRange && inCat && e.latitude != null && e.longitude != null
        }
    }

    // Distance/grid clustering (~300-500m cells)
    val clusters = remember(filteredEntries) {
        val cell = 0.004
        filteredEntries.groupBy { e ->
            val latCell = floor((e.latitude ?: 0.0) / cell).toInt()
            val lngCell = floor((e.longitude ?: 0.0) / cell).toInt()
            "${latCell}_$lngCell"
        }.map { (key, list) ->
            MapCluster(
                key = key,
                centerLat = list.mapNotNull { it.latitude }.average(),
                centerLng = list.mapNotNull { it.longitude }.average(),
                entries = list
            )
        }
    }

    val availableCategories = remember(gpsEntries, categoryMap) {
        gpsEntries.map { it.category }.distinct().map { cat ->
            cat to (categoryMap[cat]?.displayName ?: cat)
        }
    }

    LaunchedEffect(focusedEntryId, gpsEntries) {
        if (focusedEntryId != null && gpsEntries.isNotEmpty()) {
            gpsEntries.find { it.id == focusedEntryId }?.let { target ->
                periodFilter = MapPeriodFilter.ALL
                selectedCategoryFilter = null
                selectedEntryId = target.id
            }
            onConsumeFocusedEntry()
        }
    }

    val mapView = remember {
        val osmdroidBase = File(appContext.cacheDir, "osmdroid")
        val osmdroidTiles = File(osmdroidBase, "tiles").apply { if (!exists()) mkdirs() }
        Configuration.getInstance().apply {
            userAgentValue = appContext.packageName
            osmdroidBasePath = osmdroidBase
            osmdroidTileCache = osmdroidTiles
        }
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(14.0)
            controller.setCenter(locationState?.let { GeoPoint(it.latitude, it.longitude) } ?: GeoPoint(37.5665, 126.9780))
        }
    }

    LaunchedEffect(appContext) {
        val osmdroidBase = File(appContext.cacheDir, "osmdroid")
        val osmdroidTiles = File(osmdroidBase, "tiles").apply { if (!exists()) mkdirs() }
        Configuration.getInstance().apply {
            userAgentValue = appContext.packageName
            osmdroidBasePath = osmdroidBase
            osmdroidTileCache = osmdroidTiles
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        var detached = false
        fun detachOnce() {
            if (!detached) {
                detached = true
                mapView.onDetach()
            }
        }
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_DESTROY -> detachOnce()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            detachOnce()
        }
    }

    LaunchedEffect(clusters, selectedEntryId, locationState, categoryMap) {
        mapView.overlays.clear()
        if (locationState != null) {
            val locIcon = iconCache.get("current_location")
                ?: createCurrentLocationDrawable(context).also { iconCache.put("current_location", it) }
            mapView.overlays.add(Marker(mapView).apply {
                position = GeoPoint(locationState.latitude, locationState.longitude)
                title = "현재 위치"
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                icon = locIcon
            })
        }

        clusters.forEach { cluster ->
            if (cluster.entries.size == 1) {
                val entry = cluster.entries.first()
                val lat = entry.latitude ?: return@forEach
                val lng = entry.longitude ?: return@forEach
                val catInfo = categoryMap[entry.category]
                val pinColor = if (catInfo != null) categoryColorFromHex(catInfo.colorHex) else Accent
                val isSelected = entry.id == selectedEntryId
                val colorArgb = pinColor.toArgb()
                val pinKey = "pin_${colorArgb}_$isSelected"
                val pinIcon = iconCache.get(pinKey)
                    ?: createPinDrawable(context, colorArgb, isSelected).also { iconCache.put(pinKey, it) }
                val marker = Marker(mapView).apply {
                    position = GeoPoint(lat, lng)
                    title = catInfo?.displayName ?: entry.category
                    snippet = entry.locationName ?: TimeUtils.formatDurationSeconds(entry.effectiveDurationSeconds)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                    icon = pinIcon
                    setOnMarkerClickListener { m, _ ->
                        selectedEntryId = entry.id
                        m.showInfoWindow()
                        mapView.controller.animateTo(m.position)
                        true
                    }
                }
                mapView.overlays.add(marker)
                if (isSelected) marker.showInfoWindow()
            } else {
                val totalSec = cluster.entries.sumOf { it.effectiveDurationSeconds }
                val badge = if (totalSec > 0) "${cluster.entries.size}건\n${TimeUtils.formatDurationSeconds(totalSec)}" else "${cluster.entries.size}건"
                val colorArgb = Accent.toArgb()
                val clusterKey = "cluster_${colorArgb}_$badge"
                val clusterIcon = iconCache.get(clusterKey)
                    ?: createClusterDrawable(context, badge, colorArgb).also { iconCache.put(clusterKey, it) }
                val marker = Marker(mapView).apply {
                    position = GeoPoint(cluster.centerLat, cluster.centerLng)
                    title = "${cluster.entries.size}건의 기록"
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    icon = clusterIcon
                    setOnMarkerClickListener { _, _ ->
                        activeCluster = cluster
                        mapView.controller.animateTo(GeoPoint(cluster.centerLat, cluster.centerLng))
                        true
                    }
                }
                mapView.overlays.add(marker)
            }
        }
        mapView.invalidate()
    }

    LaunchedEffect(selectedEntryId) {
        val sel = filteredEntries.find { it.id == selectedEntryId }
        if (sel?.latitude != null && sel.longitude != null) {
            mapView.post {
                if (mapView.zoomLevelDouble < 15.0) mapView.controller.setZoom(15.5)
                mapView.controller.animateTo(GeoPoint(sel.latitude, sel.longitude))
            }
        }
    }

    LaunchedEffect(filteredEntries, cameraTrigger) {
        if (selectedEntryId == null) {
            fitMapToEntries(mapView, filteredEntries, locationState)
        }
    }

    // Cluster detail bottom sheet
    activeCluster?.let { cluster ->
        val locLabel = cluster.entries.firstNotNullOfOrNull { it.locationName?.takeIf { n -> n.isNotBlank() } }
            ?: String.format(Locale.US, "%.4f, %.4f", cluster.centerLat, cluster.centerLng)
        val byCategory = cluster.entries.groupBy { it.category }
        var clusterCategoryFilter by remember(cluster.key) { mutableStateOf<String?>(null) }
        val visibleClusterEntries = remember(cluster, clusterCategoryFilter) {
            if (clusterCategoryFilter == null) cluster.entries
            else cluster.entries.filter { it.category == clusterCategoryFilter }
        }
        val totalSec = visibleClusterEntries.sumOf { it.effectiveDurationSeconds }

        ModalBottomSheet(onDismissRequest = { activeCluster = null }) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
                Text("📍 $locLabel", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("${visibleClusterEntries.size}건 · ${TimeUtils.formatDurationSeconds(totalSec)}", style = MaterialTheme.typography.bodySmall, color = Accent)
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (byCategory.size > 1) {
                        FilterChip(
                            selected = clusterCategoryFilter == null,
                            onClick = { clusterCategoryFilter = null },
                            label = { Text("전체 (${cluster.entries.size}건)") }
                        )
                    }
                    byCategory.forEach { (catKey, list) ->
                        val cat = categoryMap[catKey]
                        val isChipSelected = clusterCategoryFilter == catKey
                        FilterChip(
                            selected = isChipSelected,
                            onClick = { clusterCategoryFilter = if (isChipSelected) null else catKey },
                            label = { Text("${cat?.displayName ?: catKey} (${list.size}건)") }
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                if (onStartRecordAtLocation != null) {
                    Button(
                        onClick = {
                            onStartRecordAtLocation(cluster.centerLat, cluster.centerLng, locLabel)
                            activeCluster = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Accent),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("이 장소에서 기록 시작", fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(10.dp))
                }
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.height(220.dp)) {
                    items(visibleClusterEntries, key = { it.id }) { entry ->
                        GpsEntryListItem(
                            entry = entry,
                            categoryInfo = categoryMap[entry.category],
                            isSelected = entry.id == selectedEntryId,
                            onClick = {
                                selectedEntryId = entry.id
                                activeCluster = null
                            },
                            onOpenExternalMap = { openExternalGeo(context, entry, categoryMap[entry.category]?.displayName) },
                            onStartRecord = onStartRecordAtLocation?.let { cb ->
                                { cb(entry.latitude ?: cluster.centerLat, entry.longitude ?: cluster.centerLng, entry.locationName) }
                            }
                        )
                    }
                }
            }
        }
    }

    val listState = rememberLazyListState()

    LaunchedEffect(selectedEntryId, filteredEntries) {
        val targetId = selectedEntryId ?: return@LaunchedEffect
        val idx = filteredEntries.indexOfFirst { it.id == targetId }
        if (idx >= 0) {
            listState.animateScrollToItem(idx)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Independent filter bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MapPeriodFilter.entries.forEach { period ->
                        FilterChip(
                            selected = periodFilter == period,
                            onClick = { periodFilter = period; selectedEntryId = null; cameraTrigger++ },
                            label = { Text(period.label, fontSize = 12.sp) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Accent.copy(alpha = 0.2f), selectedLabelColor = Accent)
                        )
                    }
                }
                if (periodFilter != MapPeriodFilter.ALL) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(modifier = Modifier.size(28.dp), onClick = {
                            val cal = Calendar.getInstance().apply { timeInMillis = mapAnchorMs }
                            if (periodFilter == MapPeriodFilter.WEEK) cal.add(Calendar.WEEK_OF_YEAR, -1)
                            else cal.add(Calendar.MONTH, -1)
                            mapAnchorMs = cal.timeInMillis
                            cameraTrigger++
                        }) { Icon(Icons.Default.ChevronLeft, contentDescription = "이전") }
                        Text(anchorLabel, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        IconButton(modifier = Modifier.size(28.dp), onClick = {
                            val cal = Calendar.getInstance().apply { timeInMillis = mapAnchorMs }
                            if (periodFilter == MapPeriodFilter.WEEK) cal.add(Calendar.WEEK_OF_YEAR, 1)
                            else cal.add(Calendar.MONTH, 1)
                            mapAnchorMs = cal.timeInMillis
                            cameraTrigger++
                        }) { Icon(Icons.Default.ChevronRight, contentDescription = "다음") }
                    }
                }
            }

            if (availableCategories.size > 1) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedCategoryFilter == null,
                        onClick = { selectedCategoryFilter = null; cameraTrigger++ },
                        label = { Text("전체 활동", fontSize = 11.sp) }
                    )
                    availableCategories.forEach { (key, label) ->
                        val catColor = categoryMap[key]?.let { categoryColorFromHex(it.colorHex) } ?: Accent
                        FilterChip(
                            selected = selectedCategoryFilter == key,
                            onClick = { selectedCategoryFilter = if (selectedCategoryFilter == key) null else key; cameraTrigger++ },
                            label = { Text(label, fontSize = 11.sp) },
                            leadingIcon = { Box(Modifier.size(8.dp).clip(CircleShape).background(catColor)) }
                        )
                    }
                }
            }
        }

        // Map view
        Box(modifier = Modifier.fillMaxWidth().weight(0.56f)) {
            AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())
            Column(
                modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (filteredEntries.isNotEmpty()) {
                    SmallFloatingActionButton(
                        onClick = { selectedEntryId = null; fitMapToEntries(mapView, filteredEntries, locationState) },
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = Accent
                    ) { Icon(Icons.Default.CenterFocusStrong, contentDescription = "전체 보기") }
                }
                SmallFloatingActionButton(
                    onClick = {
                        if (locationState != null) {
                            mapView.controller.setZoom(16.0)
                            mapView.controller.animateTo(GeoPoint(locationState.latitude, locationState.longitude))
                        } else onFetchLocation()
                    },
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.primary
                ) { Icon(Icons.Default.MyLocation, contentDescription = "내 위치") }
            }
            if (filteredEntries.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 12.dp)
                ) {
                    Text(
                        "선택한 기간에 GPS가 기록된 활동이 없습니다.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
        }

        // Bottom list
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(0.44f)
                .background(MaterialTheme.colorScheme.background)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(
                "📍 GPS 기록 (${filteredEntries.size}건 · ${clusters.size}곳)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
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
                        onOpenExternalMap = { openExternalGeo(context, entry, categoryMap[entry.category]?.displayName) },
                        onStartRecord = onStartRecordAtLocation?.let { cb ->
                            if (entry.latitude != null && entry.longitude != null) {
                                { cb(entry.latitude, entry.longitude, entry.locationName) }
                            } else null
                        }
                    )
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
    onStartRecord: (() -> Unit)?
) {
    val color = if (categoryInfo != null) categoryColorFromHex(categoryInfo.colorHex) else Accent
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

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = if (isSelected) color.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isSelected) Modifier.border(1.5.dp, color, RoundedCornerShape(12.dp)) else Modifier)
            .clickable { onClick() }
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(4.dp).height(42.dp).clip(RoundedCornerShape(2.dp)).background(color))
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(displayName, color = color, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.width(6.dp))
                    Text(valueText, style = MaterialTheme.typography.labelMedium)
                }
                Text(dateFmt.format(Date(timeTs)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color(0xFF4CAF50), modifier = Modifier.size(12.dp))
                    Spacer(Modifier.width(2.dp))
                    Text(locationText, style = MaterialTheme.typography.bodySmall, color = Color(0xFF4CAF50), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (onStartRecord != null) {
                IconButton(onClick = onStartRecord, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Default.Add, contentDescription = "이 장소에서 기록 시작", tint = Accent, modifier = Modifier.size(18.dp))
                }
            }
            IconButton(onClick = onOpenExternalMap, modifier = Modifier.size(30.dp)) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "외부 지도 앱", modifier = Modifier.size(18.dp))
            }
        }
    }
}

private fun openExternalGeo(context: Context, entry: Entry, fallbackLabel: String?) {
    val lat = entry.latitude ?: return
    val lng = entry.longitude ?: return
    val label = Uri.encode(entry.locationName?.takeIf { it.isNotBlank() } ?: fallbackLabel ?: entry.category)
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lng?q=$lat,$lng($label)")))
    }.onFailure {
        Toast.makeText(context, "외부 지도 앱을 열 수 없습니다.", Toast.LENGTH_SHORT).show()
    }
}

private fun fitMapToEntries(mapView: MapView, entries: List<Entry>, locationState: LocationResult?) {
    val points = entries.mapNotNull { e ->
        if (e.latitude != null && e.longitude != null) GeoPoint(e.latitude, e.longitude) else null
    }
    mapView.post {
        when {
            points.isEmpty() -> {
                mapView.controller.setZoom(14.0)
                mapView.controller.setCenter(locationState?.let { GeoPoint(it.latitude, it.longitude) } ?: GeoPoint(37.5665, 126.9780))
            }
            points.size == 1 -> {
                mapView.controller.setZoom(15.5)
                mapView.controller.setCenter(points.first())
            }
            else -> {
                val bbox = BoundingBox.fromGeoPoints(points)
                if (bbox.latitudeSpan < 0.0005 && bbox.longitudeSpanWithDateLine < 0.0005) {
                    mapView.controller.setZoom(15.5)
                    mapView.controller.setCenter(points.first())
                } else {
                    mapView.zoomToBoundingBox(bbox, true, 90)
                }
            }
        }
    }
}

private fun createPinDrawable(context: Context, colorArgb: Int, isSelected: Boolean): BitmapDrawable {
    val d = context.resources.displayMetrics.density
    val w = ((if (isSelected) 36 else 28) * d).toInt()
    val h = ((if (isSelected) 44 else 34) * d).toInt()
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val cx = w / 2f
    val r = w * 0.38f
    val cy = r + 2f * d
    val path = android.graphics.Path().apply {
        moveTo(cx - r * 0.65f, cy + r * 0.45f)
        lineTo(cx + r * 0.65f, cy + r * 0.45f)
        lineTo(cx, h - 2f * d)
        close()
    }
    c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorArgb })
    c.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorArgb })
    c.drawCircle(cx, cy, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = if (isSelected) android.graphics.Color.YELLOW else android.graphics.Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = (if (isSelected) 3f else 2f) * d
    })
    c.drawCircle(cx, cy, r * 0.35f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE })
    return BitmapDrawable(context.resources, bmp)
}

private fun createClusterDrawable(context: Context, text: String, colorArgb: Int): BitmapDrawable {
    val d = context.resources.displayMetrics.density
    val lines = text.split("\n")
    val tp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textAlign = Paint.Align.CENTER
        textSize = 11f * d
        isFakeBoldText = true
    }
    val subTp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        textAlign = Paint.Align.CENTER
        textSize = 9.5f * d
        isFakeBoldText = false
    }
    val line1Width = tp.measureText(lines.getOrElse(0) { "" })
    val line2Width = if (lines.size > 1) subTp.measureText(lines[1]) else 0f
    val contentWidth = maxOf(line1Width, line2Width)
    val w = maxOf((74 * d), contentWidth + 24f * d).toInt()
    val h = (44 * d).toInt()
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val rect = android.graphics.RectF(2f * d, 2f * d, w - 2f * d, h - 2f * d)
    c.drawRoundRect(rect, 18f * d, 18f * d, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = colorArgb })
    c.drawRoundRect(rect, 18f * d, 18f * d, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = 2f * d
    })
    if (lines.size == 1) {
        c.drawText(lines[0], w / 2f, h / 2f + 4f * d, tp)
    } else {
        c.drawText(lines[0], w / 2f, h / 2f - 2f * d, tp)
        c.drawText(lines[1], w / 2f, h / 2f + 11f * d, subTp)
    }
    return BitmapDrawable(context.resources, bmp)
}

private fun createCurrentLocationDrawable(context: Context): BitmapDrawable {
    val d = context.resources.displayMetrics.density
    val size = (22 * d).toInt()
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    val cx = size / 2f
    c.drawCircle(cx, cx, cx * 0.95f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x442196F3 })
    c.drawCircle(cx, cx, cx * 0.58f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE })
    c.drawCircle(cx, cx, cx * 0.44f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF2196F3.toInt() })
    return BitmapDrawable(context.resources, bmp)
}
