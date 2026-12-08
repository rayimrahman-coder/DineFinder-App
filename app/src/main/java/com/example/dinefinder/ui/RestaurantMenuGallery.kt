package com.example.dinefinder.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil.ImageLoader
import coil.compose.AsyncImage

@Composable
internal fun RestaurantMenuGallery(urls: List<String>, imageLoader: ImageLoader, onSelect: (String) -> Unit) {
    LazyRow(Modifier.fillMaxWidth().testTag("restaurant_menu_gallery"), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        itemsIndexed(urls, key = { _, url -> url }) { index, url ->
            Surface(
                onClick = { onSelect(url) },
                modifier = Modifier.width(148.dp).height(168.dp).semantics {
                    contentDescription = "Open menu image ${index + 1}"
                },
                shape = RoundedCornerShape(14.dp),
                color = DiscoveryMint,
            ) {
                MenuImage(url, null, imageLoader, Modifier.fillMaxSize().padding(4.dp))
            }
        }
    }
}

@Composable
internal fun MenuImageViewer(url: String, imageLoader: ImageLoader, onClose: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Color(0xFF101820)).safeDrawingPadding()) {
        IconButton(onClick = onClose, modifier = Modifier.align(Alignment.End)) {
            Icon(Icons.Default.Close, "Close menu image", tint = Color.White)
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().clipToBounds()) {
            var scale by remember(url) { mutableFloatStateOf(1f) }
            var offset by remember(url) { mutableStateOf(Offset.Zero) }
            val density = LocalDensity.current
            val width = with(density) { maxWidth.toPx() }
            val height = with(density) { maxHeight.toPx() }
            val transform = rememberTransformableState { zoom, pan, _ ->
                scale = (scale * zoom).coerceIn(1f, 4f)
                val limitX = width * (scale - 1f) / 2f
                val limitY = height * (scale - 1f) / 2f
                offset = Offset(
                    (offset.x + pan.x).coerceIn(-limitX, limitX),
                    (offset.y + pan.y).coerceIn(-limitY, limitY),
                )
            }
            MenuImage(
                url, "Menu image", imageLoader,
                Modifier.fillMaxSize().transformable(transform).graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
                tint = Color.White,
            )
        }
    }
}

@Composable
private fun MenuImage(
    url: String, description: String?, imageLoader: ImageLoader, modifier: Modifier, tint: Color = DiscoveryGreen,
) {
    var loading by remember(url) { mutableStateOf(true) }
    var failed by remember(url) { mutableStateOf(false) }
    Box(modifier, contentAlignment = Alignment.Center) {
        AsyncImage(
            model = url,
            contentDescription = description,
            imageLoader = imageLoader,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit,
            onLoading = { loading = true },
            onSuccess = { loading = false },
            onError = { loading = false; failed = true },
        )
        if (loading) CircularProgressIndicator(Modifier.width(24.dp).height(24.dp), color = tint, strokeWidth = 2.dp)
        if (failed) Text("Menu image unavailable", color = tint)
    }
}
