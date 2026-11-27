package com.example.ui.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.data.ai.CaptionAiRepository
import com.example.data.ai.VideoFrameExtractor
import com.example.data.instagram.HybridInstagramAdapter
import com.example.data.network.observeNetworkAvailability
import com.example.data.repository.InstaPilotRepository
import com.example.model.AutomationConfig
import com.example.model.UiState
import com.example.scheduler.DailyAutomationScheduler
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.screens.AutomationScreen
import com.example.ui.screens.CaptionStudioScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InstagramIntegrationScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.PostingHistoryScreen
import com.example.ui.screens.ReelLibraryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.CoralError
import com.example.ui.theme.DeepSpaceSurface
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VioletPrimary
import com.example.ui.viewmodel.InstaPilotViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

object Routes {
    const val DASHBOARD = "dashboard"
    const val LIBRARY = "library"
    const val CAPTION_STUDIO = "caption_studio"
    const val AUTOMATION = "automation"
    const val HISTORY = "history"
    const val INSTAGRAM = "instagram"
    const val SETTINGS = "settings"
    const val NOTIFICATIONS = "notifications"
}

private data class PrimaryNavDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val primaryDestinations = listOf(
    PrimaryNavDestination(Routes.DASHBOARD, "Dashboard", Icons.Default.Dashboard),
    PrimaryNavDestination(Routes.LIBRARY, "Reels", Icons.Default.VideoLibrary),
    PrimaryNavDestination(Routes.CAPTION_STUDIO, "AI Studio", Icons.Default.AutoAwesome),
    PrimaryNavDestination(Routes.AUTOMATION, "Autopilot", Icons.Default.Schedule),
    PrimaryNavDestination(Routes.HISTORY, "History", Icons.Default.History)
)

@Composable
fun InstaPilotApp() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedShell(
                currentUserId = user.uid,
                userEmail = user.email
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedShell(
    currentUserId: String,
    userEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val isOnline by remember(context) { observeNetworkAvailability(context) }
        .collectAsStateWithLifecycle(initialValue = true)

    val viewModel: InstaPilotViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val frameExtractor = VideoFrameExtractor(app)
                InstaPilotViewModel(
                    repository = InstaPilotRepository(db),
                    captionAi = CaptionAiRepository(frameExtractor),
                    instagramAdapter = HybridInstagramAdapter(),
                    frameExtractor = frameExtractor,
                    scheduler = DailyAutomationScheduler(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val reelsState by viewModel.reelsState.collectAsStateWithLifecycle()
    val logsState by viewModel.logsState.collectAsStateWithLifecycle()
    val configState by viewModel.configState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val captionDraft by viewModel.captionDraft.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val lastReport by viewModel.lastAutomationReport.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: Routes.DASHBOARD

    val navigateSingleTop: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val reels = (reelsState as? UiState.Success)?.data ?: emptyList()
    val logs = (logsState as? UiState.Success)?.data ?: emptyList()
    val config = (configState as? UiState.Success)?.data ?: AutomationConfig(userId = currentUserId)
    val notifications = (notificationsState as? UiState.Success)?.data ?: emptyList()
    val unreadNotifications = notifications.count { !it.read }

    val isSecondaryScreen = currentRoute in setOf(Routes.INSTAGRAM, Routes.SETTINGS, Routes.NOTIFICATIONS)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        val useNavigationRail = maxWidth >= 680.dp

        Scaffold(
            containerColor = ObsidianBlack,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.navigationBars,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = DeepSpaceSurface,
                        titleContentColor = TextPrimary
                    ),
                    navigationIcon = {
                        if (isSecondaryScreen) {
                            IconButton(onClick = { navController.popBackStack() }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                            }
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.instapilot_icon),
                                contentDescription = "InstaPilot AI",
                                modifier = Modifier
                                    .padding(start = 12.dp)
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        }
                    },
                    title = {
                        Text(
                            text = when (currentRoute) {
                                Routes.INSTAGRAM -> "Instagram Connect"
                                Routes.SETTINGS -> "Settings"
                                Routes.NOTIFICATIONS -> "Notifications"
                                else -> "InstaPilot AI"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    actions = {
                        IconButton(
                            onClick = { navigateSingleTop(Routes.INSTAGRAM) },
                            modifier = Modifier.testTag("topbar_instagram_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Link,
                                contentDescription = "Instagram integration",
                                tint = if (currentRoute == Routes.INSTAGRAM) VioletPrimary else TextSecondary
                            )
                        }
                        IconButton(
                            onClick = { navigateSingleTop(Routes.NOTIFICATIONS) },
                            modifier = Modifier.testTag("topbar_notifications_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (unreadNotifications > 0) {
                                        Badge { Text(unreadNotifications.toString()) }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Notifications,
                                    contentDescription = "Notifications",
                                    tint = if (currentRoute == Routes.NOTIFICATIONS) VioletPrimary else TextSecondary
                                )
                            }
                        }
                        IconButton(
                            onClick = { navigateSingleTop(Routes.SETTINGS) },
                            modifier = Modifier.testTag("topbar_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = "Settings",
                                tint = if (currentRoute == Routes.SETTINGS) VioletPrimary else TextSecondary
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!useNavigationRail && !isSecondaryScreen) {
                    NavigationBar(
                        containerColor = DeepSpaceSurface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        primaryDestinations.forEach { dest ->
                            NavigationBarItem(
                                selected = currentRoute == dest.route,
                                onClick = { navigateSingleTop(dest.route) },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
            ) {
                AnimatedVisibility(
                    visible = !isOnline,
                    enter = expandVertically(),
                    exit = shrinkVertically()
                ) {
                    Surface(
                        color = AmberContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("offline_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudOff,
                                contentDescription = "Offline",
                                tint = AmberWarning,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Offline mode — Firestore sync and Gemini AI require internet",
                                style = MaterialTheme.typography.labelMedium,
                                color = AmberWarning
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = DeepSpaceSurface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            Spacer(Modifier.height(12.dp))
                            primaryDestinations.forEach { dest ->
                                NavigationRailItem(
                                    selected = currentRoute == dest.route,
                                    onClick = { navigateSingleTop(dest.route) },
                                    icon = { Icon(dest.icon, contentDescription = dest.label) },
                                    label = { Text(dest.label) }
                                )
                            }
                            NavigationRailItem(
                                selected = currentRoute == Routes.INSTAGRAM,
                                onClick = { navigateSingleTop(Routes.INSTAGRAM) },
                                icon = { Icon(Icons.Default.Link, contentDescription = "Instagram") },
                                label = { Text("Instagram") }
                            )
                            NavigationRailItem(
                                selected = currentRoute == Routes.SETTINGS,
                                onClick = { navigateSingleTop(Routes.SETTINGS) },
                                icon = { Icon(Icons.Default.Settings, contentDescription = "Settings") },
                                label = { Text("Settings") }
                            )
                        }
                    }

                    val firstError = listOf(reelsState, logsState, configState, notificationsState)
                        .filterIsInstance<UiState.Error>()
                        .firstOrNull()

                    val isInitialLoading = reelsState is UiState.Loading && configState is UiState.Loading

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(ObsidianBlack),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(modifier = Modifier.widthIn(max = 920.dp).fillMaxSize()) {
                        when {
                            isInitialLoading -> {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    CircularProgressIndicator(color = VioletPrimary)
                                    Spacer(Modifier.height(12.dp))
                                    Text("Syncing InstaPilot Studio...", color = TextSecondary)
                                }
                            }
                            firstError != null -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = "Firestore Sync Error",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = CoralError
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = firstError.message,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary
                                    )
                                }
                            }
                            else -> {
                                NavHost(
                                    navController = navController,
                                    startDestination = Routes.DASHBOARD,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    composable(Routes.DASHBOARD) {
                                        DashboardScreen(
                                            reels = reels,
                                            logs = logs,
                                            config = config,
                                            notifications = notifications,
                                            isBusy = isBusy,
                                            frameExtractor = viewModel.frameExtractor,
                                            onRunAutomationNow = { viewModel.runAutomationCycleNow() },
                                            onNavigateToLibrary = { navigateSingleTop(Routes.LIBRARY) },
                                            onNavigateToCaptionStudio = { navigateSingleTop(Routes.CAPTION_STUDIO) },
                                            onNavigateToAutomation = { navigateSingleTop(Routes.AUTOMATION) },
                                            onNavigateToInstagram = { navigateSingleTop(Routes.INSTAGRAM) },
                                            onNavigateToNotifications = { navigateSingleTop(Routes.NOTIFICATIONS) }
                                        )
                                    }

                                    composable(Routes.LIBRARY) {
                                        ReelLibraryScreen(
                                            reels = reels,
                                            isBusy = isBusy,
                                            frameExtractor = viewModel.frameExtractor,
                                            onImportVideos = { uris, cat -> viewModel.importVideos(uris, cat) },
                                            onReplaceVideo = { id, uri -> viewModel.replaceReelVideo(id, uri) },
                                            onUpdateReelDetails = { r, t, d, c -> viewModel.updateReelDetails(r, t, d, c) },
                                            onDeleteReel = { id -> viewModel.deleteReel(id) },
                                            onOpenInCaptionStudio = { reel ->
                                                viewModel.selectReelForCaptionStudio(reel, config)
                                                navigateSingleTop(Routes.CAPTION_STUDIO)
                                            }
                                        )
                                    }

                                    composable(Routes.CAPTION_STUDIO) {
                                        CaptionStudioScreen(
                                            reels = reels,
                                            logs = logs,
                                            config = config,
                                            draft = captionDraft,
                                            frameExtractor = viewModel.frameExtractor,
                                            onSelectReel = { r -> viewModel.selectReelForCaptionStudio(r, config) },
                                            onUpdateDraft = { cap, tags, lang, style, count ->
                                                viewModel.updateCaptionDraft(cap, tags, lang, style, count)
                                            },
                                            onGenerateWithGemini = { r, recent, avoid ->
                                                viewModel.generateAiCaption(r, recent, avoid)
                                            },
                                            onSaveCaption = { reelId, scheduleNext ->
                                                viewModel.saveCaptionToReel(reelId, scheduleNext, config)
                                            }
                                        )
                                    }

                                    composable(Routes.AUTOMATION) {
                                        AutomationScreen(
                                            reels = reels,
                                            config = config,
                                            isBusy = isBusy,
                                            lastReport = lastReport,
                                            frameExtractor = viewModel.frameExtractor,
                                            onSetStatus = { st -> viewModel.setAutomationStatus(st, config) },
                                            onUpdateTime = { h, m ->
                                                viewModel.updateConfig(
                                                    config.copy(dailyPostHour = h, dailyPostMinute = m),
                                                    reschedule = true
                                                )
                                            },
                                            onRunCycleNow = { viewModel.runAutomationCycleNow() }
                                        )
                                    }

                                    composable(Routes.HISTORY) {
                                        PostingHistoryScreen(
                                            logs = logs,
                                            frameExtractor = viewModel.frameExtractor
                                        )
                                    }

                                    composable(Routes.INSTAGRAM) {
                                        InstagramIntegrationScreen(
                                            config = config,
                                            apiStatus = viewModel.describeInstagramApi(config),
                                            onConnectDemo = { viewModel.connectDemoInstagram(config) },
                                            onSelectMetaGraphApi = { viewModel.selectMetaGraphApiMode(config) },
                                            onDisconnect = { viewModel.disconnectInstagram(config) },
                                            onSimulateExpiredToken = { viewModel.simulateConnectionExpired(config) }
                                        )
                                    }

                                    composable(Routes.SETTINGS) {
                                        SettingsScreen(
                                            config = config,
                                            userEmail = userEmail,
                                            onUpdateConfig = { updated, resched ->
                                                viewModel.updateConfig(updated, reschedule = resched)
                                            },
                                            onLoadDemoSamples = { viewModel.loadDemoSamples() },
                                            onSignOut = {
                                                signOutUser(
                                                    credentialManager = credentialManager,
                                                    scope = scope
                                                )
                                            }
                                        )
                                    }

                                    composable(Routes.NOTIFICATIONS) {
                                        NotificationsScreen(
                                            notifications = notifications,
                                            onMarkRead = { id -> viewModel.markNotificationRead(id) },
                                            onMarkAllRead = { viewModel.markAllNotificationsRead(notifications) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
}
