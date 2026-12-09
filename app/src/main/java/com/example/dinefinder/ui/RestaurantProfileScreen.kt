package com.example.dinefinder.ui

import android.content.Context
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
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

private val ProfileBackground = Color(0xFFF8F5ED)
private val ProfileDivider = Color(0xFFE4DDCE)
private val ProfileHero = Color(0xFF143B2B)
private val ProfileHeroMuted = Color(0xFFC7E6D5)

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
        Surface(Modifier.fillMaxSize().testTag("restaurant_profile"), color = ProfileBackground, contentColor = DiscoveryInk) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    IconButton(onClick = onClose, modifier = Modifier.size(48.dp).background(ProfileBackground, CircleShape)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to restaurants", tint = DiscoveryGreen)
                    }
                    Text("Restaurant details", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = { showImageOptions = true }, enabled = !imageUploading) {
                        Icon(Icons.Default.AddPhotoAlternate, "Share restaurant images", tint = DiscoveryGreen)
                    }
                    OutlinedIconToggleButton(checked = saved, onCheckedChange = {
                        saved = it
                        preferences.edit().putBoolean(restaurant.id, it).apply()
                    }, modifier = Modifier.size(48.dp), border = BorderStroke(1.dp, ProfileDivider)) {
                        Icon(if (saved) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            if (saved) "Remove from saved restaurants" else "Save restaurant", tint = DiscoveryGreen)
                    }
                }
                Column(Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (imageUploading) {
                        LinearProgressIndicator(Modifier.fillMaxWidth(), color = DiscoveryGreen)
                        Text("Uploading image…", modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                    }
                    imageUploadMessage?.let { message ->
                        Text(message, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }, color = DiscoveryMuted)
                    }
                    if (detailsLoading) {
                        LinearProgressIndicator(Modifier.fillMaxWidth(), color = DiscoveryGreen)
                        Text("Loading photo…", color = DiscoveryMuted, fontSize = 14.sp)
                    } else if (detailsError != null) {
                        Surface(color = DiscoveryMint.copy(alpha = .35f), shape = RoundedCornerShape(16.dp)) {
                            Column(Modifier.padding(16.dp)) {
                                Text(detailsError, color = DiscoveryMuted, fontSize = 14.sp, lineHeight = 21.sp)
                                TextButton(onClick = onRetryDetails) { Text("Retry photo", color = DiscoveryGreen) }
                            }
                        }
                    }
                    if (details != null) RestaurantProfilePhoto(restaurant.name, details.photoUrl, imageLoader ?: context.imageLoader)
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth()
                                .restaurantInfoEntrance(transition, delayMillis = 75)
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                restaurant.name,
                                modifier = Modifier.semantics { heading() },
                                style = MaterialTheme.typography.displaySmall,
                                fontFamily = FontFamily.Serif,
                                fontWeight = FontWeight.SemiBold,
                                color = ProfileHero,
                            )
                            distance?.takeIf { it.isFinite() && it >= 0 }?.let {
                                Surface(color = DiscoveryMint, contentColor = DiscoveryGreen, shape = CircleShape) {
                                    Row(
                                        Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.DirectionsWalk, null, Modifier.size(18.dp))
                                        Text("${scanDistance(it)} away", style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                        Column(Modifier.restaurantInfoEntrance(transition, delayMillis = 155)) {
                            HorizontalDivider(color = ProfileDivider)
                            Row(
                                Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                ProfileStat(
                                    "Cuisine",
                                    restaurant.cuisine.ifBlank { "Not provided" },
                                    Icons.Default.Restaurant,
                                    Modifier.weight(1f),
                                )
                                VerticalDivider(Modifier.padding(vertical = 12.dp), color = ProfileDivider)
                                ProfileStat(
                                    "Rating",
                                    if (restaurant.rating > 0) String.format(java.util.Locale.getDefault(), "%.1f / 5", restaurant.rating) else "Not rated",
                                    Icons.Default.Star,
                                    Modifier.weight(1f),
                                )
                            }
                            HorizontalDivider(color = ProfileDivider)
                        }
                        if (menuImageUrls.isNotEmpty()) ProfileInfoCard(
                            "Menu", Icons.Default.MenuBook,
                            modifier = Modifier.restaurantInfoEntrance(transition, delayMillis = 235),
                        ) {
                            RestaurantMenuGallery(menuImageUrls, imageLoader ?: context.imageLoader, menuScroll) { selectedMenuUrl = it }
                        }
                        if (restaurant.description.isNotBlank()) ProfileInfoCard(
                            "About this place", modifier = Modifier.restaurantInfoEntrance(transition, delayMillis = 235),
                        ) {
                            Text(restaurant.description, color = DiscoveryMuted, style = MaterialTheme.typography.bodyLarge)
                        }
                        ProfileInfoCard(
                            "Location", Icons.Default.LocationOn,
                            modifier = Modifier.restaurantInfoEntrance(transition, delayMillis = 315),
                        ) {
                            Text(restaurant.address.ifBlank { "Address not provided" }, color = DiscoveryMuted, style = MaterialTheme.typography.bodyLarge)
                        }
                        if (restaurant.openingHours.isNotBlank()) ProfileInfoCard(
                            "Opening hours", Icons.Default.Schedule,
                            modifier = Modifier.restaurantInfoEntrance(transition, delayMillis = 395),
                        ) {
                            OpeningHoursSchedule(restaurant.openingHours)
                        }
                    }
                }
                Surface(color = ProfileBackground, shadowElevation = 5.dp) {
                    Button(
                        onClick = onNavigate,
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                            .heightIn(min = 64.dp),
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ProfileHero,
                            contentColor = Color.White,
                            disabledContainerColor = DiscoveryMint,
                            disabledContentColor = ProfileHero,
                        ),
                    ) {
                        Box(
                            modifier = Modifier.size(40.dp).background(
                                if (busy) Color.White else DiscoveryMint,
                                RoundedCornerShape(12.dp),
                            ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (busy) {
                                CircularProgressIndicator(Modifier.size(20.dp), color = ProfileHero, strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.AutoMirrored.Filled.DirectionsWalk, null, Modifier.size(24.dp), tint = ProfileHero)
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
                                tint = ProfileHeroMuted,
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
    val lines = remember(openingHours) {
        openingHours.lineSequence().map(String::trim).filter(String::isNotEmpty).toList()
    }
    Column(
        Modifier.fillMaxWidth()
            .background(ProfileBackground, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 4.dp),
    ) {
        lines.forEachIndexed { index, line ->
            if (index > 0) HorizontalDivider(color = DiscoveryBorder)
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
                        color = DiscoveryMuted,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.End,
                    )
                }
            } else {
                Text(
                    line,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    color = DiscoveryMuted,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun ProfileStat(label: String, value: String, icon: ImageVector, modifier: Modifier = Modifier) {
    Column(
        modifier.padding(horizontal = 14.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(icon, null, tint = DiscoveryGreen, modifier = Modifier.size(22.dp))
        Text(label, color = DiscoveryMuted, style = MaterialTheme.typography.labelMedium)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun ProfileInfoCard(
    title: String, icon: ImageVector? = null, modifier: Modifier = Modifier, content: @Composable () -> Unit,
) {
    Surface(modifier = modifier, shape = RoundedCornerShape(20.dp), color = Color.White, contentColor = DiscoveryInk) {
        Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (icon != null) {
                    Box(Modifier.size(36.dp).background(DiscoveryMint, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                        Icon(icon, null, tint = DiscoveryGreen, modifier = Modifier.size(20.dp))
                    }
                }
                Text(title, modifier = Modifier.weight(1f).semantics { heading() }, fontSize = 17.sp, lineHeight = 23.sp, fontWeight = FontWeight.Bold)
            }
            content()
        }
    }
}
