package com.example.dinefinder

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.dinefinder.settings.ProfilePhotoStore
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.BakeryDining
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalPizza
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.dinefinder.settings.SettingsScreen
import com.example.dinefinder.settings.ApiKeyStore
import com.example.dinefinder.settings.HelpScreen
import com.example.dinefinder.settings.UserPreferences
import com.example.dinefinder.ui.theme.DineFinderTheme
import com.example.dinefinder.ui.UserProfileAvatar
import com.example.dinefinder.ui.WelcomeScreen
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

private enum class AppScreen { SIGN_IN, HOME, PROFILE, SETTINGS, HELP }

class MainActivity : ComponentActivity() {
    private val preferences by lazy { UserPreferences(this) }
    private val photoStore by lazy { ProfilePhotoStore(this) }
    private val apiKeyStore by lazy { ApiKeyStore(this) }
    private var settingsRequested by mutableStateOf(false)
    private var returnToNavigation by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        settingsRequested = savedInstanceState?.getBoolean("settings_requested")
            ?: intent.getBooleanExtra("open_settings", false)
        returnToNavigation = savedInstanceState?.getBoolean("return_to_navigation")
            ?: intent.getBooleanExtra("return_to_navigation", false)
        intent.removeExtra("open_settings")
        intent.removeExtra("return_to_navigation")
        enableEdgeToEdge()

        setContent {
            val appViewModel: AppViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
            // A remembered email is a display preference, never proof of authentication.
            var email by remember {
                mutableStateOf(appViewModel.state.account?.email
                    ?: preferences.currentEmail().takeIf { it == "guest@dinefinder.local" }.orEmpty())
            }
            var name by remember { mutableStateOf(preferences.userName(email)) }
            var darkMode by remember { mutableStateOf(preferences.isDarkMode()) }
            var apiKey by remember { mutableStateOf(apiKeyStore.apiKey()) }
            var photoPath by remember(email) { mutableStateOf(photoStore.photoPath(email)) }
            var photoBusy by remember { mutableStateOf(false) }
            var photoError by remember(email) { mutableStateOf<String?>(null) }
            var photoAccount by rememberSaveable { mutableStateOf("") }
            val photoScope = rememberCoroutineScope()
            val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
                val selectedAccount = photoAccount
                if (uri != null && selectedAccount == email && selectedAccount.isNotBlank()) photoScope.launch {
                    photoBusy = true
                    photoError = null
                    try {
                        val path = withContext(Dispatchers.IO) { photoStore.save(selectedAccount, uri) }
                        if (email == selectedAccount) photoPath = path
                    } catch (cancelled: kotlinx.coroutines.CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        if (email == selectedAccount) photoError = "Photo couldn’t be saved. Choose a JPG, PNG or WebP image under 16 MB."
                    } finally { photoBusy = false }
                }
            }

            SideEffect {
                val barStyle = if (darkMode && !appViewModel.state.scan) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }
            DineFinderTheme(darkTheme = darkMode) {
                var screen by rememberSaveable {
                    mutableStateOf(
                        if (email.isBlank()) AppScreen.SIGN_IN else AppScreen.HOME
                    )
                }
                LaunchedEffect(email) {
                    if (email.isBlank()) screen = AppScreen.SIGN_IN
                }
                var helpReturnScreen by rememberSaveable { mutableStateOf(AppScreen.PROFILE) }
                DisposableEffect(lifecycle) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            val savedEmail = appViewModel.state.account?.email
                                ?: preferences.currentEmail().takeIf { it == "guest@dinefinder.local" }.orEmpty()
                            if (email != savedEmail) {
                                screen = if (savedEmail.isBlank()) AppScreen.SIGN_IN else AppScreen.HOME
                            }
                            email = savedEmail
                            name = preferences.userName(savedEmail)
                            darkMode = preferences.isDarkMode()
                            apiKey = apiKeyStore.apiKey()
                        }
                    }
                    lifecycle.addObserver(observer)
                    onDispose { lifecycle.removeObserver(observer) }
                }
                LaunchedEffect(settingsRequested, email) {
                    if (settingsRequested && email.isNotBlank()) {
                        screen = AppScreen.SETTINGS
                        settingsRequested = false
                    }
                }
                BackHandler(enabled = !appViewModel.state.scan && screen in listOf(AppScreen.PROFILE, AppScreen.SETTINGS, AppScreen.HELP)) {
                    when (screen) {
                        AppScreen.HELP -> screen = helpReturnScreen
                        AppScreen.SETTINGS -> if (returnToNavigation) finish() else screen = AppScreen.PROFILE
                        else -> screen = AppScreen.HOME
                    }
                }

                LaunchedEffect(appViewModel.state.account) {
                    if (appViewModel.state.account != null) {
                        val authEmail = appViewModel.state.account!!.email
                        preferences.signIn(authEmail)
                        email = authEmail
                        name = preferences.userName(authEmail)
                        screen = AppScreen.HOME
                    }
                }

                if (!appViewModel.state.scan) when (screen) {
                    AppScreen.SIGN_IN -> WelcomeScreen(
                        busy = appViewModel.state.authBusy,
                        message = appViewModel.state.message,
                        onAuthenticate = { enteredEmail, password, create ->
                            appViewModel.authenticate(enteredEmail, password, create)
                        },
                        onGuest = {
                            appViewModel.enterGuest()
                            email = "guest@dinefinder.local"
                            preferences.signIn(email)
                            name = preferences.userName(email)
                            screen = AppScreen.HOME
                        }
                    )

                    AppScreen.HOME -> MainScaffold(
                        selectedTab = AppScreen.HOME,
                        onHome = { screen = AppScreen.HOME },
                        onProfile = { screen = AppScreen.PROFILE }
                    ) { paddingValues ->
                        HomeScreen(
                            name = name,
                            photoPath = photoPath,
                            onProfile = { screen = AppScreen.PROFILE },
                            onScan = {
                                if (appViewModel.state.account == null) appViewModel.enterGuest()
                                appViewModel.requestScan()
                            },
                            contentPadding = paddingValues
                        )
                    }

                    AppScreen.PROFILE -> MainScaffold(
                        selectedTab = AppScreen.PROFILE,
                        onHome = { screen = AppScreen.HOME },
                        onProfile = { screen = AppScreen.PROFILE }
                    ) { paddingValues ->
                        ProfileScreen(
                            email = email,
                            name = name,
                            onSettings = { screen = AppScreen.SETTINGS },
                            onHelp = {
                                helpReturnScreen = AppScreen.PROFILE
                                screen = AppScreen.HELP
                            },
                            onLogout = {
                                appViewModel.logout()
                                preferences.signOut()
                                email = ""
                                name = preferences.userName(email)
                                screen = AppScreen.SIGN_IN
                            },
                            modifier = Modifier.padding(paddingValues),
                            photoPath = photoPath
                        )
                    }

                    AppScreen.SETTINGS -> SettingsScreen(
                        userName = name,
                        photoPath = photoPath,
                        photoBusy = photoBusy,
                        photoError = photoError,
                        onChangePhoto = {
                            photoAccount = email
                            photoError = null
                            runCatching { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                                .onFailure { photoError = "Photo picker unavailable. Please try again." }
                        },
                        onRemovePhoto = {
                            val selectedAccount = email
                            photoScope.launch {
                                photoBusy = true
                                photoError = null
                                try {
                                    withContext(Dispatchers.IO) { photoStore.remove(selectedAccount) }
                                    if (email == selectedAccount) photoPath = null
                                } catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled
                                } catch (_: Exception) { photoError = "Photo couldn’t be removed. Please try again."
                                } finally { photoBusy = false }
                            }
                        },
                        darkMode = darkMode,
                        onBack = { if (returnToNavigation) finish() else screen = AppScreen.PROFILE },
                        onSaveUserName = { enteredName ->
                            val error = preferences.saveUserName(email, enteredName)
                            if (error == null) {
                                name = preferences.userName(email)
                                Toast.makeText(this, R.string.settings_username_saved, Toast.LENGTH_SHORT).show()
                            }
                            error
                        },
                        onDarkModeChange = { enabled ->
                            preferences.setDarkMode(enabled)
                            darkMode = enabled
                        },
                        showApiKeySettings = false,
                        apiKey = apiKey,
                        onSaveApiKey = { enteredKey ->
                            val error = apiKeyStore.saveApiKey(enteredKey)
                            if (error == null) {
                                apiKey = apiKeyStore.apiKey()
                                Toast.makeText(this, R.string.settings_api_key_saved, Toast.LENGTH_SHORT).show()
                            }
                            error
                        },
                        onClearApiKey = {
                            val error = apiKeyStore.clearApiKey()
                            if (error == null) {
                                apiKey = ""
                                Toast.makeText(this, R.string.settings_api_key_removed, Toast.LENGTH_SHORT).show()
                            }
                            error
                        },
                        onApiKeyHelp = {
                            helpReturnScreen = AppScreen.SETTINGS
                            screen = AppScreen.HELP
                        },
                        backLabel = if (returnToNavigation) getString(R.string.settings_back_to_navigation) else null
                    )

                    AppScreen.HELP -> HelpScreen(
                        onBack = { screen = helpReturnScreen },
                        onOpenSettings = { screen = AppScreen.SETTINGS }
                    )
                }
                SupabaseDiscoveryFlow(appViewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra("open_settings", false)) {
            settingsRequested = true
            returnToNavigation = intent.getBooleanExtra("return_to_navigation", false)
            intent.removeExtra("open_settings")
            intent.removeExtra("return_to_navigation")
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("settings_requested", settingsRequested)
        outState.putBoolean("return_to_navigation", returnToNavigation)
        super.onSaveInstanceState(outState)
    }
}

@Composable
private fun MainScaffold(
    selectedTab: AppScreen,
    onHome: () -> Unit,
    onProfile: () -> Unit,
    content: @Composable (PaddingValues) -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            Box(
                modifier = Modifier.fillMaxWidth().navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                val colors = MaterialTheme.colorScheme
                Surface(
                    modifier = Modifier.widthIn(max = 288.dp),
                    shape = RoundedCornerShape(28.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.outlineVariant),
                    shadowElevation = 8.dp,
                ) {
                    Row(
                        Modifier.fillMaxWidth().selectableGroup().padding(5.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        BottomTab(
                            label = "Home",
                            icon = Icons.Default.Home,
                            selected = selectedTab == AppScreen.HOME,
                            onClick = onHome,
                            modifier = Modifier.weight(1f),
                        )
                        BottomTab(
                            label = "Profile",
                            icon = Icons.Default.Person,
                            selected = selectedTab == AppScreen.PROFILE,
                            onClick = onProfile,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        },
        content = content
    )
}

@Composable
private fun BottomTab(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val foreground = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant
    val shape = RoundedCornerShape(23.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) colors.primaryContainer else Color.Transparent)
            .selectable(selected = selected, onClick = onClick, role = Role.Tab)
            .heightIn(min = 52.dp)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Icon(icon, contentDescription = null, tint = foreground, modifier = Modifier.size(22.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = foreground,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun HomeScreen(
    name: String,
    photoPath: String?,
    onProfile: () -> Unit,
    onScan: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Image(
            painter = painterResource(R.drawable.home_restaurant_building),
            contentDescription = null,
            modifier = Modifier.matchParentSize(),
            contentScale = ContentScale.Crop,
            alpha = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) 0.22f else 0.50f,
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(start = 22.dp, end = 22.dp, top = 28.dp, bottom = 18.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "Hello, $name",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Let's find nearby restaurants using AR navigation.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.67f)
                )
            }

            Spacer(Modifier.weight(1f))
            RestaurantOrbit(
                photoPath = photoPath,
                onProfile = onProfile,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(3f)
            )
            Spacer(Modifier.weight(1f))
            Button(
                onClick = onScan,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF090A09), contentColor = Color.White),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 5.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null,
                        tint = Color(0xFF20C775),
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(Modifier.height(3.dp))
                    Text("Scan for Restaurant", fontWeight = FontWeight.Bold)
                }
            }
            Spacer(Modifier.weight(0.5f))
        }
    }
}

private val restaurantBadgeIcons = listOf(
    Icons.Default.Restaurant,
    Icons.Default.LocalPizza,
    Icons.Default.LocalCafe,
    Icons.Default.BakeryDining,
)

@Composable
private fun RestaurantOrbit(photoPath: String?, onProfile: () -> Unit, modifier: Modifier = Modifier) {
    val orbitProgress = rememberInfiniteTransition(label = "Restaurant orbit").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 32_000, easing = LinearEasing)),
        label = "Orbit position",
    )
    val orbitColor = MaterialTheme.colorScheme.primary
    val colors = MaterialTheme.colorScheme
    val badgeColors = listOf(
        colors.primaryContainer to colors.onPrimaryContainer,
        colors.secondaryContainer to colors.onSecondaryContainer,
        colors.tertiaryContainer to colors.onTertiaryContainer,
        colors.surfaceVariant to colors.onSurfaceVariant,
    )
    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        val availableSize = minOf(maxWidth, maxHeight)
        val innerRadius = availableSize * 0.28f
        val outerRadius = availableSize * 0.43f
        val badgeSize = (availableSize * 0.125f).coerceAtMost(54.dp)
        val avatarSize = (availableSize * 0.34f).coerceAtMost(112.dp)

        Canvas(Modifier.fillMaxSize()) {
            val lineColor = orbitColor.copy(alpha = 0.65f)
            drawCircle(lineColor, radius = innerRadius.toPx(), style = Stroke(1.5.dp.toPx()))
            drawCircle(lineColor, radius = outerRadius.toPx(), style = Stroke(1.5.dp.toPx()))
        }
        restaurantBadgeIcons.forEachIndexed { index, icon ->
            val onInnerRing = index < 2
            val radius = if (onInnerRing) innerRadius else outerRadius
            val (container, foreground) = badgeColors[index]
            Surface(
                modifier = Modifier.size(badgeSize).graphicsLayer {
                    val turns = orbitProgress.value
                    val baseAngle = if (onInnerRing) 2 * PI * turns else PI / 2 - 2 * PI * turns
                    val angle = baseAngle + (index % 2) * PI
                    translationX = (radius.toPx() * cos(angle)).toFloat()
                    translationY = (radius.toPx() * sin(angle)).toFloat()
                },
                shape = CircleShape,
                color = container,
                border = BorderStroke(2.dp, colors.surface),
                shadowElevation = 3.dp,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = foreground, modifier = Modifier.size(badgeSize * 0.48f))
                }
            }
        }
        Surface(
            onClick = onProfile,
            modifier = Modifier.size(avatarSize).semantics { contentDescription = "Open profile" },
            shape = CircleShape,
            color = colors.surface,
            shadowElevation = 6.dp,
        ) {
            Box(contentAlignment = Alignment.Center) {
                UserProfileAvatar(photoPath, size = avatarSize * 0.9f)
            }
        }
    }
}

@Composable
private fun ProfileScreen(
    email: String, name: String,
    onSettings: () -> Unit, onHelp: () -> Unit, onLogout: () -> Unit,
    modifier: Modifier = Modifier, photoPath: String? = null,
) {
    Box(modifier) {
        com.example.dinefinder.ui.ProfileScreen(name, email,
            email == "guest@dinefinder.local", onSettings, onHelp, onLogout, photoPath)
    }
}

@Preview(showBackground = true)
@Composable
private fun MainActivityPreview() {
    DineFinderTheme {
        HomeScreen(name = "User", photoPath = null, onProfile = {}, onScan = {})
    }
}
