package com.example

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.RegenerationAiService
import com.example.analytics.AnalyticsHubTab
import com.example.analytics.StudyDayClock
import com.example.blocker.BlockerPolicyStore
import com.example.data.LocalDisciplinePlannerStore
import com.example.data.RegenerationRepository
import com.example.device.DeviceTelemetryManager
import com.example.device.local.RegenerationLocalDatabase
import com.example.device.sync.TelemetryWorkScheduler
import com.example.firebase.authStateFlow
import com.example.firebase.configureAppCheck
import com.example.firebase.signOutGoogle
import com.example.ui.RegenerationViewModel
import com.example.ui.components.FocusCompletionSigilOverlay
import com.example.ui.components.LivingHeartBackgroundLayer
import com.example.ui.components.LocalMotionSettings
import com.example.ui.components.MoreModulesBottomSheet
import com.example.ui.components.ProvideMotionSettings
import com.example.ui.components.RegenerationFeedbackSnackbar
import com.example.ui.components.RegenerationIcons
import com.example.ui.components.RegenerationModule
import com.example.ui.components.generateLivingNetworkSeed
import com.example.ui.components.triggerMilestoneHaptic
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.FocusScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NeetStudyScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.theme.AppEditionTheme
import com.example.ui.theme.LocalEditionTheme
import com.example.ui.theme.RegenerationTheme
import com.example.widget.WidgetRefreshCoordinator
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val THEME_PREFS = "regeneration_ui_prefs"
private const val KEY_DARK_MODE = "dark_mode_enabled"
private const val KEY_REDUCE_MOTION = "reduce_motion_enabled"
private const val KEY_EDITION_THEME = "edition_theme_id"

/**
 * Preserved internal screen destinations (every existing route & page remains intact).
 */
enum class PrimaryDestination(
    val route: String
) {
    HOME("home"),
    FOCUS("focus"),
    NEET("neet"),
    ANALYTICS("analytics"),
    PROFILE("profile")
}

/**
 * Simplified 5-item compact bottom navigation bar (Home, Focus, Block, Study, More).
 */
enum class BottomNavTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    HOME("home", "Dashboard", RegenerationIcons.Home),
    FOCUS("focus", "Focus", RegenerationIcons.FocusTimer),
    BLOCK("block", "Block", RegenerationIcons.BlockShield),
    STUDY("study", "Study", RegenerationIcons.Study),
    MORE("more", "More", RegenerationIcons.More)
}

data class WidgetNavRequest(
    val destination: String,
    val sequence: Int
)

class MainActivity : ComponentActivity() {
    private val _widgetNavRequest = MutableStateFlow<WidgetNavRequest?>(null)
    private val widgetNavRequest: StateFlow<WidgetNavRequest?> = _widgetNavRequest.asStateFlow()
    private var widgetNavSequence = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Mandatory Firebase App Check wiring with launch intent BEFORE UI / ViewModels
        configureAppCheck(this, intent)

        // STEP 2: Arm battery-balanced 30-minute WorkManager native telemetry collector + 1h leaderboard feed + 03:00 AM daily reset
        TelemetryWorkScheduler.ensurePeriodicCollectionScheduled(applicationContext)
        WidgetRefreshCoordinator.ensureHourlyFeedScheduled(applicationContext)
        WidgetRefreshCoordinator.ensureThreeAmDailyResetScheduled(applicationContext)

        dispatchWidgetIntent(intent)

        enableEdgeToEdge()

        val uiPrefs = getSharedPreferences(THEME_PREFS, Context.MODE_PRIVATE)
        val initialDark = uiPrefs.getBoolean(KEY_DARK_MODE, true)
        val initialReduceMotion = uiPrefs.getBoolean(KEY_REDUCE_MOTION, false)
        val initialEdition = AppEditionTheme.fromId(uiPrefs.getString(KEY_EDITION_THEME, AppEditionTheme.DR_DOOM.id))

        val launchNetworkSeed = generateLivingNetworkSeed()

        setContent {
            var darkMode by remember { mutableStateOf(initialDark) }
            var reduceMotion by remember { mutableStateOf(initialReduceMotion) }
            var selectedEdition by remember { mutableStateOf(initialEdition) }
            var livingNetworkSeed by remember { mutableLongStateOf(launchNetworkSeed) }

            ProvideMotionSettings(userReduceMotion = reduceMotion) {
                RegenerationTheme(darkTheme = darkMode, edition = selectedEdition) {
                    val activeEdition = LocalEditionTheme.current
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(activeEdition.backgroundVoid)
                    ) {
                        // Independent, non-interactive living human heart & procedural vascular layer
                        LivingHeartBackgroundLayer(
                            networkSeed = livingNetworkSeed,
                            modifier = Modifier.fillMaxSize()
                        )
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = Color.Transparent,
                            contentColor = MaterialTheme.colorScheme.onBackground
                        ) {
                            val pendingWidgetNav by widgetNavRequest.collectAsStateWithLifecycle()
                            RegenerationRoot(
                                darkModeEnabled = darkMode,
                                onToggleDarkMode = { enabled ->
                                    darkMode = enabled
                                    uiPrefs.edit().putBoolean(KEY_DARK_MODE, enabled).apply()
                                },
                                reduceMotionEnabled = reduceMotion,
                                onToggleReduceMotion = { enabled ->
                                    reduceMotion = enabled
                                    uiPrefs.edit().putBoolean(KEY_REDUCE_MOTION, enabled).apply()
                                },
                                selectedEdition = selectedEdition,
                                onSelectEdition = { edition ->
                                    selectedEdition = edition
                                    uiPrefs.edit().putString(KEY_EDITION_THEME, edition.id).apply()
                                },
                                onRegenerateLivingNetwork = {
                                    livingNetworkSeed = generateLivingNetworkSeed()
                                },
                                pendingWidgetNav = pendingWidgetNav,
                                onConsumeWidgetNav = { _widgetNavRequest.value = null }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        dispatchWidgetIntent(intent)
    }

    private fun dispatchWidgetIntent(intent: Intent?) {
        val dest = intent?.getStringExtra(WidgetRefreshCoordinator.EXTRA_WIDGET_DESTINATION)
        if (!dest.isNullOrBlank()) {
            widgetNavSequence++
            _widgetNavRequest.value = WidgetNavRequest(destination = dest, sequence = widgetNavSequence)
            intent.removeExtra(WidgetRefreshCoordinator.EXTRA_WIDGET_DESTINATION)
        }
    }
}

@Composable
private fun RegenerationRoot(
    darkModeEnabled: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    reduceMotionEnabled: Boolean,
    onToggleReduceMotion: (Boolean) -> Unit,
    selectedEdition: AppEditionTheme,
    onSelectEdition: (AppEditionTheme) -> Unit,
    onRegenerateLivingNetwork: () -> Unit,
    pendingWidgetNav: WidgetNavRequest?,
    onConsumeWidgetNav: () -> Unit
) {
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedShell(
                currentUserId = user.uid,
                userDisplayName = user.displayName.orEmpty().ifBlank { "Scholar" },
                userEmail = user.email.orEmpty(),
                darkModeEnabled = darkModeEnabled,
                onToggleDarkMode = onToggleDarkMode,
                reduceMotionEnabled = reduceMotionEnabled,
                onToggleReduceMotion = onToggleReduceMotion,
                selectedEdition = selectedEdition,
                onSelectEdition = onSelectEdition,
                onRegenerateLivingNetwork = onRegenerateLivingNetwork,
                pendingWidgetNav = pendingWidgetNav,
                onConsumeWidgetNav = onConsumeWidgetNav
            )
        }
    }
}

@Composable
private fun AuthenticatedShell(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String,
    darkModeEnabled: Boolean,
    onToggleDarkMode: (Boolean) -> Unit,
    reduceMotionEnabled: Boolean,
    onToggleReduceMotion: (Boolean) -> Unit,
    selectedEdition: AppEditionTheme,
    onSelectEdition: (AppEditionTheme) -> Unit,
    onRegenerateLivingNetwork: () -> Unit,
    pendingWidgetNav: WidgetNavRequest?,
    onConsumeWidgetNav: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: RegenerationViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val localDb = RegenerationLocalDatabase.getInstance(app.applicationContext)
                RegenerationViewModel(
                    appContext = app.applicationContext,
                    repository = RegenerationRepository(db),
                    aiService = RegenerationAiService(),
                    policyStore = BlockerPolicyStore(app),
                    telemetryManager = DeviceTelemetryManager(app.applicationContext),
                    blockerDao = localDb.blockerDao(),
                    focusDao = localDb.focusDao(),
                    plannerStore = LocalDisciplinePlannerStore(app.applicationContext),
                    currentUserId = currentUserId,
                    userDisplayName = userDisplayName,
                    userEmail = userEmail
                )
            }
        }
    )

    // Auto-refresh live Android UsageStatsManager & AccessibilityService status and reconcile timestamp timer on resume
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshDeviceTelemetry(context)
                viewModel.reconcileActiveFocusTimer()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(viewModel) {
        viewModel.refreshDeviceTelemetry(context)
    }

    // Automatically refresh analytics, leaderboard, and widgets when crossing 03:00 AM study-day reset
    LaunchedEffect(viewModel) {
        while (true) {
            val nowMs = System.currentTimeMillis()
            val nextResetMs = StudyDayClock.nextResetMillis(nowMs)
            val waitMs = (nextResetMs - nowMs + 500L).coerceAtLeast(5_000L)
            delay(waitMs)
            viewModel.refreshDeviceTelemetry(context)
            WidgetRefreshCoordinator.refreshAllWidgetsAsync(context.applicationContext)
            WidgetRefreshCoordinator.ensureThreeAmDailyResetScheduled(context.applicationContext)
        }
    }

    var currentDestination by rememberSaveable { mutableStateOf(PrimaryDestination.HOME) }
    var focusSubTab by rememberSaveable { mutableIntStateOf(0) }
    var neetSubTab by rememberSaveable { mutableIntStateOf(0) }
    var analyticsTab by rememberSaveable { mutableStateOf(AnalyticsHubTab.SCREEN_TIME) }
    var moreSheetVisible by rememberSaveable { mutableStateOf(false) }
    var homeFocusedOnHabits by rememberSaveable { mutableStateOf(false) }
    var homeScrollTopTrigger by remember { mutableIntStateOf(0) }
    var homeScrollHabitsTrigger by remember { mutableIntStateOf(0) }

    LaunchedEffect(pendingWidgetNav?.sequence) {
        val req = pendingWidgetNav ?: return@LaunchedEffect
        moreSheetVisible = false
        homeFocusedOnHabits = false
        when (req.destination) {
            WidgetRefreshCoordinator.DEST_STUDY_CLOCK -> {
                focusSubTab = 0
                currentDestination = PrimaryDestination.FOCUS
            }
            WidgetRefreshCoordinator.DEST_ANALYTICS -> {
                analyticsTab = AnalyticsHubTab.FOCUS
                currentDestination = PrimaryDestination.ANALYTICS
            }
            WidgetRefreshCoordinator.DEST_LEADERBOARD -> {
                currentDestination = PrimaryDestination.HOME
                homeScrollTopTrigger++
            }
        }
        onConsumeWidgetNav()
    }

    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val completionSigil by viewModel.focusCompletionSigil.collectAsStateWithLifecycle()
    val saveableStateHolder = rememberSaveableStateHolder()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    // Back press from secondary screens returns smoothly to HOME (when More sheet is closed)
    BackHandler(enabled = !moreSheetVisible && currentDestination != PrimaryDestination.HOME) {
        currentDestination = PrimaryDestination.HOME
        homeFocusedOnHabits = false
    }

    val motion = LocalMotionSettings.current
    val haptic = LocalHapticFeedback.current

    // Determine which of the 5 compact bottom nav items is highlighted
    val activeBottomTab = when {
        moreSheetVisible -> BottomNavTab.MORE
        currentDestination == PrimaryDestination.HOME -> BottomNavTab.HOME
        currentDestination == PrimaryDestination.FOCUS && focusSubTab == 0 -> BottomNavTab.FOCUS
        currentDestination == PrimaryDestination.FOCUS -> BottomNavTab.BLOCK
        currentDestination == PrimaryDestination.NEET -> BottomNavTab.STUDY
        else -> BottomNavTab.MORE
    }

    // Determine which module card is highlighted inside the "All REGENERATION Modules" bottom sheet
    val activeModule = when (currentDestination) {
        PrimaryDestination.HOME -> if (homeFocusedOnHabits) RegenerationModule.HABITS else RegenerationModule.DASHBOARD
        PrimaryDestination.FOCUS -> when (focusSubTab) {
            0 -> RegenerationModule.FOCUS_MODE
            1 -> RegenerationModule.DEEP_LOCK
            else -> RegenerationModule.APP_BLOCKER
        }
        PrimaryDestination.NEET -> when (neetSubTab) {
            0 -> RegenerationModule.NEET_LIBRARY
            1 -> RegenerationModule.STUDY_MODE
            else -> RegenerationModule.AI_COACH
        }
        PrimaryDestination.ANALYTICS -> when (analyticsTab) {
            AnalyticsHubTab.SCREEN_TIME -> RegenerationModule.SCREEN_TIME
            AnalyticsHubTab.APPS -> RegenerationModule.DIGITAL_DETOX
            AnalyticsHubTab.DISCIPLINE -> RegenerationModule.BEHAVIOURAL_ANALYTICS
            AnalyticsHubTab.FOCUS -> RegenerationModule.FOCUS_MODE
            AnalyticsHubTab.NEET -> RegenerationModule.NEET_LIBRARY
        }
        PrimaryDestination.PROFILE -> RegenerationModule.DEVICE_INTEGRATION
    }

    fun onSelectBottomTab(tab: BottomNavTab) {
        triggerMilestoneHaptic(haptic, motion, strong = false)
        when (tab) {
            BottomNavTab.HOME -> {
                moreSheetVisible = false
                homeFocusedOnHabits = false
                currentDestination = PrimaryDestination.HOME
                homeScrollTopTrigger++
            }
            BottomNavTab.FOCUS -> {
                moreSheetVisible = false
                focusSubTab = 0
                currentDestination = PrimaryDestination.FOCUS
            }
            BottomNavTab.BLOCK -> {
                moreSheetVisible = false
                focusSubTab = 2
                currentDestination = PrimaryDestination.FOCUS
            }
            BottomNavTab.STUDY -> {
                moreSheetVisible = false
                neetSubTab = 0
                currentDestination = PrimaryDestination.NEET
            }
            BottomNavTab.MORE -> {
                moreSheetVisible = !moreSheetVisible
            }
        }
    }

    fun onSelectMoreModule(module: RegenerationModule) {
        moreSheetVisible = false
        when (module) {
            RegenerationModule.DASHBOARD -> {
                homeFocusedOnHabits = false
                currentDestination = PrimaryDestination.HOME
                homeScrollTopTrigger++
            }
            RegenerationModule.SCREEN_TIME -> {
                analyticsTab = AnalyticsHubTab.SCREEN_TIME
                currentDestination = PrimaryDestination.ANALYTICS
            }
            RegenerationModule.APP_BLOCKER -> {
                focusSubTab = 2
                currentDestination = PrimaryDestination.FOCUS
            }
            RegenerationModule.FOCUS_MODE -> {
                focusSubTab = 0
                currentDestination = PrimaryDestination.FOCUS
            }
            RegenerationModule.STUDY_MODE -> {
                neetSubTab = 1
                currentDestination = PrimaryDestination.NEET
            }
            RegenerationModule.NEET_LIBRARY -> {
                neetSubTab = 0
                currentDestination = PrimaryDestination.NEET
            }
            RegenerationModule.DIGITAL_DETOX -> {
                analyticsTab = AnalyticsHubTab.APPS
                currentDestination = PrimaryDestination.ANALYTICS
            }
            RegenerationModule.HABITS -> {
                homeFocusedOnHabits = true
                currentDestination = PrimaryDestination.HOME
                homeScrollHabitsTrigger++
            }
            RegenerationModule.DEEP_LOCK -> {
                focusSubTab = 1
                currentDestination = PrimaryDestination.FOCUS
            }
            RegenerationModule.BEHAVIOURAL_ANALYTICS -> {
                analyticsTab = AnalyticsHubTab.DISCIPLINE
                currentDestination = PrimaryDestination.ANALYTICS
            }
            RegenerationModule.AI_COACH -> {
                neetSubTab = 2
                currentDestination = PrimaryDestination.NEET
            }
            RegenerationModule.DEVICE_INTEGRATION -> {
                currentDestination = PrimaryDestination.PROFILE
            }
        }
    }

    val navAccent = LocalEditionTheme.current.navSelectedColor
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = Color.Transparent,
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    RegenerationFeedbackSnackbar(data = data)
                }
            },
            bottomBar = {
                if (!useRail) {
                    val edition = LocalEditionTheme.current
                    Column {
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = edition.gunmetalBorder.copy(alpha = if (edition.isImperialArmorBackdrop) 0.78f else 0.7f)
                        )
                        NavigationBar(
                            containerColor = if (edition.isImperialArmorBackdrop) edition.cardBottom.copy(alpha = 0.96f) else MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp
                        ) {
                            val selectedColor = if (edition.isImperialArmorBackdrop) edition.secondaryAccent else navAccent
                            val unselectedColor = if (edition.isImperialArmorBackdrop) Color(0xFF7F8B84) else MaterialTheme.colorScheme.onSurfaceVariant
                            BottomNavTab.entries.forEach { tab ->
                                val selected = activeBottomTab == tab
                                val iconScale by animateFloatAsState(
                                    targetValue = if (selected && !motion.reduceMotion) 1.07f else 1f,
                                    animationSpec = tween(durationMillis = if (motion.reduceMotion) 0 else 180, easing = FastOutSlowInEasing),
                                    label = "nav_icon_scale_${tab.route}"
                                )
                                val iconTint by animateColorAsState(
                                    targetValue = if (selected) selectedColor else unselectedColor,
                                    animationSpec = tween(durationMillis = if (motion.reduceMotion) 0 else 180, easing = FastOutSlowInEasing),
                                    label = "nav_icon_tint_${tab.route}"
                                )
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { onSelectBottomTab(tab) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = selectedColor,
                                        selectedTextColor = selectedColor,
                                        indicatorColor = navAccent.copy(alpha = if (edition.isImperialArmorBackdrop) 0.16f else 0.15f),
                                        unselectedIconColor = unselectedColor,
                                        unselectedTextColor = unselectedColor
                                    ),
                                    icon = {
                                        Icon(
                                            imageVector = tab.icon,
                                            contentDescription = tab.label,
                                            tint = iconTint,
                                            modifier = Modifier.graphicsLayer {
                                                scaleX = iconScale
                                                scaleY = iconScale
                                            }
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1
                                        )
                                    },
                                    modifier = Modifier.testTag("nav_tab_${tab.route}")
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        val railUnselected = if (LocalEditionTheme.current.isImperialArmorBackdrop) Color(0xFF7F8B84) else MaterialTheme.colorScheme.onSurfaceVariant
                        BottomNavTab.entries.forEach { tab ->
                            val selected = activeBottomTab == tab
                            val iconScale by animateFloatAsState(
                                targetValue = if (selected && !motion.reduceMotion) 1.07f else 1f,
                                animationSpec = tween(durationMillis = if (motion.reduceMotion) 0 else 180, easing = FastOutSlowInEasing),
                                label = "rail_icon_scale_${tab.route}"
                            )
                            val iconTint by animateColorAsState(
                                targetValue = if (selected) navAccent else railUnselected,
                                animationSpec = tween(durationMillis = if (motion.reduceMotion) 0 else 180, easing = FastOutSlowInEasing),
                                label = "rail_icon_tint_${tab.route}"
                            )
                            NavigationRailItem(
                                selected = selected,
                                onClick = { onSelectBottomTab(tab) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = navAccent,
                                    selectedTextColor = navAccent,
                                    indicatorColor = navAccent.copy(alpha = 0.15f),
                                    unselectedIconColor = railUnselected,
                                    unselectedTextColor = railUnselected
                                ),
                                icon = {
                                    Icon(
                                        imageVector = tab.icon,
                                        contentDescription = tab.label,
                                        tint = iconTint,
                                        modifier = Modifier.graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        }
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_rail_${tab.route}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .widthIn(max = 760.dp)
                    ) {
                        AnimatedContent(
                            targetState = currentDestination,
                            transitionSpec = {
                                if (motion.reduceMotion) {
                                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                } else {
                                    fadeIn(tween(160, easing = FastOutSlowInEasing)) togetherWith
                                        fadeOut(tween(120, easing = FastOutSlowInEasing))
                                }
                            },
                            label = "primary_destination_transition"
                        ) { destination ->
                            saveableStateHolder.SaveableStateProvider(key = destination.route) {
                                when (destination) {
                                PrimaryDestination.HOME -> HomeScreen(
                                    viewModel = viewModel,
                                    onNavigateToFocusTab = { sub ->
                                        focusSubTab = sub
                                        currentDestination = PrimaryDestination.FOCUS
                                    },
                                    onNavigateToNeetTab = { sub ->
                                        neetSubTab = sub
                                        currentDestination = PrimaryDestination.NEET
                                    },
                                    onNavigateToAnalytics = {
                                        analyticsTab = AnalyticsHubTab.SCREEN_TIME
                                        currentDestination = PrimaryDestination.ANALYTICS
                                    },
                                    onNavigateToFocusAnalytics = {
                                        analyticsTab = AnalyticsHubTab.FOCUS
                                        currentDestination = PrimaryDestination.ANALYTICS
                                    },
                                    scrollToTopTrigger = homeScrollTopTrigger,
                                    scrollToHabitsTrigger = homeScrollHabitsTrigger
                                )
                                PrimaryDestination.FOCUS -> FocusScreen(
                                    viewModel = viewModel,
                                    selectedSubTab = focusSubTab,
                                    onSelectSubTab = { focusSubTab = it }
                                )
                                PrimaryDestination.NEET -> NeetStudyScreen(
                                    viewModel = viewModel,
                                    selectedSubTab = neetSubTab,
                                    onSelectSubTab = { neetSubTab = it },
                                    onOpenFocusTimer = {
                                        focusSubTab = 0
                                        currentDestination = PrimaryDestination.FOCUS
                                    },
                                    onOpenAppBlocker = {
                                        focusSubTab = 2
                                        currentDestination = PrimaryDestination.FOCUS
                                    }
                                )
                                PrimaryDestination.ANALYTICS -> AnalyticsScreen(
                                    viewModel = viewModel,
                                    selectedTab = analyticsTab,
                                    onSelectTab = { analyticsTab = it }
                                )
                                PrimaryDestination.PROFILE -> ProfileScreen(
                                    viewModel = viewModel,
                                    darkModeEnabled = darkModeEnabled,
                                    onToggleDarkMode = onToggleDarkMode,
                                    reduceMotionEnabled = reduceMotionEnabled,
                                    onToggleReduceMotion = onToggleReduceMotion,
                                    selectedEdition = selectedEdition,
                                    onSelectEdition = onSelectEdition,
                                    onRegenerateLivingNetwork = onRegenerateLivingNetwork,
                                    onSignOutClicked = {
                                        signOutGoogle(credentialManager, scope)
                                    }
                                )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Full-screen overlay bottom sheet ("All REGENERATION Modules")
        MoreModulesBottomSheet(
            visible = moreSheetVisible,
            activeModule = activeModule,
            onSelectModule = ::onSelectMoreModule,
            onDismiss = { moreSheetVisible = false }
        )

        // Original geometric emerald/gold sigil shown strictly on natural focus timer completion
        FocusCompletionSigilOverlay(
            event = completionSigil,
            onContinue = { viewModel.dismissFocusCompletionSigil() }
        )
    }
}
