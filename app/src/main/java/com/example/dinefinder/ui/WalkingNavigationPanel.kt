package com.example.dinefinder.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dinefinder.core.RouteProgress
import com.example.dinefinder.device.NavigationSpeechStatus
import com.example.dinefinder.device.NavigationVoiceControls

@Composable
internal fun WalkingNavigationPanel(
    cameraEnabled: Boolean, onCameraToggle: () -> Unit,
    voiceEnabled: Boolean, onVoiceToggle: () -> Unit, voice: NavigationVoiceControls,
    progress: RouteProgress?, busy: Boolean, locationError: String?,
    arEnabled: Boolean, arStatus: String?, onArToggle: () -> Unit, isDemo: Boolean,
    onRecalculate: () -> Unit, onDirections: () -> Unit, onEnd: () -> Unit,
    problems: List<String>, onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    miniMap: @Composable () -> Unit,
    demoControls: @Composable () -> Unit = {},
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    Column(modifier.fillMaxSize().testTag("walking_navigation_panel")
        .verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        NearbyCard {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                NavigationActions {
                    Button(onClick = onCameraToggle, modifier = it, shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer)) {
                        Icon(if (cameraEnabled) Icons.Default.VideocamOff else Icons.Default.Videocam, null, Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (cameraEnabled) "Turn camera off" else "Turn camera on")
                    }
                    Button(onClick = onVoiceToggle, modifier = it, shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary)) {
                        Icon(if (voiceEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff, null, Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (voiceEnabled) "Mute voice" else "Enable voice")
                    }
                }
                Text(when {
                    !voiceEnabled -> "Voice guidance is muted"
                    voice.status == NavigationSpeechStatus.Unavailable -> "Voice unavailable. Enable an English voice in Android text-to-speech settings."
                    voice.status == NavigationSpeechStatus.Starting -> "Preparing voice guidance…"
                    busy -> "Updating route…"
                    !voice.active -> "Voice guidance is paused"
                    else -> "Voice guidance is on · adjust your media volume"
                }, color = colors.onSurfaceVariant, fontSize = 13.sp, lineHeight = 19.sp)
                TextButton(onClick = voice.repeat, enabled = voice.active, colors = ButtonDefaults.textButtonColors(contentColor = colors.primary)) {
                    Icon(Icons.Default.Replay, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Repeat instruction")
                }
                if (voice.status == NavigationSpeechStatus.Unavailable) TextButton(onClick = {
                    val intent = Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (runCatching { context.startActivity(intent) }.isFailure)
                        runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }) { Text("Open speech settings", color = colors.primary) }
            }
        }
        if (!cameraEnabled) {
            Surface(color = colors.primaryContainer, shape = RoundedCornerShape(22.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Camera off · GPS guidance", color = colors.primary, fontWeight = FontWeight.Bold,
                            fontSize = 18.sp, lineHeight = 24.sp)
                        Text("Keep DineFinder open for spoken walking directions.", color = colors.onSurfaceVariant, fontSize = 14.sp, lineHeight = 21.sp)
                    }
                    miniMap()
                }
            }
        }
        NearbyCard {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                NearbySectionTitle("Current instruction", Icons.Default.Navigation)
                Text(if (locationError != null || progress == null) "Waiting for a fresh GPS location"
                    else if (progress.isOffRoute) "Off route · recalculate before continuing"
                    else progress.instruction?.text ?: "Follow the walking route",
                    color = colors.onSurface, fontSize = 20.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold)
                if (progress != null && locationError == null) Text("${scanDistance(progress.remainingMeters)} remaining", color = colors.primary, fontSize = 16.sp)
                if (progress?.isOffRoute == true) Button(onClick = onRecalculate, enabled = !busy,
                    colors = ButtonDefaults.buttonColors(containerColor = colors.primary)) { Text("Recalculate") }
                if (cameraEnabled && !isDemo) {
                    Text(arStatus ?: "GPS + compass guidance", color = colors.onSurfaceVariant, fontSize = 12.sp)
                    TextButton(onClick = onArToggle) { Text(if (arEnabled) "Use compass camera" else "Try local 3D AR", color = colors.primary) }
                }
                NavigationActions {
                    Button(onClick = onDirections, modifier = it, shape = RoundedCornerShape(16.dp)) { Text("Directions") }
                    OutlinedButton(onClick = onEnd, modifier = it, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, colors.outlineVariant)) { Text("End", color = colors.error) }
                }
                Text("Pause to check your surroundings before following a direction.", color = colors.onSurfaceVariant, fontSize = 12.sp, lineHeight = 18.sp)
            }
        }
        demoControls()
        if (problems.isNotEmpty()) Surface(color = colors.errorContainer, shape = RoundedCornerShape(14.dp)) {
            Column(Modifier.padding(12.dp)) {
                Text(problems.joinToString("\n"), color = colors.onErrorContainer, fontSize = 13.sp)
                TextButton(onClick = onRetry, enabled = !busy) { Text("Retry sensors and search", color = colors.onErrorContainer) }
            }
        }
    }
}

@Composable
private fun NavigationActions(content: @Composable (Modifier) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < 280.dp * LocalDensity.current.fontScale) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                content(Modifier.fillMaxWidth().heightIn(min = 48.dp))
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                content(Modifier.weight(1f).heightIn(min = 48.dp))
            }
        }
    }
}
