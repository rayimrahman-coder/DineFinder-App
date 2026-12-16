package com.example.dinefinder.ui

import android.content.Context
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.ImageLoader
import coil.imageLoader
import com.example.dinefinder.core.RestaurantProfileDetails
import com.example.dinefinder.core.Restaurant

/** Restaurant information stays separate from the GPS coordinates used for routing. */
@Composable
internal fun RestaurantProfileScreen(
    restaurant: Restaurant,
    distance: Double?,
    busy: Boolean,
    onClose: () -> Unit,
    onNavigate: () -> Unit,
    details: RestaurantProfileDetails? = null,
    detailsLoading: Boolean = false,
    detailsError: String? = null,
    onRetryDetails: () -> Unit = {},
    imageLoader: ImageLoader? = null,
    onAddImage: ((Boolean) -> Unit)? = null,
    imageUploading: Boolean = false,
    imageUploadMessage: String? = null,
    imageUploadUnavailableReason: String = "Switch from guest mode to a signed-in account to add images.",
) {
    val context = LocalContext.current
    val preferences = remember(context) { context.getSharedPreferences("dinefinder_saved_restaurants", Context.MODE_PRIVATE) }
    var saved by remember(restaurant.id) { mutableStateOf(preferences.getBoolean(restaurant.id, false)) }
    val scroll = rememberScrollState()
    val menuScroll = rememberLazyListState()
    val menuImageUrls = details?.menuImageUrls.orEmpty()
    var selectedMenuUrl by rememberSaveable(restaurant.id) { mutableStateOf<String?>(null) }
    var showImageOptions by rememberSaveable(restaurant.id) { mutableStateOf(false) }
    val selectedMenuIndex = menuImageUrls.indexOf(selectedMenuUrl)
    Dialog(
        onDismissRequest = { if (selectedMenuIndex >= 0) selectedMenuUrl = null else onClose() },
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        val entrance = remember(restaurant.id) { MutableTransitionState(false).apply { targetState = true } }
        val transition = rememberTransition(entrance, label = "Restaurant details entrance")
        if (selectedMenuIndex >= 0) {
            MenuImageViewer(
                menuImageUrls, selectedMenuIndex, imageLoader ?: context.imageLoader,
                onSelect = { selectedMenuUrl = it }, onClose = { selectedMenuUrl = null },
            )
            return@Dialog
        }
        val colors = MaterialTheme.colorScheme
        Surface(Modifier.fillMaxSize().testTag("restaurant_profile"), color = colors.nearbyPaper, contentColor = colors.onBackground) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                NearbyHeader("Restaurant details", distance?.takeIf { it.isFinite() && it >= 0 }?.let { "${scanDistance(it)} away" },
                    onClose, "Back to restaurants", Icons.AutoMirrored.Filled.DirectionsWalk) {
                    FilledIconToggleButton(checked = saved, onCheckedChange = {
                        saved = it
                        preferences.edit().putBoolean(restaurant.id, it).apply()
                    }, modifier = Modifier.size(48.dp), colors = IconButtonDefaults.filledIconToggleButtonColors(
                        containerColor = colors.surface, contentColor = colors.nearbyTitle,
                        checkedContainerColor = NearbyForest, checkedContentColor = NearbyGold)) {
                        Icon(if (saved) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            if (saved) "Remove from saved restaurants" else "Save restaurant")
                    }
                }
                Column(Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = 16.dp).padding(bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (imageUploading) {
                        LinearProgressIndicator(Modifier.fillMaxWidth(), color = colors.primary)
                        Text("Uploading image…", modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    }
                    imageUploadMessage?.let { message ->
                        Text(message, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = colors.onSurfaceVariant)
                    }
                    if (detailsLoading) {
                        LinearProgressIndicator(Modifier.fillMaxWidth(), color = colors.primary)
                        Text("Loading photo…", color = colors.onSurfaceVariant, fontSize = 14.sp)
                    } else if (detailsError != null) {
                        Surface(color = colors.primaryContainer, shape = RoundedCornerShape(16.dp)) {
                            Column(Modifier.padding(16.dp)) {
                                Text(detailsError, color = colors.onSurfaceVariant, fontSize = 14.sp, lineHeight = 21.sp)
                                TextButton(onClick = onRetryDetails) { Text("Retry photo", color = colors.primary) }
                            }
                        }
                    }
                    if (details != null) RestaurantProfilePhoto(restaurant.name, details.photoUrl, imageLoader ?: context.imageLoader)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(Modifier.fillMaxWidth().restaurantInfoEntrance(transition, delayMillis = 75)
                            .padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(restaurant.name, Modifier.weight(1f).semantics { heading() },
                                fontSize = 28.sp, lineHeight = 34.sp, fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.Bold, color = colors.nearbyTitle)
                            NearbyIconButton({ showImageOptions = true }, Icons.Default.AddPhotoAlternate,
                                "Share restaurant images", enabled = !imageUploading)
                        }
                        NearbyCard(Modifier.restaurantInfoEntrance(transition, delayMillis = 155)) {
                            val cuisine = restaurant.cuisine.ifBlank { "Not provided" }
                            val rating = if (restaurant.rating > 0)
                                String.format(java.util.Locale.getDefault(), "%.1f / 5", restaurant.rating) else "Not rated"
                            if (LocalDensity.current.fontScale > 1.3f) {
                                Column {
                                    ProfileStat("Cuisine", cuisine, Icons.Default.Restaurant)
                                    ProfileStat("Rating", rating, Icons.Default.Star)
                                }
                            } else Row(Modifier.height(IntrinsicSize.Min)) {
                                ProfileStat("Cuisine", cuisine, Icons.Default.Restaurant, Modifier.weight(1f))
                                VerticalDivider(Modifier.padding(vertical = 14.dp), color = colors.outlineVariant)
                                ProfileStat("Rating", rating, Icons.Default.Star, Modifier.weight(1f))
                            }
                        }
                        if (menuImageUrls.isNotEmpty()) ProfileInfoCard(
                            "Menu", Icons.AutoMirrored.Filled.MenuBook,
                            modifier = Modifier.restaurantInfoEntrance(transition, delayMillis = 235),
                        ) {
                            RestaurantMenuGallery(menuImageUrls, imageLoader ?: context.imageLoader, menuScroll) { selectedMenuUrl = it }
                        }
                        if (restaurant.description.isNotBlank()) ProfileInfoCard(
                            "About this place", modifier = Modifier.restaurantInfoEntrance(transition, delayMillis = 235),
                        ) {
                            Text(restaurant.description, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                        }
                        ProfileInfoCard(
                            "Location", Icons.Default.LocationOn,
                            modifier = Modifier.restaurantInfoEntrance(transition, delayMillis = 315),
                        ) {
                            Text(restaurant.address.ifBlank { "Address not provided" }, color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                        }
                        if (restaurant.openingHours.isNotBlank()) ProfileInfoCard(
                            "Opening hours", Icons.Default.Schedule,
                            modifier = Modifier.restaurantInfoEntrance(transition, delayMillis = 395),
                        ) {
                            OpeningHoursSchedule(restaurant.openingHours)
                        }
                    }
                }
                Surface(color = colors.nearbyPaper, shadowElevation = 5.dp) {
                    Button(
                        onClick = onNavigate,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .heightIn(min = 64.dp),
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NearbyForest, contentColor = Color.White,
                            disabledContainerColor = colors.primaryContainer,
                            disabledContentColor = colors.onPrimaryContainer,
                        ),
                    ) {
                        Box(
                            modifier = Modifier.size(40.dp).background(
                                if (busy) colors.surface else NearbyGold,
                                CircleShape,
                            ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (busy) {
                                CircularProgressIndicator(Modifier.size(20.dp), color = colors.primary, strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.AutoMirrored.Filled.DirectionsWalk, null, Modifier.size(24.dp), tint = NearbyForest)
                            }
                        }
                        Text(
                            if (busy) "Finding walking route…" else "Start walking navigation",
                            modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        if (!busy) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = NearbyGold,
                            )
                        }
                    }
                }
            }
        }
    }
    if (showImageOptions) AlertDialog(
        onDismissRequest = { showImageOptions = false },
        title = { Text("Share restaurant images") },
        text = {
            if (onAddImage == null) {
                Text(imageUploadUnavailableReason)
            } else {
                Column {
                    Text("Uploaded images are visible to other users.")
                    TextButton(onClick = { showImageOptions = false; onAddImage(false) }) {
                        Text("Add restaurant photo")
                    }
                    TextButton(onClick = { showImageOptions = false; onAddImage(true) }) {
                        Text("Add menu image")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { showImageOptions = false }) { Text("Close") }
        },
    )
}

@Composable
private fun Modifier.restaurantInfoEntrance(transition: Transition<Boolean>, delayMillis: Int): Modifier {
    val fraction = transition.animateFloat(
        transitionSpec = { tween(durationMillis = 360, delayMillis = delayMillis) },
        label = "Section reveal",
    ) { visible -> if (visible) 1f else 0f }
    return graphicsLayer {
        alpha = fraction.value
        translationY = (1f - fraction.value) * 18.dp.toPx()
    }
}

private val openingHoursDays = setOf(
    "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday",
)

@Composable
private fun OpeningHoursSchedule(openingHours: String) {
    val colors = MaterialTheme.colorScheme
    val lines = remember(openingHours) {
        openingHours.lineSequence().map(String::trim).filter(String::isNotEmpty).toList()
    }
    Column(
        Modifier.fillMaxWidth()
            .background(colors.nearbyPaper, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        lines.forEachIndexed { index, line ->
            if (index > 0) HorizontalDivider(color = colors.outlineVariant)
            val day = line.substringBefore(':').trim()
            val hours = line.substringAfter(':', "").trim()
            if (hours.isNotEmpty() && openingHoursDays.any { it.equals(day, ignoreCase = true) }) {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        day,
                        modifier = Modifier.weight(1f).alignByBaseline(),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        hours,
                        modifier = Modifier.weight(1.65f).alignByBaseline(),
                        color = colors.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.End,
                    )
                }
            } else {
                Text(
                    line,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun ProfileStat(label: String, value: String, icon: ImageVector, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Row(modifier.padding(horizontal = 14.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val star = icon == Icons.Default.Star
        Box(Modifier.size(34.dp).background(if (star) NearbyGold else colors.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = if (star) NearbyForest else colors.onPrimaryContainer, modifier = Modifier.size(19.dp))
        }
        Column {
            Text(label, color = colors.onSurfaceVariant, fontSize = 12.sp, lineHeight = 17.sp)
            Text(value, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ProfileInfoCard(
    title: String, icon: ImageVector = Icons.Default.Info, modifier: Modifier = Modifier, content: @Composable () -> Unit,
) {
    NearbyCard(modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            NearbySectionTitle(title, icon)
            content()
        }
    }
}
