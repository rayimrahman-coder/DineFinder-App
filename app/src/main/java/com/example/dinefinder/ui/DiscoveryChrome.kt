package com.example.dinefinder.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dinefinder.core.Restaurant
import com.example.dinefinder.core.normalizeAngle
import java.util.Locale
import kotlin.math.roundToInt

internal val NearbyForest = Color(0xFF123F31)
internal val NearbyGold = Color(0xFFFFC567)
internal val ColorScheme.nearbyPaper: Color
    get() = if (surface.luminance() < .5f) background else Color(0xFFFAF7EF)
internal val ColorScheme.nearbyTitle: Color
    get() = if (surface.luminance() < .5f) onSurface else NearbyForest

@Composable
internal fun NearbyHeader(onBack: () -> Unit, onChecks: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val compact = LocalDensity.current.fontScale > 1.3f
    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        FilledIconButton(onClick = onBack, modifier = Modifier.size(48.dp),
            colors = IconButtonDefaults.filledIconButtonColors(colors.surface, colors.nearbyTitle)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to Home")
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Discover nearby", Modifier.semantics { heading() },
                fontSize = if (compact) 18.sp else 23.sp, lineHeight = if (compact) 21.sp else 28.sp,
                fontWeight = FontWeight.Bold, fontFamily = FontFamily.Serif, letterSpacing = (-.5).sp,
                textAlign = TextAlign.Center, color = colors.nearbyTitle)
            if (!compact) Row(verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Default.LocationOn, null, Modifier.size(14.dp), tint = colors.primary)
                Text("Restaurants within 1 km", fontSize = 12.sp, lineHeight = 18.sp, color = colors.onSurfaceVariant)
            }
        }
        FilledIconButton(onClick = onChecks, modifier = Modifier.size(48.dp),
            colors = IconButtonDefaults.filledIconButtonColors(colors.surface, colors.nearbyTitle)) {
            Icon(Icons.Default.VerifiedUser, "Scan checklist")
        }
    }
}

@Composable
internal fun CameraReadout(status: String, live: Boolean, heading: Double?) {
    val compact = LocalDensity.current.fontScale > 1.3f
    Surface(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
        shape = RoundedCornerShape(24.dp), color = Color(0xDC102F28), contentColor = Color.White,
        border = BorderStroke(1.dp, Color.White.copy(alpha = .24f))) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(8.dp).background(if (live) Color(0xFF87E8AC) else NearbyGold, CircleShape))
            Text(status, if (compact || heading == null) Modifier.weight(1f) else Modifier.widthIn(max = 125.dp), fontWeight = FontWeight.Medium,
                fontSize = 12.sp, lineHeight = 16.sp)
            if (heading != null) {
                val degrees = normalizeAngle(heading).roundToInt() % 360
                val direction = compassPoints[((degrees + 22) / 45) % 8]
                if (!compact) HeadingTicks(degrees, Modifier.weight(1f)) else Spacer(Modifier.width(2.dp))
                Icon(Icons.Default.Navigation, null,
                    Modifier.size(17.dp).graphicsLayer { rotationZ = -heading.toFloat() }, tint = NearbyGold)
                Text("$direction  $degrees°", Modifier.widthIn(min = 54.dp * LocalDensity.current.fontScale),
                    textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp)
            } else {
                Text("No heading", color = NearbyGold, fontSize = 12.sp, lineHeight = 16.sp)
            }
        }
    }
}

private val compassPoints = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")

@Composable
private fun HeadingTicks(degrees: Int, modifier: Modifier) {
    // The amber index stays still as the five-degree graduations pass underneath.
    Canvas(modifier.height(16.dp)) {
        val step = 7.dp.toPx()
        val middle = degrees / 5
        val extent = (center.x / step).toInt() + 1
        for (tick in (middle - extent)..(middle + extent)) {
            val x = center.x + (tick - degrees / 5f) * step
            if (x !in 0f..size.width || kotlin.math.abs(x - center.x) < 3.dp.toPx()) continue
            val half = if (tick % 3 == 0) 5.dp.toPx() else 2.5.dp.toPx()
            val opacity = (1f - kotlin.math.abs(x - center.x) / center.x) * .8f
            drawLine(Color.White.copy(alpha = opacity), Offset(x, center.y - half), Offset(x, center.y + half),
                strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round)
        }
        drawLine(NearbyGold, Offset(center.x, 1.dp.toPx()), Offset(center.x, size.height - 1.dp.toPx()),
            strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    }
}

@Composable
internal fun OutletIcon(restaurant: Restaurant, marker: Boolean = false, highlighted: Boolean = false) {
    val (symbol, background, ink) = remember(restaurant.cuisine) {
        val cuisine = restaurant.cuisine.lowercase(Locale.ROOT)
        when {
            "cafe" in cuisine || "café" in cuisine || "coffee" in cuisine ->
                Triple(Icons.Default.LocalCafe, Color(0xFFF9E7CD), Color(0xFF874D23))
            "bakery" in cuisine || "dessert" in cuisine ->
                Triple(Icons.Default.BakeryDining, Color(0xFFFBE0D6), Color(0xFF9A4735))
            "food court" in cuisine || "hawker" in cuisine ->
                Triple(Icons.Default.Storefront, Color(0xFFDCEDE2), NearbyForest)
            "pizza" in cuisine || "italian" in cuisine ->
                Triple(Icons.Default.LocalPizza, Color(0xFFFFE1CE), Color(0xFF9F4928))
            "noodle" in cuisine || "japanese" in cuisine ->
                Triple(Icons.Default.RamenDining, Color(0xFFF9E7CD), Color(0xFF874D23))
            else -> Triple(Icons.Default.Restaurant, Color(0xFFDCECEB), Color(0xFF175854))
        }
    }
    Box(Modifier.size(if (marker) 36.dp else 50.dp)
        .background(if (highlighted) NearbyGold else background, if (marker) CircleShape else RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center) {
        Icon(symbol, null, Modifier.size(if (marker) 21.dp else 27.dp), tint = if (highlighted) NearbyForest else ink)
    }
}
