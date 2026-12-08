package com.example.dinefinder.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.dinefinder.core.GeoPoint
import com.example.dinefinder.core.RoutePlan
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.sin

@Composable
internal fun WalkingMiniMap(
    route: RoutePlan,
    position: GeoPoint?,
    destination: GeoPoint,
    heading: Double?,
    diameter: Dp,
    modifier: Modifier = Modifier,
) {
    val viewport = remember(route, position, destination) { miniMapViewport(route.points, position, destination) }
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val locationBlue = Color(0xFF176DE2)
    val facing = heading?.takeIf { it.isFinite() }?.let { (it % 360).toFloat() }
    val orientation = if (facing == null) "north up" else "heading up"
    val counterRotation = facing ?: 0f
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            modifier = Modifier.size(diameter).semantics {
                contentDescription = if (position == null) "Walking route mini-map, $orientation, waiting for GPS"
                    else "Walking route mini-map, $orientation, showing current position and destination"
            },
            shape = CircleShape,
            color = Color(0xFFEAF2EB),
            border = BorderStroke(2.dp, Color.White),
            shadowElevation = 4.dp,
        ) {
            Box(
                Modifier.size(diameter).clip(CircleShape).graphicsLayer { rotationZ = -counterRotation },
            ) {
                if (!route.isDemo) {
                    val zoom = floor(log2(1 / viewport.span)).toInt().coerceIn(0, 19)
                    val tileCount = 1 shl zoom
                    val tileWorldSize = 1.0 / tileCount
                    val tileSize = diameter * (tileWorldSize / viewport.span).toFloat()
                    val firstX = floor(viewport.left * tileCount).toInt()
                    val lastX = ceil((viewport.left + viewport.span) * tileCount).toInt() - 1
                    val firstY = floor(viewport.top * tileCount).toInt().coerceAtLeast(0)
                    val lastY = (ceil((viewport.top + viewport.span) * tileCount).toInt() - 1)
                        .coerceAtMost(tileCount - 1)
                    for (y in firstY..lastY) {
                        for (x in firstX..lastX) {
                            val wrappedX = Math.floorMod(x, tileCount)
                            key(zoom, x, y) {
                                val request = remember(context, zoom, wrappedX, y) {
                                    ImageRequest.Builder(context)
                                        .data("https://tile.openstreetmap.org/$zoom/$wrappedX/$y.png")
                                        .setHeader("User-Agent", "DineFinder Android (https://github.com/rayimrahman-coder/DineFinder-App)")
                                        .size(256)
                                        .build()
                                }
                                val offset = viewport.offset(MapPoint(x * tileWorldSize, y * tileWorldSize))
                                AsyncImage(
                                    model = request,
                                    contentDescription = null,
                                    modifier = Modifier.offset(diameter * offset.x, diameter * offset.y)
                                        .wrapContentSize(Alignment.TopStart, unbounded = true).size(tileSize),
                                    contentScale = ContentScale.FillBounds,
                                    alpha = 0.72f,
                                )
                            }
                        }
                    }
                }
                Canvas(Modifier.matchParentSize()) {
                    val path = Path()
                    viewport.route.forEachIndexed { index, point ->
                        val offset = viewport.offset(point) * size.width
                        if (index == 0) path.moveTo(offset.x, offset.y) else path.lineTo(offset.x, offset.y)
                    }
                    drawPath(path, Color.White, style = Stroke(5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    drawPath(path, DiscoveryGreen, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                val pin = viewport.offset(viewport.destination)
                Icon(
                    Icons.Default.LocationOn, null, tint = DiscoveryGreen,
                    modifier = Modifier.offset(diameter * pin.x - 8.dp, diameter * pin.y - 14.dp)
                        .size(16.dp).graphicsLayer {
                            transformOrigin = TransformOrigin(0.5f, 0.875f)
                            rotationZ = counterRotation
                        },
                )
                viewport.position?.let { point ->
                    val offset = viewport.offset(point)
                    Box(
                        Modifier.offset(diameter * offset.x - 6.dp, diameter * offset.y - 6.dp)
                            .size(12.dp).background(Color.White, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (facing == null) Box(Modifier.size(8.dp).background(locationBlue, CircleShape))
                        else Icon(Icons.Default.Navigation, null, tint = locationBlue,
                            modifier = Modifier.size(10.dp).graphicsLayer { rotationZ = counterRotation })
                    }
                }
                Text(
                    "N",
                    Modifier.align(Alignment.TopCenter).padding(top = 4.dp)
                        .graphicsLayer { rotationZ = counterRotation },
                    fontSize = 9.sp, lineHeight = 10.sp, color = DiscoveryInk,
                )
            }
        }
        if (!route.isDemo) {
            Text(
                "© OpenStreetMap",
                modifier = Modifier.padding(top = 2.dp).clip(CircleShape)
                    .background(Color.White).clickable { uriHandler.openUri("https://www.openstreetmap.org/copyright") }
                    .padding(horizontal = 5.dp, vertical = 1.dp),
                color = DiscoveryInk, fontSize = 9.sp, lineHeight = 12.sp,
            )
        }
    }
}

private data class MapPoint(val x: Double, val y: Double)

private data class MiniMapViewport(
    val route: List<MapPoint>,
    val position: MapPoint?,
    val destination: MapPoint,
    val left: Double,
    val top: Double,
    val span: Double,
) {
    fun offset(point: MapPoint) = Offset(((point.x - left) / span).toFloat(), ((point.y - top) / span).toFloat())
}

private fun miniMapViewport(route: List<GeoPoint>, position: GeoPoint?, destination: GeoPoint): MiniMapViewport {
    val referenceLongitude = route.first().longitude
    fun project(point: GeoPoint): MapPoint {
        val longitudeDelta = (point.longitude - referenceLongitude + 540.0) % 360.0 - 180.0
        val latitudeSine = sin(Math.toRadians(point.latitude.coerceIn(-85.05112878, 85.05112878)))
        return MapPoint(
            (referenceLongitude + longitudeDelta + 180.0) / 360.0,
            0.5 - ln((1 + latitudeSine) / (1 - latitudeSine)) / (4 * PI),
        )
    }
    val path = route.map(::project)
    val current = position?.let(::project)
    val pin = project(destination)
    val points = path + pin + listOfNotNull(current)
    val left = points.minOf { it.x }
    val right = points.maxOf { it.x }
    val top = points.minOf { it.y }
    val bottom = points.maxOf { it.y }
    val span = (hypot(right - left, bottom - top) / 0.64).coerceIn(0.000003, 1.0)
    return MiniMapViewport(path, current, pin, (left + right - span) / 2, (top + bottom - span) / 2, span)
}
