package com.example.dinefinder.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.MaterialTheme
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

private val MenuViewerBackground = Color(0xFF101F1B)

@Composable
internal fun RestaurantMenuGallery(
    urls: List<String>,
    imageLoader: ImageLoader,
    scrollState: LazyListState,
    onSelect: (String) -> Unit,
) {
    Text(
        if (urls.size == 1) "1 page" else "${urls.size} pages",
        color = DiscoveryMuted,
        style = MaterialTheme.typography.labelLarge,
    )
    LazyRow(
        modifier = Modifier.fillMaxWidth().testTag("restaurant_menu_gallery"),
        state = scrollState,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        itemsIndexed(urls, key = { _, url -> url }) { index, url ->
            Surface(
                onClick = { onSelect(url) },
                modifier = Modifier.width(146.dp).semantics {
                    contentDescription = "Open menu image ${index + 1}"
                },
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, DiscoveryBorder),
                color = Color.White,
                contentColor = DiscoveryInk,
            ) {
                Column {
                    MenuImage(
                        url, null, imageLoader,
                        Modifier.fillMaxWidth().height(168.dp)
                            .background(Color(0xFFF1F6F1)).padding(8.dp),
                    )
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Page ${index + 1}", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                        Icon(Icons.Default.OpenInFull, null, tint = DiscoveryGreen, modifier = Modifier.width(16.dp))
                    }
                }
            }
        }
    }
}

@Composable
internal fun MenuImageViewer(
    urls: List<String>,
    selectedIndex: Int,
    imageLoader: ImageLoader,
    onSelect: (String) -> Unit,
    onClose: () -> Unit,
) {
    val url = urls[selectedIndex]
    Column(Modifier.fillMaxSize().background(MenuViewerBackground).safeDrawingPadding()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Menu", color = Color.White, style = MaterialTheme.typography.titleLarge)
                Text("Page ${selectedIndex + 1} of ${urls.size}", color = DiscoveryMint,
                    style = MaterialTheme.typography.bodyMedium)
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, "Close menu image", tint = Color.White)
            }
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
        if (urls.size > 1) {
            Row(
                Modifier.fillMaxWidth().padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val controlColors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = DiscoveryMint,
                    contentColor = DiscoveryGreen,
                    disabledContainerColor = Color.White.copy(alpha = 0.12f),
                    disabledContentColor = Color.White.copy(alpha = 0.45f),
                )
                FilledIconButton(
                    onClick = { onSelect(urls[selectedIndex - 1]) },
                    enabled = selectedIndex > 0,
                    colors = controlColors,
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Previous menu page")
                }
                FilledIconButton(
                    onClick = { onSelect(urls[selectedIndex + 1]) },
                    enabled = selectedIndex < urls.lastIndex,
                    colors = controlColors,
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, "Next menu page")
                }
            }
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
