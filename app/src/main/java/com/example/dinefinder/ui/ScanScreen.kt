package com.example.dinefinder.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.dinefinder.R
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dinefinder.core.*
import com.example.dinefinder.device.rememberNavigationVoice
import com.example.dinefinder.device.CameraPreview
import com.example.dinefinder.ar.ArNavigationPreview
import java.util.Locale
import kotlinx.coroutines.launch

/** A GPS/compass overlay. It does not estimate a world-anchored AR pose. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanScreen(
    position: GeoPoint?,
    heading: Double?,
    restaurants: List<Restaurant>,
    route: RoutePlan?,
    destination: Restaurant?,
    isDemo: Boolean,
    busy: Boolean,
    error: String?,
    locationError: String?,
    headingError: String?,
    cameraAllowed: Boolean,
    onSelect: (Restaurant) -> Unit,
    onClose: () -> Unit,
    onRetry: () -> Unit,
    onRecalculate: () -> Unit,
    onHeadingChange: (Double) -> Unit,
    onWalkChange: (Double) -> Unit,
    demoProgress: Double,
    onShowSearchDetails: () -> Unit = {},
    searchCompleted: Boolean = true,
    onCameraCheckChange: (Boolean, String?, Boolean) -> Unit = { _, _, _ -> },
    navigationUpdating: Boolean = false,
) {
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val orderedRestaurants = remember(restaurants, position) {
        if (position == null) restaurants else restaurants.sortedBy { distanceMeters(position, it.location) }
    }
    val selectRestaurant: (Restaurant) -> Unit = { selectedId = it.id; onSelect(it) }
    var directionsVisible by remember(route) { mutableStateOf(false) }
    var cameraReady by remember(isDemo) { mutableStateOf(false) }
    var cameraError by remember(isDemo) { mutableStateOf<String?>(null) }
    var arStatus by remember(route) { mutableStateOf<String?>(null) }
    var arEnabled by remember(route) { mutableStateOf(!isDemo && route != null) }
    var cameraAttempt by remember { mutableIntStateOf(0) }
    var navigationCamera by rememberSaveable { mutableStateOf(cameraAllowed || isDemo) }
    var voiceEnabled by rememberSaveable { mutableStateOf(true) }
    val cameraShown = route == null || navigationCamera
    val cameraActive = cameraShown && !(arEnabled && route != null)
    LaunchedEffect(cameraReady, cameraError, cameraActive) {
        onCameraCheckChange(cameraReady, cameraError, cameraActive)
    }
    val validHeading = heading?.takeIf { it.isFinite() }
    val progress = if (position != null && route != null) restaurantRouteProgress(position, route, destination?.location) else null
    val pathEndsNearby = position != null && route != null && progress?.hasArrived == false &&
        nearestRouteProgress(position, route, arrivalThreshold = MAPPED_PATH_END_RADIUS_METERS).hasArrived
    LaunchedEffect(progress?.hasArrived) { if (progress?.hasArrived == true) directionsVisible = false }
    val retry = { cameraAttempt++; cameraError = null; onRetry() }
    val problems = listOfNotNull(error, locationError, headingError.takeIf { cameraShown }, cameraError.takeIf { cameraShown }).distinct()
    val voice = rememberNavigationVoice(route, voiceEnabled,
        navigationVoiceCue(progress, locationError, destination?.name), paused = navigationUpdating)

    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().background(colors.nearbyPaper)) {
        NearbyHeader(
            if (route == null) "Discover nearby" else "Walking navigation",
            if (route == null) "Restaurants within 1 km" else destination?.name, onClose,
        ) { NearbyIconButton(onShowSearchDetails, Icons.Default.VerifiedUser, "Scan checklist") }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = colors.primary)
        if (progress?.hasArrived == true) {
            ArrivalScreen(destination, isDemo, onClose)
            return@Column
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
            val density = LocalDensity.current
            val fontScale = density.fontScale.coerceAtLeast(1f)
            val heightPx = with(density) { maxHeight.toPx() }
            val collapsedHeight = minOf(DiscoveryHandleHeight, maxHeight * .55f)
            val halfHeight = minOf(maxHeight - 16.dp,
                maxOf(collapsedHeight + 32.dp, minOf(352.dp * fontScale, maxHeight * .75f)))
            val halfTop = with(density) { (maxHeight - halfHeight).toPx() }.coerceAtLeast(0f)
            val collapsedTop = with(density) { (maxHeight - collapsedHeight).toPx() }.coerceAtLeast(halfTop + 1f)
            val sheet = rememberSaveable(saver = AnchoredDraggableState.Saver<DiscoverySheetPosition>()) {
                AnchoredDraggableState(DiscoverySheetPosition.Collapsed)
            }
            val anchors = remember(heightPx, halfTop, collapsedTop) { DraggableAnchors {
                DiscoverySheetPosition.Expanded at 0f
                DiscoverySheetPosition.Half at halfTop
                DiscoverySheetPosition.Collapsed at collapsedTop
            } }
            SideEffect { sheet.updateAnchors(anchors, sheet.targetValue) }
            val scope = rememberCoroutineScope()
            val sheetTop = (sheet.offset.takeIf { it.isFinite() } ?: collapsedTop).coerceIn(0f, collapsedTop)
            val cameraHeight = if (route == null) with(density) { sheetTop.toDp() } else maxHeight
            BackHandler(enabled = route == null && sheet.currentValue == DiscoverySheetPosition.Expanded) {
                scope.launch { sheet.animateTo(DiscoverySheetPosition.Half, tween(240)) }
            }
            val camera: @Composable (Modifier) -> Unit = { modifier ->
                ScanCameraScene(position, validHeading, orderedRestaurants, route, progress, isDemo, busy,
                    cameraAllowed, cameraAttempt, { cameraError = it }, { cameraReady = it }, selectRestaurant,
                    arEnabled, pathEndsNearby, error, searchCompleted, { arStatus = it },
                    { arEnabled = false; arStatus = "Local 3D AR is unavailable. Using the camera compass view." },
                    cameraHeight, selectedId, cameraReady, cameraError, destination?.location,
                    modifier.fillMaxSize().clip(NearbyTopShape))
            }
            if (route == null) {
                camera(Modifier.testTag("discovery_camera").anchoredDraggable(sheet, Orientation.Vertical,
                    flingBehavior = AnchoredDraggableDefaults.flingBehavior(sheet)))
                RestaurantDiscoverySheet(sheet, sheetTop, with(density) { (heightPx - sheetTop).toDp() },
                    cameraHeight >= maxHeight - collapsedHeight - 2.dp,
                    orderedRestaurants, position, busy, searchCompleted, problems, error != null,
                    selectRestaurant, retry, onShowSearchDetails, showRadar = maxWidth >= 365.dp * fontScale)
            } else {
                key(route) {
                    NavigationControlsSheet(navigationCamera, camera) {
                        WalkingNavigationPanel(navigationCamera, { navigationCamera = !navigationCamera; cameraError = null; cameraReady = false },
                            voiceEnabled, { voiceEnabled = !voiceEnabled }, voice, progress, busy, locationError,
                            arEnabled, arStatus, { arEnabled = !arEnabled; arStatus = null }, isDemo,
                            onRecalculate, { directionsVisible = true }, onClose, problems, retry,
                            miniMap = {
                                WalkingMiniMap(route, position, destination?.location ?: route.points.last(),
                                    validHeading, minOf(96.dp, maxWidth * 0.31f))
                            }) {
                            if (isDemo) Surface(color = colors.secondaryContainer, contentColor = colors.onSecondaryContainer, shape = RoundedCornerShape(18.dp)) {
                                Column(Modifier.padding(12.dp)) {
                                    Text("SIMULATION · fictional route", fontSize = 11.sp)
                                    Slider(value = (validHeading ?: 0.0).toFloat(), onValueChange = { onHeadingChange(it.toDouble()) }, valueRange = 0f..359f,
                                        modifier = Modifier.semantics { contentDescription = "Demo compass heading" })
                                    Slider(value = demoProgress.toFloat(), onValueChange = { onWalkChange(it.toDouble()) },
                                        modifier = Modifier.semantics { contentDescription = "Demo walking progress" })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (directionsVisible && route != null) ModalBottomSheet(onDismissRequest = { directionsVisible = false },
        containerColor = colors.nearbyPaper, contentColor = colors.onBackground, shape = NearbyTopShape) {
        LazyColumn(Modifier.fillMaxWidth().heightIn(max = 560.dp), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item { NearbySectionTitle("Walking directions", Icons.Default.Route) }
            items(route.instructions) { instruction ->
                NearbyCard {
                    Text("${instruction.text} · ${scanDistance(instruction.distanceMeters)}", Modifier.padding(16.dp))
                }
            }
            item { Text("Routing: FOSSGIS · © OpenStreetMap contributors · ODbL", style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
private fun ArrivalScreen(destination: Restaurant?, demo: Boolean, onFinish: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Surface(color = NearbyForest, shape = CircleShape) {
            Icon(Icons.Default.CheckCircle, null, tint = NearbyGold, modifier = Modifier.padding(28.dp).size(72.dp))
        }
        Spacer(Modifier.height(28.dp))
        Text("Arrive at the restaurant", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, color = colors.nearbyTitle, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Text(destination?.name.orEmpty(), style = MaterialTheme.typography.titleLarge, color = colors.onBackground, textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        Text(if (demo) "Demo arrival · simulated walking" else "GPS indicates you are near the destination. Check the restaurant entrance around you.", color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.height(32.dp))
        Button(onClick = onFinish, modifier = Modifier.fillMaxWidth()) { Text("Back to Home") }
    }
}

@Composable
private fun ScanCameraScene(
    position: GeoPoint?,
    heading: Double?,
    restaurants: List<Restaurant>,
    route: RoutePlan?,
    progress: RouteProgress?,
    isDemo: Boolean,
    busy: Boolean,
    cameraAllowed: Boolean,
    cameraAttempt: Int,
    onCameraError: (String?) -> Unit,
    onCameraReady: (Boolean) -> Unit,
    onSelect: (Restaurant) -> Unit,
    arEnabled: Boolean,
    pathEndsNearby: Boolean,
    searchError: String?,
    searchCompleted: Boolean,
    onArStatus: (String) -> Unit,
    onArUnavailable: () -> Unit,
    markerAreaHeight: androidx.compose.ui.unit.Dp,
    selectedId: String?,
    cameraReady: Boolean,
    cameraError: String?,
    destination: GeoPoint?,
    modifier: Modifier,
) {
    BoxWithConstraints(
        modifier.background(Color(0xFF18332E)),
    ) {
        when {
            isDemo || !cameraAllowed ->
                Image(painterResource(R.drawable.home_restaurant_building), null,
                    modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
                    alpha = if (MaterialTheme.colorScheme.surface.luminance() < .5f) .36f else 1f)
            cameraAllowed && arEnabled && route != null -> ArNavigationPreview(
                if (position != null && heading != null && progress != null && !progress.isOffRoute && !progress.hasArrived && !pathEndsNearby)
                    headingDelta(bearingDegrees(position, progress.targetPoint), heading) else null,
                Modifier.fillMaxSize(), onArStatus, onArUnavailable,
            )
            cameraAllowed -> key(cameraAttempt) { CameraPreview(Modifier.fillMaxSize(), onCameraError, onCameraReady) }
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .08f), Color.Transparent, Color.Black.copy(alpha = .22f)))))
        val status = when {
            isDemo -> "Demo camera"
            arEnabled && route != null -> "3D AR"
            cameraError != null -> "Camera unavailable"
            !cameraAllowed -> "Camera off"
            cameraReady -> "Camera live"
            else -> "Camera starting"
        }
        val live = cameraReady && cameraError == null && cameraAllowed
        if (route == null) Box(Modifier.fillMaxWidth().height(markerAreaHeight).clipToBounds()) {
            CameraReadout(status, live, heading)
            if (position != null && heading != null && (isDemo || (cameraAllowed && cameraError == null))) {
                DiscoveryMarkers(position, heading, restaurants, selectedId, markerAreaHeight, busy, onSelect)
            }
        }
        val hasVisibleMarker = route == null && position != null && heading != null && restaurants.any { projectMarker(bearingDegrees(position, it.location), heading).isVisible }
        val guidance = when {
            searchError != null && route == null && restaurants.isEmpty() -> "Restaurant search could not be completed. Expand the panel for details."
            route != null && position == null -> "Waiting for a fresh GPS location"
            position == null -> if (busy) "Getting your GPS location…" else "A current GPS fix is needed to place restaurant markers."
            route == null && !isDemo && (!cameraAllowed || cameraError != null) -> "Camera unavailable. Swipe up to browse restaurants."
            !isDemo && !cameraAllowed -> "Camera access is unavailable. You can still use the restaurant list."
            progress?.hasArrived == true -> "You’ve arrived"
            pathEndsNearby -> "The mapped path ends nearby. Check the restaurant entrance."
            progress?.isOffRoute == true -> "Off route · recalculate your walking route"
            heading == null -> "A compass heading isn’t available. Use the restaurant list and written walking directions."
            route == null && restaurants.isEmpty() -> if (busy || !searchCompleted) "Finding nearby restaurants…" else "No restaurants found within 1 km"
            route == null && !hasVisibleMarker -> "Turn slowly to find nearby restaurant markers"
            else -> null
        }
        if (route != null) {
            val miniMapSize = minOf(96.dp, maxWidth * .31f, maxHeight * .26f)
            val spacious = maxHeight >= 480.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)
            val rotation = if (!arEnabled && position != null && heading != null && progress != null && guidance == null)
                headingDelta(bearingDegrees(position, progress.targetPoint), heading).toFloat() else null
            Column(Modifier.fillMaxSize().padding(bottom = DiscoveryHandleHeight)) {
                CameraReadout(status, live, heading)
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                    Box(Modifier.weight(1f)) {
                        if (progress != null) Surface(color = NearbyForest, contentColor = Color.White,
                            shape = RoundedCornerShape(22.dp), border = BorderStroke(1.dp, Color.White.copy(alpha = .28f))) {
                            Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.AutoMirrored.Filled.DirectionsWalk, null, Modifier.size(20.dp), tint = NearbyGold)
                                Text("${scanDistance(progress.remainingMeters)} remaining",
                                    fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    WalkingMiniMap(route, position, destination ?: route.points.last(), heading,
                        miniMapSize)
                }
                Box(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
                    if (guidance != null) GuidanceMessage(guidance, position == null)
                    else if (rotation != null) {
                        val arrow: @Composable () -> Unit = {
                            Icon(Icons.Default.Navigation, "Bearing toward the next walking route point", tint = NearbyGold,
                                modifier = Modifier.size(if (spacious) 60.dp else 32.dp).graphicsLayer { rotationZ = rotation })
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            if (spacious) Surface(shape = CircleShape, color = Color(0xDC102F28),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = .45f))) {
                                Box(Modifier.padding(12.dp)) { arrow() }
                            }
                            Surface(color = Color(0xE8103028), shape = RoundedCornerShape(22.dp)) {
                                Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (!spacious) arrow()
                                    Text(progress?.instruction?.text ?: "Follow the walking route",
                                        color = Color.White, fontSize = 17.sp, lineHeight = 23.sp,
                                        fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                                }
                            }
                        }
                    }
                }
                if (spacious) Spacer(Modifier.height(100.dp))
            }
        } else if (guidance != null && markerAreaHeight > 130.dp) {
            Box(Modifier.fillMaxWidth().height(markerAreaHeight).padding(start = 22.dp, end = 22.dp, top = 66.dp, bottom = 8.dp),
                contentAlignment = Alignment.Center) { GuidanceMessage(guidance, position == null) }
        }
        if (route == null && guidance == null && markerAreaHeight > 230.dp && LocalDensity.current.fontScale <= 1.3f) {
            Box(Modifier.fillMaxWidth().height(markerAreaHeight).padding(horizontal = 20.dp, vertical = 12.dp), contentAlignment = Alignment.BottomCenter) {
                Surface(color = Color(0xD9102F28), shape = CircleShape) {
                    Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.ScreenRotation, null, tint = NearbyGold, modifier = Modifier.size(20.dp))
                        Text("Turn slowly to explore", color = Color.White, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun GuidanceMessage(message: String, waitingForLocation: Boolean) {
    Surface(color = Color(0xE8103028), shape = RoundedCornerShape(22.dp)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(if (waitingForLocation) Icons.Default.LocationSearching else Icons.Default.Explore,
                null, tint = NearbyGold, modifier = Modifier.size(26.dp))
            Text(message, color = Color.White, fontSize = 14.sp, lineHeight = 20.sp)
        }
    }
}

internal fun scanDistance(metres: Double): String = if (metres >= 1000.0)
    String.format(Locale.getDefault(), "%.1f km", metres / 1000.0) else "${metres.toInt()} m"
