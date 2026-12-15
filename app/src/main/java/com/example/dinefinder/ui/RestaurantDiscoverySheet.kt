package com.example.dinefinder.ui

import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.semantics.heading
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import java.util.Locale
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.example.dinefinder.core.GeoPoint
import com.example.dinefinder.core.Restaurant
import com.example.dinefinder.core.distanceMeters
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal val DiscoveryGreen = Color(0xFF075548)
internal val DiscoveryMint = Color(0xFFD9F4EC)
internal val DiscoveryInk = Color(0xFF101820)
internal val DiscoveryMuted = Color(0xFF606870)
internal val DiscoveryBorder = Color(0xFFE5E9E8)
internal val DiscoveryHandleHeight = 24.dp
internal enum class DiscoverySheetPosition { Collapsed, Half, Expanded }

@Composable
internal fun DiscoveryHeader(title: String, subtitle: String, onBack: () -> Unit, onChecks: () -> Unit) {
    Surface(color = Color.White, contentColor = DiscoveryInk) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, modifier = Modifier.size(44.dp).background(DiscoveryMint.copy(alpha = .6f), CircleShape)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to Home", tint = DiscoveryGreen)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, color = DiscoveryInk, fontSize = 22.sp, lineHeight = 27.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = DiscoveryMuted, fontSize = 14.sp, lineHeight = 19.sp)
            }
            OutlinedIconButton(onClick = onChecks, modifier = Modifier.size(44.dp), border = BorderStroke(1.dp, DiscoveryBorder)) {
                Icon(Icons.Default.VerifiedUser, "Scan checklist", tint = DiscoveryGreen)
            }
        }
    }
}

/** Persistent, three-anchor panel. Dragging and list scrolling share the same state. */
@Composable
internal fun RestaurantDiscoverySheet(
    state: AnchoredDraggableState<DiscoverySheetPosition>,
    offset: Float,
    visibleHeight: Dp,
    collapsed: Boolean,
    restaurants: List<Restaurant>,
    position: GeoPoint?,
    busy: Boolean,
    searchCompleted: Boolean,
    problems: List<String>,
    searchFailed: Boolean,
    onSelect: (Restaurant) -> Unit,
    onRetry: () -> Unit,
    onChecks: () -> Unit,
    showRadar: Boolean,
) {
    val scope = rememberCoroutineScope()
    fun moveTo(value: DiscoverySheetPosition) { scope.launch { state.animateTo(value, tween(240)) } }
    val expanded = state.currentValue == DiscoverySheetPosition.Expanded
    val toggle = { moveTo(when (state.currentValue) {
        DiscoverySheetPosition.Collapsed -> DiscoverySheetPosition.Half
        DiscoverySheetPosition.Half -> DiscoverySheetPosition.Expanded
        DiscoverySheetPosition.Expanded -> DiscoverySheetPosition.Collapsed
    }) }
    val nestedScroll = remember(state) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
                if (source == NestedScrollSource.UserInput && available.y < 0)
                    Offset(0f, state.dispatchRawDelta(available.y)) else Offset.Zero
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
                if (source == NestedScrollSource.UserInput) Offset(0f, state.dispatchRawDelta(available.y)) else Offset.Zero
            override suspend fun onPreFling(available: Velocity): Velocity {
                if (available.y < 0 && state.requireOffset() > 0f) {
                    state.animateTo(DiscoverySheetPosition.Expanded, tween(240))
                    return Velocity(0f, available.y)
                }
                return Velocity.Zero
            }
            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                state.settle(tween(240))
                return Velocity(0f, available.y)
            }
        }
    }
    val count = when {
        searchFailed && restaurants.isEmpty() -> "Search unavailable"
        position == null && restaurants.isEmpty() -> "Locating you…"
        (busy || !searchCompleted) && restaurants.isEmpty() -> "Finding restaurants…"
        restaurants.size == 1 -> "1 place nearby"
        restaurants.isEmpty() -> "No places nearby"
        else -> "${restaurants.size} places nearby"
    }
    val colors = MaterialTheme.colorScheme
    val largeText = LocalDensity.current.fontScale > 1.3f
    Surface(
        Modifier.offset { IntOffset(0, offset.roundToInt()) }.fillMaxWidth().height(visibleHeight)
            .testTag("restaurant_discovery_sheet").semantics {
                stateDescription = state.currentValue.name
                customActions = listOf(
                    CustomAccessibilityAction("Expand restaurants") { moveTo(DiscoverySheetPosition.Expanded); true },
                    CustomAccessibilityAction("Collapse restaurants") { moveTo(DiscoverySheetPosition.Collapsed); true },
                )
            },
        color = colors.nearbyPaper, contentColor = colors.onBackground,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp), shadowElevation = 8.dp,
    ) {
        Column {
            Column(Modifier.fillMaxWidth().anchoredDraggable(state, Orientation.Vertical,
                flingBehavior = AnchoredDraggableDefaults.flingBehavior(state)).testTag("restaurant_sheet_handle")) {
                Box(Modifier.fillMaxWidth().height(DiscoveryHandleHeight).semantics {
                    if (collapsed) {
                        contentDescription = "Expand restaurants"
                        onClick { moveTo(DiscoverySheetPosition.Half); true }
                    }
                }, contentAlignment = Alignment.Center) {
                    Box(Modifier.size(38.dp, 4.dp).background(colors.onSurfaceVariant.copy(alpha = .5f), CircleShape))
                }
                if (!collapsed) Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (showRadar && !largeText) Box(Modifier.size(44.dp).background(colors.primaryContainer, CircleShape),
                        contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Radar, null, Modifier.size(26.dp), tint = colors.onPrimaryContainer)
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(count, Modifier.semantics { heading() }, color = colors.nearbyTitle, fontFamily = FontFamily.Serif,
                            fontSize = if (largeText) 16.sp else if (count.length > 17) 18.sp else 20.sp,
                            lineHeight = if (largeText) 19.sp else 25.sp,
                            fontWeight = FontWeight.Bold)
                        if (!largeText) {
                            val hint = if (restaurants.isNotEmpty() && position != null) "Closest first" else "Within 1 km"
                            Text(hint, color = colors.onSurfaceVariant, fontSize = 13.sp, lineHeight = 18.sp)
                        }
                    }
                    FilledIconButton(onClick = toggle, modifier = Modifier.size(48.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(colors.primary, colors.onPrimary)) {
                        Icon(if (expanded) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
                            if (expanded) "Collapse restaurants" else "Expand restaurants", Modifier.size(27.dp))
                    }
                }
            }
            if (!collapsed) LazyColumn(
                Modifier.weight(1f).fillMaxWidth().nestedScroll(nestedScroll).testTag("nearby_restaurant_list"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (problems.isNotEmpty()) item {
                    Surface(color = Color(0xFFFFF5E5), shape = RoundedCornerShape(14.dp)) {
                        Column(Modifier.padding(12.dp)) {
                            Text(problems.joinToString("\n"), color = Color(0xFF77552D), fontSize = 13.sp)
                            TextButton(onClick = onChecks) { Text("Scan checklist", color = DiscoveryGreen) }
                        }
                    }
                }
                if (restaurants.isEmpty()) item {
                    Column(Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(if (searchFailed) Icons.Default.CloudOff else Icons.Default.TravelExplore,
                            null, Modifier.size(34.dp), tint = colors.primary)
                        Text(when {
                            searchFailed -> "Search failed. Check the error above and retry."
                            position == null -> "Waiting for a fresh GPS fix"
                            busy || !searchCompleted -> "Searching for nearby restaurants…"
                            else -> "No restaurants recorded within 1 km"
                        }, color = colors.onSurfaceVariant, fontSize = 14.sp, lineHeight = 20.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
                items(restaurants, key = { it.id }) { restaurant ->
                    DiscoveryRestaurantRow(restaurant, position?.let { distanceMeters(it, restaurant.location) }, busy, onSelect)
                }
                item {
                    Button(onClick = onRetry, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                        shape = RoundedCornerShape(18.dp)) {
                        Icon(Icons.Default.Refresh, null, Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Refresh location and search")
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoveryRestaurantRow(restaurant: Restaurant, distance: Double?, busy: Boolean, onSelect: (Restaurant) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val largeText = LocalDensity.current.fontScale > 1.3f
    Surface(onClick = { onSelect(restaurant) }, enabled = !busy, color = colors.surface, contentColor = colors.onSurface,
        shape = RoundedCornerShape(22.dp), border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = .55f))) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!largeText) OutletIcon(restaurant)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(restaurant.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 21.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (restaurant.cuisine.isNotBlank()) {
                        Text(restaurant.cuisine, color = colors.onSurfaceVariant, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                    if (restaurant.rating > 0) Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Star, "Rating", Modifier.size(16.dp), tint = Color(0xFFE49A29))
                        Text(String.format(Locale.getDefault(), "%.1f", restaurant.rating),
                            fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                    if (restaurant.halalStatus == "Halal") {
                        Text("Halal", color = colors.primary, fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp, lineHeight = 18.sp)
                    }
                }
                if (restaurant.tags.any { it.equals("Temporarily closed", ignoreCase = true) }) {
                    Text("Temporarily closed", color = colors.error, fontSize = 13.sp, lineHeight = 18.sp)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.AutoMirrored.Filled.DirectionsWalk, null, Modifier.size(15.dp), tint = colors.primary)
                    Text(distance?.let { "${scanDistance(it)} away" } ?: "Distance unavailable",
                        color = colors.primary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp)
                }
            }
            Icon(Icons.Default.ChevronRight, null, tint = colors.onSurfaceVariant, modifier = Modifier.size(20.dp))
        }
    }
}
