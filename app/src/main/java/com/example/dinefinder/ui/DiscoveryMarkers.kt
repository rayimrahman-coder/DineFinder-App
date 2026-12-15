package com.example.dinefinder.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.example.dinefinder.core.*
import kotlin.math.roundToInt

/** Packs measured cards above the sheet. Unfitted cards remain available in the list. */
internal fun packDiscoveryMarkers(
    width: Int, height: Int, sizes: List<IntSize>, horizontal: List<Float>,
    top: Int, bottom: Int, margin: Int, gap: Int,
): Map<Int, IntOffset> {
    val available = (height - top - bottom).coerceAtLeast(0)
    val accepted = mutableListOf<Int>()
    var used = 0
    sizes.forEachIndexed { i, size ->
        val needed = size.height + if (accepted.isEmpty()) 0 else gap
        if (size.width <= width - margin * 2 && used + needed <= available) {
            accepted += i; used += needed
        }
    }
    val freeGap = (available - used) / (accepted.size + 1)
    var y = top + freeGap
    return accepted.associateWith { i ->
        val x = margin + ((width - margin * 2 - sizes[i].width) * horizontal[i].coerceIn(0f, 1f)).roundToInt()
        IntOffset(x, y).also { y += sizes[i].height + gap + freeGap }
    }
}

@Composable
internal fun DiscoveryMarkers(
    position: GeoPoint, heading: Double, restaurants: List<Restaurant>,
    selectedId: String?, availableHeight: Dp, busy: Boolean, onSelect: (Restaurant) -> Unit,
) {
    val visible = restaurants.map { it to projectMarker(bearingDegrees(position, it.location), heading) }
        .filter { it.second.isVisible }.take(6)
    SubcomposeLayout(Modifier.fillMaxWidth().height(availableHeight).clipToBounds().testTag("ar_restaurant_markers")) { constraints ->
        val width = minOf(202.dp.roundToPx(), constraints.maxWidth - 32.dp.roundToPx()).coerceAtLeast(1)
        val cards = visible.map { (restaurant, _) ->
            subcompose(restaurant.id) {
                DiscoveryMarker(restaurant, distanceMeters(position, restaurant.location), restaurant.id == selectedId, busy, onSelect)
            }.single().measure(Constraints(minWidth = width, maxWidth = width))
        }
        val placements = packDiscoveryMarkers(constraints.maxWidth, constraints.maxHeight,
            cards.map { IntSize(it.width, it.height) }, visible.map { ((it.second.horizontal + 1) / 2).toFloat() },
            (68.dp * fontScale.coerceAtLeast(1f)).roundToPx(), 64.dp.roundToPx(), 16.dp.roundToPx(), 14.dp.roundToPx())
        layout(constraints.maxWidth, constraints.maxHeight) {
            placements.forEach { (index, offset) -> cards[index].place(offset.x, offset.y) }
        }
    }
}

@Composable
private fun DiscoveryMarker(restaurant: Restaurant, distance: Double, selected: Boolean, busy: Boolean, onSelect: (Restaurant) -> Unit) {
    val ink = if (selected) Color.White else NearbyForest
    val dot = if (selected) NearbyGold else NearbyForest
    Column {
        Surface(selected = selected, onClick = { onSelect(restaurant) }, enabled = !busy,
            color = if (selected) NearbyForest else Color(0xFFFFFCF6), contentColor = ink,
            shape = RoundedCornerShape(19.dp), shadowElevation = 5.dp,
            border = BorderStroke(1.dp, Color.White.copy(alpha = .75f))) {
            Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutletIcon(restaurant, marker = true, highlighted = selected)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(restaurant.name, fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.Bold)
                    Text(scanDistance(distance) + if (restaurant.halalStatus == "Halal") " · Halal" else "",
                        color = if (selected) Color(0xFFD1E9DB) else Color(0xFF50645A),
                        fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium)
                }
                Icon(Icons.Default.ChevronRight, null, Modifier.size(16.dp))
            }
        }
        Canvas(Modifier.fillMaxWidth().height(31.dp)) {
            val point = Offset(center.x, size.height - 9.dp.toPx())
            drawLine(Color.White, Offset(center.x, 0f), point, 2.dp.toPx())
            drawCircle(dot.copy(alpha = .32f), 10.dp.toPx(), point)
            drawCircle(Color.White, 6.dp.toPx(), point)
            drawCircle(dot, 4.dp.toPx(), point)
        }
    }
}
