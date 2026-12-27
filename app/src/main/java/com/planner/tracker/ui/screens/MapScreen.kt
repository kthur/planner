package com.planner.tracker.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.util.LruCache
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.planner.tracker.data.CategoryEntity
import com.planner.tracker.data.Entry
import com.planner.tracker.data.Repository
import com.planner.tracker.domain.TimeUtils
import com.planner.tracker.ui.components.design.EmptyStateView
import com.planner.tracker.ui.components.design.SegmentedPillBar
import com.planner.tracker.ui.screens.map.GpsEntryListItem
import com.planner.tracker.ui.screens.map.PlaceInsightStrip
import com.planner.tracker.ui.screens.map.applyMapDarkModeFilter
import com.planner.tracker.ui.screens.map.createClusterDrawable
import com.planner.tracker.ui.screens.map.createCurrentLocationDrawable
import com.planner.tracker.ui.screens.map.createPinDrawable
import com.planner.tracker.ui.theme.PlannerRadius
import com.planner.tracker.ui.theme.PlannerTheme
import com.planner.tracker.ui.theme.categoryColorFromHex
import com.planner.tracker.ui.theme.tabular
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
    val colors = PlannerTheme.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val categoryMap = remember(categories) { categories.associateBy { it.name } }

    var periodFilter by remember { mutableStateOf(MapPeriodFilter.ALL) }
    var mapAnchorMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var selectedCategoryFilter by remember { mutableStateOf<String?>(null) }
    var selectedEntryId by remember { mutableStateOf<Long?>(null) }
    var activeCluster by remember { mutableStateOf<MapCluster?>(null) }
    var cameraTrigger by remember { mutableIntStateOf(0) }
    var useNightFilter by remember(colors.isDark) { mutableStateOf(colors.isDark) }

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

    LaunchedEffect(mapView, useNightFilter) {
        applyMapDarkModeFilter(mapView, useNightFilter)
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

    LaunchedEffect(clusters, selectedEntryId, locationState, categoryMap, colors.primary, colors.info) {
        mapView.overlays.clear()
        val primaryArgb = colors.primary.toArgb()
        val onPrimaryArgb = colors.onPrimary.toArgb()
        val infoArgb = colors.info.toArgb()

        if (locationState != null) {
            val locKey = "loc_$infoArgb"
            val locIcon = iconCache.get(locKey)
                ?: createCurrentLocationDrawable(context, infoArgb).also { iconCache.put(locKey, it) }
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
                val pinColor = if (catInfo != null) categoryColorFromHex(catInfo.colorHex) else colors.primary
                val isSelected = entry.id == selectedEntryId
                val colorArgb = pinColor.toArgb()
                val pinKey = "pin_${colorArgb}_${primaryArgb}_$isSelected"
                val pinIcon = iconCache.get(pinKey)
                    ?: createPinDrawable(context, colorArgb, primaryArgb, isSelected).also { iconCache.put(pinKey, it) }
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
                val title = "${cluster.entries.size}건"
                val sub = if (totalSec > 0) TimeUtils.formatDurationSeconds(totalSec) else null
                val clusterKey = "cluster_${primaryArgb}_${title}_$sub"
                val clusterIcon = iconCache.get(clusterKey)
                    ?: createClusterDrawable(context, title, sub, primaryArgb, onPrimaryArgb).also { iconCache.put(clusterKey, it) }
                val marker = Marker(mapView).apply {
                    position = GeoPoint(cluster.centerLat, cluster.centerLng)
                    this.title = "${cluster.entries.size}건의 기록"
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
        val topCatKey = visibleClusterEntries.groupBy { it.category }.maxByOrNull { it.value.size }?.key
        val topCatName = topCatKey?.let { categoryMap[it]?.displayName ?: it } ?: "-"

        ModalBottomSheet(
            onDismissRequest = { activeCluster = null },
            shape = RoundedCornerShape(topStart = PlannerRadius.sheet, topEnd = PlannerRadius.sheet),
            containerColor = colors.card
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = colors.success)
                    Text(locLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = colors.textPrimary)
                }
                PlaceInsightStrip(totalSeconds = totalSec, visitCount = visibleClusterEntries.size, topCategory = topCatName)

                if (byCategory.size > 1) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = clusterCategoryFilter == null,
                            onClick = { clusterCategoryFilter = null },
                            label = { Text("전체 (${cluster.entries.size})") }
                        )
                        byCategory.forEach { (catKey, list) ->
                            val cat = categoryMap[catKey]
                            val isSel = clusterCategoryFilter == catKey
                            FilterChip(
                                selected = isSel,
                                onClick = { clusterCategoryFilter = if (isSel) null else catKey },
                                label = { Text("${cat?.displayName ?: catKey} (${list.size})") }
                            )
                        }
                    }
                }

                if (onStartRecordAtLocation != null) {
                    Button(
                        onClick = {
                            onStartRecordAtLocation(cluster.centerLat, cluster.centerLng, locLabel)
                            activeCluster = null
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary),
                        shape = RoundedCornerShape(PlannerRadius.pill),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("이 장소에서 기록 시작", fontWeight = FontWeight.Bold)
                    }
                }

                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.height(220.dp)) {
                    items(visibleClusterEntries, key = { it.id }) { entry ->
                        GpsEntryListItem(
                            entry = entry,
                            categoryInfo = categoryMap[entry.category],
                            isSelected = entry.id == selectedEntryId,
                            onClick = { selectedEntryId = entry.id; activeCluster = null },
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
        if (idx >= 0) listState.animateScrollToItem(idx)
    }

    val mapPane: @Composable (Modifier) -> Unit = { mod ->
        Box(modifier = mod) {
            AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize())

            // Floating Glass Pill filter overlay
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(PlannerRadius.card),
                    color = colors.card.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, colors.hairline),
                    shadowElevation = 6.dp
                ) {
                    Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SegmentedPillBar(
                                items = MapPeriodFilter.entries.map { it.label },
                                selectedIndex = periodFilter.ordinal,
                                onSelect = {
                                    periodFilter = MapPeriodFilter.entries[it]
                                    selectedEntryId = null
                                    cameraTrigger++
                                },
                                height = 38.dp,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { useNightFilter = !useNightFilter },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = if (useNightFilter) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                    contentDescription = if (useNightFilter) "밝은 지도" else "야간 지도 필터",
                                    tint = colors.textPrimary
                                )
                            }
                        }

                        if (periodFilter != MapPeriodFilter.ALL) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    modifier = Modifier.size(48.dp),
                                    onClick = {
                                        val cal = Calendar.getInstance().apply { timeInMillis = mapAnchorMs }
                                        if (periodFilter == MapPeriodFilter.WEEK) cal.add(Calendar.WEEK_OF_YEAR, -1)
                                        else cal.add(Calendar.MONTH, -1)
                                        mapAnchorMs = cal.timeInMillis
                                        cameraTrigger++
                                    }
                                ) { Icon(Icons.Rounded.ChevronLeft, contentDescription = "이전 기간") }
                                Text(anchorLabel, style = MaterialTheme.typography.labelLarge.tabular(), fontWeight = FontWeight.Bold)
                                IconButton(
                                    modifier = Modifier.size(48.dp),
                                    onClick = {
                                        val cal = Calendar.getInstance().apply { timeInMillis = mapAnchorMs }
                                        if (periodFilter == MapPeriodFilter.WEEK) cal.add(Calendar.WEEK_OF_YEAR, 1)
                                        else cal.add(Calendar.MONTH, 1)
                                        mapAnchorMs = cal.timeInMillis
                                        cameraTrigger++
                                    }
                                ) { Icon(Icons.Rounded.ChevronRight, contentDescription = "다음 기간") }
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
                                    label = { Text("전체 활동", style = MaterialTheme.typography.labelSmall) }
                                )
                                availableCategories.forEach { (key, label) ->
                                    val catColor = categoryMap[key]?.let { categoryColorFromHex(it.colorHex) } ?: colors.primary
                                    FilterChip(
                                        selected = selectedCategoryFilter == key,
                                        onClick = { selectedCategoryFilter = if (selectedCategoryFilter == key) null else key; cameraTrigger++ },
                                        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                        leadingIcon = { Box(Modifier.size(8.dp).clip(CircleShape).background(catColor)) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (filteredEntries.isNotEmpty()) {
                    SmallFloatingActionButton(
                        onClick = { selectedEntryId = null; fitMapToEntries(mapView, filteredEntries, locationState) },
                        containerColor = colors.card,
                        contentColor = colors.primary,
                        modifier = Modifier.size(48.dp)
                    ) { Icon(Icons.Rounded.CenterFocusStrong, contentDescription = "전체 보기") }
                }
                SmallFloatingActionButton(
                    onClick = {
                        if (locationState != null) {
                            mapView.controller.setZoom(16.0)
                            mapView.controller.animateTo(GeoPoint(locationState.latitude, locationState.longitude))
                        } else onFetchLocation()
                    },
                    containerColor = colors.card,
                    contentColor = colors.info,
                    modifier = Modifier.size(48.dp)
                ) { Icon(Icons.Rounded.MyLocation, contentDescription = "내 위치") }
            }
        }
    }

    val listPane: @Composable (Modifier) -> Unit = { mod ->
        Column(
            modifier = mod
                .background(colors.canvas)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "장소 기록",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Text(
                    text = "${filteredEntries.size}건 · ${clusters.size}곳",
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    color = colors.textSecondary
                )
            }
            Spacer(Modifier.height(8.dp))
            if (filteredEntries.isEmpty()) {
                EmptyStateView(
                    icon = Icons.Rounded.LocationOn,
                    title = "표시할 위치 기록이 없습니다",
                    subtitle = "기간을 전체로 바꾸거나 위치 첨부를 켜고 기록해 보세요."
                )
            } else {
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 100.dp),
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

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        if (maxWidth >= 700.dp) {
            Row(modifier = Modifier.fillMaxSize()) {
                mapPane(Modifier.weight(0.6f).fillMaxHeight())
                listPane(Modifier.weight(0.4f).fillMaxHeight())
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                mapPane(Modifier.fillMaxWidth().weight(0.58f))
                listPane(Modifier.fillMaxWidth().weight(0.42f))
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
