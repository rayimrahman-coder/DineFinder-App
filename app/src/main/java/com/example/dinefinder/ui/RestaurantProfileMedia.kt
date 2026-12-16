package com.example.dinefinder.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.request.ImageRequest

@Composable
internal fun RestaurantProfilePhoto(name: String, url: String?, imageLoader: ImageLoader) {
    var failed by remember(url) { mutableStateOf(false) }
    var loading by remember(url) { mutableStateOf(true) }
    var attempt by remember(url) { mutableIntStateOf(0) }
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    if (url == null) {
        NearbyCard {
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Photo, null, tint = colors.onSurfaceVariant)
                Text("Photo not available", color = colors.onSurfaceVariant, fontSize = 14.sp)
            }
        }
    } else Box(Modifier.fillMaxWidth().height(216.dp).clip(RoundedCornerShape(26.dp)).testTag("restaurant_photo"),
        contentAlignment = Alignment.Center) {
        if (failed) {
            Surface(color = colors.primaryContainer, modifier = Modifier.fillMaxSize()) {
                Column(Modifier.padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(Icons.Default.Photo, null, tint = colors.primary)
                    Text("Photo couldn't be loaded", color = colors.onSurfaceVariant)
                    TextButton(onClick = { attempt++; failed = false; loading = true }) { Text("Retry photo", color = colors.primary) }
                }
            }
        } else key(url, attempt) {
            AsyncImage(model = ImageRequest.Builder(context).data(url).crossfade(true).build(), imageLoader = imageLoader,
                contentDescription = "Photo of $name", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(),
                onLoading = { loading = true }, onSuccess = { loading = false }, onError = { failed = true; loading = false })
        }
        if (loading && !failed) CircularProgressIndicator(Modifier.size(28.dp), color = colors.primary, strokeWidth = 2.dp)
    }
}
