@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.animation.ExperimentalSharedTransitionApi::class
)

package com.ams.megascu
import android.content.Context
import kotlinx.coroutines.delay
import com.ams.megascu.utils.PermissionUtils
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.interaction.MutableInteractionSource

import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.draw.drawWithContent

import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.view.WindowManager
import com.ams.megascu.ui.components.AuthDialog
import com.ams.megascu.ui.components.AuthScreen
import com.ams.megascu.ui.components.UpdateAvailableDialog
import com.ams.megascu.ui.components.AppLaunchUpdateChecker
import com.ams.megascu.utils.GitHubUpdateChecker
import com.ams.megascu.utils.UpdateCheckResult
import androidx.fragment.app.FragmentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.snap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.disabled
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ams.megascu.ui.components.*
import com.ams.megascu.ui.theme.MegasTheme
import com.ams.megascu.ui.viewmodel.MainViewModel
import com.ams.megascu.ui.viewmodel.UssdUiState

class MainActivity : FragmentActivity() {

    private val viewModel: MainViewModel by viewModels()
    private var onPermissionsUpdated: (() -> Unit)? = null
    private var showUsageAccessDialogState by mutableStateOf(false)

    private val requestPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        onPermissionsUpdated?.invoke()
        if (!checkUsageStatsPermission()) {
            requestUsageStatsPermission()
        }
    }

    override fun onStart() {
        super.onStart()
        com.ams.megascu.etecsa.EtecsaEngine.onForeground()
    }

    override fun onResume() {
        super.onResume()
        com.ams.megascu.etecsa.EtecsaEngine.refreshLocal()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleShortcutIntent(intent)
        
        setContent {
            
            val securityEnabled by viewModel.securityEnabled.collectAsStateWithLifecycle()
            val protectionScope by viewModel.protectionScope.collectAsStateWithLifecycle()
            val securityPin by viewModel.securityPin.collectAsStateWithLifecycle()
            val biometricsEnabled by viewModel.biometricsEnabled.collectAsStateWithLifecycle()
            
            var welcomeRevealOrigin by remember { mutableStateOf<Rect?>(null) }
            var appContentOrigin by remember { mutableStateOf(Offset.Zero) }
            var showSplash by remember { mutableStateOf(true) }
            val splashTransition = remember { androidx.compose.animation.core.MutableTransitionState(true) }
            splashTransition.targetState = showSplash
            val splashGone = !splashTransition.currentState && !splashTransition.targetState && splashTransition.isIdle
            var isAppUnlocked by remember { mutableStateOf(false) }
            var lastBackgroundTimestamp by remember { mutableLongStateOf(0L) }
            var resetToHomeScreenTrigger by remember { mutableIntStateOf(0) }
            var pendingPurchaseCode by remember { mutableStateOf<String?>(null) }
            
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_STOP -> {
                            lastBackgroundTimestamp = System.currentTimeMillis()
                        }
                        Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> {
                            if (lastBackgroundTimestamp != 0L) {
                                val elapsed = System.currentTimeMillis() - lastBackgroundTimestamp
                                if (elapsed >= 2 * 60 * 1000L) {
                                    isAppUnlocked = false
                                    resetToHomeScreenTrigger++
                                }
                                lastBackgroundTimestamp = 0L
                            }
                        }
                        else -> {}
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            val onboardingComplete by viewModel.onboardingComplete.collectAsStateWithLifecycle()

            val needsAppUnlock = onboardingComplete && securityEnabled && 
                (protectionScope == "APP_ACCESS" || protectionScope == "BOTH") && 
                !isAppUnlocked

            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            val isAmoledMode by viewModel.isAmoledMode.collectAsStateWithLifecycle()
            val isEasterEggAmoled by viewModel.easterEggAmoledActive.collectAsStateWithLifecycle()
            val systemInDark = isSystemInDarkTheme()
            val isDarkTheme = if (isEasterEggAmoled) true else when (themeMode) {
                "DARK", "AMOLED" -> true
                "LIGHT" -> false
                else -> systemInDark
            }
            val isAmoled = isEasterEggAmoled || isAmoledMode || themeMode == "AMOLED"
            val useMonospace by viewModel.useMonospaceFont.collectAsStateWithLifecycle()
            val useDynamicColors by viewModel.useDynamicColors.collectAsStateWithLifecycle()
            val paletteStyle by viewModel.paletteStyle.collectAsStateWithLifecycle()
            
            var permissionsTrigger by remember { mutableIntStateOf(0) }
            
            LaunchedEffect(Unit) {
                onPermissionsUpdated = {
                    permissionsTrigger++
                }
            }

            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        permissionsTrigger++
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            val hasPhonePermission = remember(permissionsTrigger) { checkPermission(Manifest.permission.CALL_PHONE) }
            val hasNotificationPermission = remember(permissionsTrigger) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    checkPermission(Manifest.permission.POST_NOTIFICATIONS)
                } else true
            }
            val hasUsageStatsPermission = remember(permissionsTrigger) { checkUsageStatsPermission() }

            MegasTheme(darkTheme = isDarkTheme, isAmoled = isAmoled, useMonospace = useMonospace, useDynamicColors = useDynamicColors, paletteStyle = paletteStyle) {
                val darkSystemBars = r15DarkSystemBars(MaterialTheme.colorScheme.background)
                DisposableEffect(darkSystemBars) {
                    enableEdgeToEdge(
                        statusBarStyle = if (darkSystemBars) {
                            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                        },
                        navigationBarStyle = if (darkSystemBars) {
                            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                        }
                    )
                    onDispose {}
                }
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    R21BackdropHost(disabled = viewModel.disableBlurEffects.collectAsStateWithLifecycle().value, modifier = Modifier.fillMaxSize()) {
                        val appState = if (needsAppUnlock) 2 else if (!onboardingComplete) 0 else 1
                        val appMotion = LocalMotionPolicy.current.loopsEnabled
                        val welcomeCookieShape = MaterialShapes.Cookie9Sided.toShape()
                        LaunchedEffect(appState) {
                            if (appState != 1) welcomeRevealOrigin = null
                        }
                        SharedTransitionLayout(Modifier.fillMaxSize()) {
                            val sharedScope = this
                            val shareSplash = appState == 1 && LocalMotionPolicy.current.loopsEnabled &&
                                (!splashGone || sharedScope.isTransitionActive)
                            CompositionLocalProvider(
                                LocalStartupSharedScope provides sharedScope.takeIf { shareSplash },
                                LocalStartupSplashVisible provides (shareSplash && showSplash)
                            ) {
                                Box(Modifier.fillMaxSize()) {
                        
                        AnimatedContent(
                            modifier = Modifier.fillMaxSize().onGloballyPositioned { appContentOrigin = it.positionInRoot() },
                            targetState = appState,
                            transitionSpec = {
                                if (appMotion && initialState == 0 && targetState == 1 && welcomeRevealOrigin != null) {
                                    // Hold the outgoing page while the live incoming page expands through the cookie.
                                    (fadeIn(tween(R30WelcomeMotion.RevealDurationMs), initialAlpha = 1f) togetherWith
                                        fadeOut(tween(R30WelcomeMotion.RevealDurationMs), targetAlpha = 1f))
                                        .apply { targetContentZIndex = 1f }
                                } else r30FadeThrough(appMotion)
                            },
                            label = "app_startup_transition"
                        ) { state ->
                            val incomingOrigin = welcomeRevealOrigin.takeIf { state == 1 && appMotion }
                            val entering = transition.currentState != EnterExitState.Visible || transition.isRunning
                            val revealProgress by transition.animateFloat(
                                transitionSpec = { tween(if (incomingOrigin != null) R30WelcomeMotion.RevealDurationMs else 0, easing = FastOutSlowInEasing) },
                                label = "welcomeCookieReveal"
                            ) { visibility -> if (visibility == EnterExitState.PreEnter) 0f else 1f }
                            val ready = state == appState && !entering
                            LaunchedEffect(ready, state) {
                                if (ready && state == 1) welcomeRevealOrigin = null
                            }
                            Box(Modifier.fillMaxSize()
                                .r15DestinationInput(ready || (!appMotion && state == appState))
                                .graphicsLayer {
                                    if (incomingOrigin != null && revealProgress < 1f) {
                                        shape = R30WelcomeRevealShape(incomingOrigin, revealProgress, welcomeCookieShape)
                                        clip = true
                                        alpha = (revealProgress * 8f).coerceIn(0f, 1f)
                                    } else {
                                        clip = false
                                        alpha = 1f
                                    }
                                }) {
                            when (state) {
                                2 -> {
                                    com.ams.megascu.ui.components.AuthScreen(
                                        correctPin = securityPin,
                                        biometricsEnabled = biometricsEnabled,
                                        onAuthSuccess = { isAppUnlocked = true },
                                        onResetApp = { viewModel.resetAllSettings() }
                                    )
                                }
                                0 -> {
                                    var phonePermissionRequested by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
                                    var notificationPermissionRequested by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
                                    OnboardingScreen(
                                        onRequestPhonePermission = {
                                            val missing = listOf(Manifest.permission.CALL_PHONE, Manifest.permission.READ_PHONE_STATE)
                                                .filterNot(::checkPermission)
                                            if (missing.isNotEmpty() && phonePermissionRequested &&
                                                missing.none { shouldShowRequestPermissionRationale(it) }
                                            ) {
                                                PermissionUtils.openAppSettings(this@MainActivity)
                                            } else {
                                                phonePermissionRequested = true
                                                requestPhonePermission()
                                            }
                                        },
                                        onRequestNotificationPermission = {
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                if (notificationPermissionRequested &&
                                                    !shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
                                                ) {
                                                    PermissionUtils.openAppSettings(this@MainActivity)
                                                } else {
                                                    notificationPermissionRequested = true
                                                    requestNotificationPermission()
                                                }
                                            }
                                        },
                                        onRequestUsageStatsPermission = { requestUsageStatsPermission() },
                                        hasPhonePermission = hasPhonePermission,
                                        hasNotificationPermission = hasNotificationPermission,
                                        hasUsageStatsPermission = hasUsageStatsPermission,
                                        themeMode = themeMode,
                                        useDynamicColors = useDynamicColors,
                                        useMonospace = useMonospace,
                                        isSimpleMode = viewModel.isSimpleMode.collectAsStateWithLifecycle().value,
                                        dailyLimitAlertsEnabled = viewModel.dailyLimitAlertsEnabled.collectAsStateWithLifecycle().value,
                                        dataThresholdAlertEnabled = viewModel.dataThresholdAlertEnabled.collectAsStateWithLifecycle().value,
                                        dataThresholdPercent = viewModel.dataThresholdPercent.collectAsStateWithLifecycle().value,
                                        expirationAlertDays = viewModel.expirationAlertDays.collectAsStateWithLifecycle().value,
                                        secondExpirationAlertEnabled = viewModel.secondExpirationAlertEnabled.collectAsStateWithLifecycle().value,
                                        secondExpirationAlertDays = viewModel.secondExpirationAlertDays.collectAsStateWithLifecycle().value,
                                        onSelectThemeMode = { viewModel.setThemeMode(it) },
                                        onToggleDynamicColors = { viewModel.toggleDynamicColors(it) },
                                        onToggleMonospace = { viewModel.toggleMonospaceFont(it) },
                                        onToggleSimpleMode = { viewModel.toggleSimpleMode(it) },
                                        onToggleDailyLimitAlerts = { viewModel.toggleDailyLimitAlerts(it) },
                                        onToggleDataThresholdAlerts = { viewModel.toggleDataThresholdAlerts(it) },
                                        onSetDataThresholdPercent = { viewModel.setDataThresholdPercent(it) },
                                        onSetExpirationAlertDays = { viewModel.setExpirationAlertDays(it) },
                                        onToggleSecondExpirationAlert = { viewModel.setSecondExpirationAlertEnabled(it) },
                                        onSetSecondExpirationAlertDays = { viewModel.setSecondExpirationAlertDays(it) },
                                        onFinishOrigin = { bounds ->
                                            welcomeRevealOrigin = bounds?.translate(-appContentOrigin)
                                        },
                                        onFinish = {
                                            isAppUnlocked = true
                                            viewModel.completeOnboarding() 
                                        }
                                    )
                                }
                                1 -> {
                                    CompositionLocalProvider(LocalHomeEntranceReady provides (ready && splashGone && !showUsageAccessDialogState)) {
                                        MegasMainApp(
                                            viewModel = viewModel,
                                            isDarkTheme = isDarkTheme,
                                            resetToHomeScreenTrigger = resetToHomeScreenTrigger,
                                            onSecurityUnlocked = { isAppUnlocked = true },
                                            onRequestPermissions = { requestRequiredPermissions() },
                                            onRequestNotificationPermission = { requestNotificationPermission() },
                                            onRequestUsageStatsPermission = { requestUsageStatsPermission() },
                                            hasPhonePermission = hasPhonePermission,
                                            hasNotificationPermission = hasNotificationPermission,
                                            hasUsageStatsPermission = hasUsageStatsPermission,
                                            externalModalBlocked = !ready || !splashGone || showUsageAccessDialogState || appState != 1
                                        )
                                    }
                                }
                            }
                            }
                        }

                        // Splash Screen Overlay (se muestra siempre al iniciar o reanudar)
                        androidx.compose.animation.AnimatedVisibility(
                            visibleState = splashTransition,
                            enter = fadeIn(animationSpec = tween(200)),
                            exit = if (LocalMotionPolicy.current.loopsEnabled) fadeOut(tween(StartupTravelMs)) else ExitTransition.None,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            com.ams.megascu.ui.components.AnimatedSplashScreen(
                                onAnimationFinished = { showSplash = false },
                                iconModifier = Modifier.startupSharedBounds("startup-icon", this),
                                nameModifier = Modifier.startupSharedBounds("startup-name", this)
                            )
                        }

                                }
                            }
                        }

                        // Diálogo explicativo previo a abrir los Ajustes del Sistema para el permiso de uso
                        if (showUsageAccessDialogState) {
                            UsageAccessExplanationDialog(
                                onDismiss = { showUsageAccessDialogState = false },
                                onConfirm = {
                                    showUsageAccessDialogState = false
                                    PermissionUtils.openUsageAccessSettings(this@MainActivity)
                                },
                                onUseAlternativeEstimator = {
                                    viewModel.setUseAlternativeUsageEstimator(true)
                                }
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
        handleShortcutIntent(intent)
    }

    private fun handleShortcutIntent(intent: Intent?) {
        intent?.getIntExtra("selected_sim_slot", 0)?.takeIf { it in 1..2 }?.let {
            viewModel.selectSimSlot(it)
        }
        if (intent?.getBooleanExtra("request_usage_access", false) == true) {
            showUsageAccessDialogState = true
        }
        if (intent?.getBooleanExtra("EXTRA_SHOW_UPDATE", false) == true) {
            viewModel.setPendingAction("show_update")
        }
        val notifAction = intent?.getStringExtra("action")
        if (notifAction != null) {
            viewModel.setPendingAction(notifAction)
        }
        if (intent?.action == "com.ams.megascu.ACTION_WIDGET_REFRESH" || intent?.getBooleanExtra("from_widget_refresh", false) == true) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) {
                viewModel.refreshAllStatus()
            }
            return
        }
        val action = intent?.getStringExtra("shortcut_action") ?: return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED) {
            when (action) {
                "check_balance" -> viewModel.executeUssdQuery("*222#")
                "check_data" -> viewModel.executeUssdQuery("*222*328#")
                "open_history" -> viewModel.refreshAllStatus()
            }
        }
    }

    private fun requestPhonePermission() {
        requestPermissionsLauncher.launch(
            arrayOf(
                Manifest.permission.CALL_PHONE,
                Manifest.permission.READ_PHONE_STATE
            )
        )
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestPermissionsLauncher.launch(
                arrayOf(
                    Manifest.permission.POST_NOTIFICATIONS
                )
            )
        }
    }

    private fun requestRequiredPermissions() {
        val missingPermissions = mutableListOf<String>()
        if (!checkPermission(Manifest.permission.CALL_PHONE)) {
            missingPermissions.add(Manifest.permission.CALL_PHONE)
        }
        if (!checkPermission(Manifest.permission.READ_PHONE_STATE)) {
            missingPermissions.add(Manifest.permission.READ_PHONE_STATE)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !checkPermission(Manifest.permission.POST_NOTIFICATIONS)) {
            missingPermissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (missingPermissions.isNotEmpty()) {
            requestPermissionsLauncher.launch(missingPermissions.toTypedArray())
        } else if (!checkUsageStatsPermission()) {
            requestUsageStatsPermission()
        }
    }

    private fun checkPermission(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
    }

    private fun checkUsageStatsPermission(): Boolean {
        return PermissionUtils.hasUsageStatsPermission(this)
    }

    private fun requestUsageStatsPermission() {
        showUsageAccessDialogState = true
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MegasMainApp(
    viewModel: MainViewModel,
    isDarkTheme: Boolean,
    resetToHomeScreenTrigger: Int = 0,
    onSecurityUnlocked: () -> Unit = {},
    onRequestPermissions: () -> Unit,
    onRequestNotificationPermission: () -> Unit = {},
    onRequestUsageStatsPermission: () -> Unit,
    hasPhonePermission: Boolean,
    hasNotificationPermission: Boolean,
    hasUsageStatsPermission: Boolean,
    externalModalBlocked: Boolean = false
) {
    val haptic = LocalHapticFeedback.current
    val observedPlanStatus by viewModel.planStatus.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val refreshConfirmation by viewModel.refreshConfirmation.collectAsStateWithLifecycle()

    val onboardingComplete by viewModel.onboardingComplete.collectAsStateWithLifecycle()
    val coachMarkCompleted by viewModel.coachMarkCompleted.collectAsStateWithLifecycle()

    val securityEnabled by viewModel.securityEnabled.collectAsStateWithLifecycle()
    val protectionScope by viewModel.protectionScope.collectAsStateWithLifecycle()
    val securityPin by viewModel.securityPin.collectAsStateWithLifecycle()
    val biometricsEnabled by viewModel.biometricsEnabled.collectAsStateWithLifecycle()
    
    var showPhonePermissionRequiredDialog by remember { mutableStateOf(false) }

    fun safeRunUssd(action: () -> Unit) {
        val isEmu = viewModel.ussdExecutor.isEmulator()
        if (hasPhonePermission || isEmu) {
            action()
        } else {
            showPhonePermissionRequiredDialog = true
        }
    }
    var pendingPurchaseCode by remember { mutableStateOf<String?>(null) }
    var pendingPurchaseSim by remember { mutableStateOf<Pair<Int, Int?>?>(null) }
    var quickPurchaseCode by remember { mutableStateOf<String?>(null) }
    fun requestPurchaseAuth(code: String, slot: Int, subscription: Int?) {
        if (pendingPurchaseCode != null) return
        pendingPurchaseSim = slot to subscription
        pendingPurchaseCode = code
    }
    val isSimpleMode by viewModel.isSimpleMode.collectAsStateWithLifecycle()
    val useAlternativeUsageEstimator by viewModel.useAlternativeUsageEstimator.collectAsStateWithLifecycle()
    val smsAlertsEnabled by viewModel.smsAlertsEnabled.collectAsStateWithLifecycle()

    var widgetPromptVisible by remember { mutableStateOf(false) }
    val dailyLimitAlertsEnabled by viewModel.dailyLimitAlertsEnabled.collectAsStateWithLifecycle()
    val dataThresholdAlertEnabled by viewModel.dataThresholdAlertEnabled.collectAsStateWithLifecycle()
    val dataThresholdPercent by viewModel.dataThresholdPercent.collectAsStateWithLifecycle()
    val expirationAlertDays by viewModel.expirationAlertDays.collectAsStateWithLifecycle()
    val secondExpirationAlertEnabled by viewModel.secondExpirationAlertEnabled.collectAsStateWithLifecycle()
    val secondExpirationAlertDays by viewModel.secondExpirationAlertDays.collectAsStateWithLifecycle()
    val rechargeAlertEnabled by viewModel.rechargeAlertEnabled.collectAsStateWithLifecycle()
    val pendingAction by viewModel.pendingAction.collectAsStateWithLifecycle()
    val usageHistory by viewModel.usageHistory.collectAsStateWithLifecycle()
    val ussdState by viewModel.ussdState.collectAsStateWithLifecycle()
    val useMonospace by viewModel.useMonospaceFont.collectAsStateWithLifecycle()
    val useDynamicColors by viewModel.useDynamicColors.collectAsStateWithLifecycle()
    val disableBlurEffects by viewModel.disableBlurEffects.collectAsStateWithLifecycle()
    val paletteStyle by viewModel.paletteStyle.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val isAmoledMode by viewModel.isAmoledMode.collectAsStateWithLifecycle()
    val syncIntervalHours by viewModel.syncIntervalHours.collectAsStateWithLifecycle()
    val lowDataThresholdMb by viewModel.lowDataThresholdMb.collectAsStateWithLifecycle()
    val dualSimEnabled by viewModel.dualSimEnabled.collectAsStateWithLifecycle()
    val detectedSims by viewModel.detectedSims.collectAsStateWithLifecycle()
    val isAnyUssdRunning by viewModel.isAnyUssdRunning.collectAsStateWithLifecycle()

    val quickActionCode by viewModel.quickActionCode.collectAsStateWithLifecycle()
    val quickActionLabel by viewModel.quickActionLabel.collectAsStateWithLifecycle()

    val hasPendingUpdateBadge by viewModel.hasPendingUpdateBadge.collectAsStateWithLifecycle()
    val updateCheckResult by viewModel.updateCheckResult.collectAsStateWithLifecycle()

    val nonCubacelSimAlert by viewModel.nonCubacelSimAlert.collectAsStateWithLifecycle()
    val missingSimAlertSlot by viewModel.missingSimAlertSlot.collectAsStateWithLifecycle()

    val selectedSimSlot by viewModel.selectedSimSlot.collectAsStateWithLifecycle()
    // StateFlow may still hold the previous slot while flatMapLatest changes its source.
    val planStatus = observedPlanStatus?.takeIf { it.id == selectedSimSlot }
    val resourceStamp = ResourceUpdateStamp(selectedSimSlot, planStatus?.subscriptionId, planStatus?.lastUpdatedTimestamp)
    val feedbackLifecycle = LocalLifecycleOwner.current.lifecycle
    val feedbackState = ussdState
    LaunchedEffect(feedbackState) {
        if (feedbackLifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) && viewModel.claimUssdFeedback(feedbackState)) {
            haptic.megasFeedback(if (feedbackState is UssdUiState.Success) MegasFeedback.Confirm else MegasFeedback.Reject)
        }
    }
    var showPlanesSheet by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var showGuideSheet by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var showUssdTutorial by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var showSettingsSheet by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var showSecuritySettings by remember { mutableStateOf(false) }
    var showSecurityPinGate by remember { mutableStateOf(false) }
    var showAbout by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var showChangelogSheet by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var showMatrixTerminal by remember { mutableStateOf(false) }
    var showQuickActionSelector by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var showStableReleaseDialog by remember { mutableStateOf(false) }
    var showWhatsNewDialog by remember { mutableStateOf(false) }
    val pullRefreshState = rememberPullToRefreshState()
    var isPullRefreshing by remember { mutableStateOf(false) }

    // Comprobación de actualizaciones en background al abrir la aplicación
    AppLaunchUpdateChecker(viewModel = viewModel)

    val context = androidx.compose.ui.platform.LocalContext.current
    val selectSimWithFeedback: (Int) -> Unit = { slot ->
        val previous = viewModel.selectedSimSlot.value
        if (viewModel.selectSimSlot(slot, context) && slot != previous) {
            haptic.megasFeedback(MegasFeedback.Selection)
        }
    }
    val prefs = remember(context) { context.getSharedPreferences("megas_prefs", android.content.Context.MODE_PRIVATE) }
    val r18EtecsaVisible = rememberR17EtecsaVisible(prefs)
    val r18EtecsaRows by com.ams.megascu.etecsa.EtecsaEngine.rows.collectAsStateWithLifecycle()
    val r18EtecsaChecking by com.ams.megascu.etecsa.EtecsaEngine.checking.collectAsStateWithLifecycle()
    var r18EtecsaRequestId by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var r18EtecsaDialogId by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var r18EtecsaManual by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val lastSeenVersion = prefs.getInt("pref_last_seen_version_code", -1)
        val currentVersion = com.ams.megascu.BuildConfig.VERSION_CODE
        if (lastSeenVersion == -1) {
            prefs.edit().putInt("pref_last_seen_version_code", currentVersion).apply()
        } else if (currentVersion > lastSeenVersion) {
            prefs.edit().putInt("pref_last_seen_version_code", currentVersion).apply()
            if (com.ams.megascu.BuildConfig.VERSION_NAME == "0.10.0") {
                showStableReleaseDialog = true
            } else {
                showWhatsNewDialog = true
            }
        }
    }

    LaunchedEffect(isRefreshing) {
        if (!isRefreshing) {
            isPullRefreshing = false
        }
    }

    LaunchedEffect(resetToHomeScreenTrigger) {
        if (resetToHomeScreenTrigger > 0) {
            showPlanesSheet = false
            showGuideSheet = false
            showUssdTutorial = false
            showSettingsSheet = false
            showSecuritySettings = false
            showSecurityPinGate = false
            showAbout = false
            showChangelogSheet = false
            showMatrixTerminal = false
            showQuickActionSelector = false
            showStableReleaseDialog = false
            showWhatsNewDialog = false
            r18EtecsaRequestId = null
            r18EtecsaDialogId = null
        }
    }
    var useWavyProgress by remember {
        val dev = com.ams.megascu.utils.DeveloperPreferences.enabled(prefs)
        val wavy = prefs.getBoolean("pref_use_wavy_progress", false)
        mutableStateOf(dev && wavy)
    }
    var refreshIndicatorType by remember { mutableStateOf(prefs.getString("pref_refresh_indicator_type", "circular_wavy") ?: "circular_wavy") }

    androidx.compose.runtime.DisposableEffect(prefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { p, key ->
            if (key == "pref_use_wavy_progress" || key == com.ams.megascu.utils.DeveloperPreferences.key) {
                val dev = com.ams.megascu.utils.DeveloperPreferences.enabled(p)
                val wavy = p.getBoolean("pref_use_wavy_progress", false)
                useWavyProgress = dev && wavy
            } else if (key == "pref_refresh_indicator_type") {
                refreshIndicatorType = p.getString("pref_refresh_indicator_type", "circular_wavy") ?: "circular_wavy"
            }
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose {
            prefs.unregisterOnSharedPreferenceChangeListener(listener)
        }
    }

    LaunchedEffect(pendingAction) {
        pendingAction?.let { action ->
            when (action) {
                "comprar" -> {
                    showPlanesSheet = true
                }
                "menu", "open_settings_update" -> {
                    showSettingsSheet = true
                }
                "show_update" -> {
                    viewModel.checkForAppUpdates(force = true)
                }
                else -> if (action.startsWith("etecsa_update:")) {
                    val id = action.removePrefix("etecsa_update:")
                    if (r18EtecsaVisible && com.ams.megascu.etecsa.EtecsaCatalog.apps.any { it.id == id }) {
                        if (r18EtecsaDialogId != id) r18EtecsaRequestId = id
                    }
                }
            }
            viewModel.clearPendingAction()
        }
    }

    LaunchedEffect(selectedSimSlot) {
        viewModel.checkSimOperatorCompatibility(selectedSimSlot)
    }

    var primarySheetProgress by remember { mutableFloatStateOf(0f) }
    var securitySheetProgress by remember { mutableFloatStateOf(0f) }
    var calendarSheetProgress by remember { mutableFloatStateOf(0f) }

    val purchaseAlertState = rememberPurchaseAlertState(planStatus, prefs)

    val isUpdateModalOpen = updateCheckResult != null && updateCheckResult!!.isUpdateAvailable

    var isCalendarOpen by remember { mutableStateOf(false) }
    val isOtherDialogOpen = widgetPromptVisible || showPhonePermissionRequiredDialog ||
        showSecurityPinGate || showMatrixTerminal || showStableReleaseDialog ||
        showWhatsNewDialog || pendingPurchaseCode != null || nonCubacelSimAlert != null ||
        missingSimAlertSlot != null || isUpdateModalOpen ||
            (ussdState !is UssdUiState.Idle && ussdState !is UssdUiState.Executing)

    val isAnyDialogOnlyOpen = isOtherDialogOpen || r18EtecsaDialogId != null
    // Matrix is an in-tree full-screen overlay rather than a native dialog.
    val matrixBlurFraction by animateFloatAsState(
        targetValue = if (showMatrixTerminal) 1f else 0f,
        animationSpec = tween(R21MotionPolicy.ModalDurationMs), label = "MatrixBackdrop"
    )
    val activeSheetProgress = maxOf(primarySheetProgress, securitySheetProgress, calendarSheetProgress)
    val backgroundBlurRadius = if (disableBlurEffects) 0.dp else (R21MotionPolicy.MaxBlurDp.dp * matrixBlurFraction)
    val backgroundOverlayAlpha = 0.25f * matrixBlurFraction


    val guidedAnchors = remember { GuidedAnchors() }
    val guidedLifecycle by LocalLifecycleOwner.current.lifecycle.currentStateFlow.collectAsState()
    var subscriptionsEpoch by remember { mutableIntStateOf(0) }
    val canReadSims = PermissionUtils.hasPhoneStatePermission(context)
    DisposableEffect(context, canReadSims) {
        val manager = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? android.telephony.SubscriptionManager
        val listener = object : android.telephony.SubscriptionManager.OnSubscriptionsChangedListener() {
            override fun onSubscriptionsChanged() { subscriptionsEpoch++ }
        }
        var registered = false
        if (manager != null && canReadSims) {
            registered = runCatching {
                if (Build.VERSION.SDK_INT >= 30) manager.addOnSubscriptionsChangedListener(context.mainExecutor, listener)
                else manager.addOnSubscriptionsChangedListener(listener)
            }.isSuccess
        }
        onDispose { if (registered) runCatching { manager?.removeOnSubscriptionsChangedListener(listener) } }
    }
    LaunchedEffect(guidedLifecycle, subscriptionsEpoch, canReadSims, isAnyUssdRunning) {
        if (guidedLifecycle == Lifecycle.State.RESUMED && !isAnyUssdRunning) {
            repeat(20) {
                if (viewModel.refreshDetectedSims()) return@LaunchedEffect
                delay(300)
            }
        }
    }
    val r18EtecsaHardBlocked = externalModalBlocked || showAbout || widgetPromptVisible || isCalendarOpen ||
        isOtherDialogOpen || showPhonePermissionRequiredDialog || showPlanesSheet || showGuideSheet ||
        showSettingsSheet || showSecuritySettings || showChangelogSheet || showQuickActionSelector ||
        activeSheetProgress > 0.001f || isAnyUssdRunning || ussdState !is UssdUiState.Idle || showUssdTutorial
    val educationBlocked = guidedLifecycle != Lifecycle.State.RESUMED || widgetPromptVisible || isCalendarOpen || isAnyDialogOnlyOpen || showPhonePermissionRequiredDialog ||
        showPlanesSheet || showGuideSheet || showSettingsSheet || showSecuritySettings ||
        showChangelogSheet || showQuickActionSelector || activeSheetProgress > 0.001f ||
        isRefreshing || ussdState is UssdUiState.Executing || r18EtecsaDialogId != null
    val tourActive = showUssdTutorial && !educationBlocked
    val refreshAnchor = guidedAnchors.entries[GuidedTarget.Refresh]?.takeIf { it.bounds.width > 0 && it.bounds.height > 0 }
    val coachActive = onboardingComplete && !coachMarkCompleted && !showUssdTutorial &&
        !educationBlocked && refreshAnchor != null
    val allowOpenSync = hasPhonePermission && !externalModalBlocked && !showUssdTutorial &&
        coachMarkCompleted && onboardingComplete && guidedLifecycle == Lifecycle.State.RESUMED
    LaunchedEffect(allowOpenSync, selectedSimSlot) {
        if (allowOpenSync) viewModel.refreshWhenBackgroundPaused(selectedSimSlot)
    }
    val r18EtecsaCanPresent = !r18EtecsaHardBlocked && guidedLifecycle == Lifecycle.State.RESUMED &&
        !coachActive && !isRefreshing && pendingAction == null && !r18EtecsaChecking
    LaunchedEffect(r18EtecsaVisible, r18EtecsaHardBlocked, r18EtecsaCanPresent, r18EtecsaRequestId,
        r18EtecsaDialogId, r18EtecsaRows, isSimpleMode) {
        if (!r18EtecsaVisible) {
            r18EtecsaRequestId = null
            r18EtecsaDialogId = null
            r18EtecsaManual = false
        } else if (isSimpleMode && !r18EtecsaManual && r18EtecsaDialogId != null) {
            // An explicit switch to Simple hides/cancels an automatic session without acknowledging it.
            r18EtecsaDialogId = null
        } else if (r18EtecsaCanPresent && r18EtecsaDialogId == null) {
            val manual = r18EtecsaRequestId
            if (manual != null) {
                r18EtecsaRequestId = null
                if (com.ams.megascu.etecsa.EtecsaCatalog.apps.any { it.id == manual }) {
                    r18EtecsaManual = true
                    r18EtecsaDialogId = manual
                }
            } else if (!isSimpleMode) {
                r18EtecsaManual = false
                r18EtecsaDialogId = com.ams.megascu.etecsa.R18EtecsaNoticeState.next(prefs, r18EtecsaRows)?.app?.id
            }
        }
    }
    val guidedState = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    LaunchedEffect(showUssdTutorial) {
        if (!showUssdTutorial) guidedState.removeState("guided_home_tour")
    }
    WidgetPromptController(
        enabled = !showUssdTutorial && !(onboardingComplete && !coachMarkCompleted) && !educationBlocked,
        onVisibilityChanged = { widgetPromptVisible = it }
    )
    val refreshOnce = remember(coachMarkCompleted, isSimpleMode) { CoachRefreshOnce() }
    val refreshHome: () -> Unit = {
        val refresh = { safeRunUssd { viewModel.refreshAllStatus(simSlot = selectedSimSlot) } }
        if (!coachMarkCompleted && coachActive) {
            refreshOnce.run {
                viewModel.completeCoachMark()
                refresh()
            }
        } else if (!showUssdTutorial) {
            refresh()
        }
    }

    var aboutRoot by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var aboutTrigger by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var aboutOrigin by remember { mutableStateOf<R22Origin?>(null) }
    var restoreAboutFocus by remember { mutableStateOf(false) }
    val aboutFocusRequester = remember { androidx.compose.ui.focus.FocusRequester() }
    R22AboutTransition(
        open = showAbout,
        origin = aboutOrigin,
        disableBlurEffects = disableBlurEffects,
        modifier = Modifier.fillMaxSize().r22CaptureBounds { aboutRoot = it }
    ) { about ->
    if (about) {
        R132AboutScreen(
            active = showAbout,
            onDismiss = { showAbout = false },
            onOpenChangelog = { showChangelogSheet = true }
        )
        if (showAbout && showChangelogSheet) {
            ChangelogBottomSheet(onDismiss = { showChangelogSheet = false })
        }
    } else {
    Box(modifier = Modifier.fillMaxSize().r15DestinationInput(!showAbout)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (backgroundBlurRadius > 0.dp) Modifier.blur(backgroundBlurRadius) else Modifier)
        ) {
            CompositionLocalProvider(
                LocalGuidedAnchors provides guidedAnchors,
                LocalGuidedCoach provides coachActive
            ) {
            val homeRefreshContainer: @Composable (@Composable () -> Unit) -> Unit = { content ->
            PullToRefreshBox(
                isRefreshing = isPullRefreshing,
                onRefresh = refresh@{
                    if (tourActive || coachActive) return@refresh
                    isPullRefreshing = true
                    safeRunUssd { viewModel.refreshAllStatus(simSlot = selectedSimSlot) }
                    if (!viewModel.isRefreshing.value) isPullRefreshing = false
                },
                state = pullRefreshState,
                modifier = Modifier.fillMaxSize().then(
                    if (tourActive || coachActive) Modifier.guidedPointerGate(
                        allow = { if (coachActive) refreshAnchor?.bounds else null },
                        obscureSemantics = tourActive
                    ) else Modifier
                ),
                indicator = {
                    if (isPullRefreshing) {
                        PullToRefreshDefaults.LoadingIndicator(
                            state = pullRefreshState,
                            isRefreshing = true,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .statusBarsPadding()
                                .zIndex(50f),
                            color = MaterialTheme.colorScheme.primary,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                    } else {
                        PullToRefreshDefaults.Indicator(
                            state = pullRefreshState,
                            isRefreshing = false,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .statusBarsPadding()
                                .zIndex(50f),
                            color = MaterialTheme.colorScheme.primary,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                    }
                }
            ) { content() }
            }
            val homeTopBar: @Composable () -> Unit = {
                    val isDynamicColorActive = useDynamicColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    val iconBgColor = if (isDynamicColorActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.primary
                    val iconTintColor = if (isDynamicColorActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onPrimary
                    var isMegasBold by remember { mutableStateOf(false) }

                    TopAppBar(
                        modifier = Modifier.hideFromGuidedCoach(),
                        title = {
                            AnimatedVisibility(
                                visible = !LocalStartupSplashVisible.current,
                                enter = EnterTransition.None,
                                exit = ExitTransition.None
                            ) {
                            val startupVisibility = this
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .padding(vertical = 4.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .pointerInput(Unit) {
                                        detectTapGestures(
                                            onTap = {
                                                isMegasBold = !isMegasBold
                                            },
                                            onLongPress = { showMatrixTerminal = true }
                                        )
                                    }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 6.dp, vertical = 4.dp)
                                        .startupSharedBounds("startup-icon", startupVisibility)
                                        .size(42.dp)
                                        .graphicsLayer { rotationZ = -5f }
                                        .shadow(
                                            elevation = 4.dp,
                                            shape = RoundedCornerShape(13.dp),
                                            spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                                            ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                                        )
                                        .background(
                                            color = iconBgColor,
                                            shape = RoundedCornerShape(13.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        painter = painterResource(id = R.drawable.ic_launcher_foreground),
                                        contentDescription = "App Icon",
                                        tint = iconTintColor,
                                        modifier = Modifier
                                            .requiredSize(68.dp)
                                            .graphicsLayer { rotationZ = 5f }
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                AnimatedContent(
                                    modifier = Modifier.startupSharedBounds("startup-name", startupVisibility),
                                    targetState = isMegasBold,
                                    transitionSpec = {
                                        fadeIn(animationSpec = tween(durationMillis = 300)) togetherWith
                                                fadeOut(animationSpec = tween(durationMillis = 300))
                                    },
                                    label = "TitleEmphasisTransition"
                                ) { boldMegas ->
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = "Megas",
                                            style = MaterialTheme.typography.titleLarge.copy(
                                                fontWeight = if (boldMegas) FontWeight.Bold else FontWeight.Medium,
                                                fontSize = 22.sp
                                            ),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = "CU",
                                            style = MaterialTheme.typography.titleLarge.copy(
                                                fontWeight = if (boldMegas) FontWeight.Medium else FontWeight.Bold,
                                                fontSize = 22.sp
                                            ),
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                    }
                                }
                            }
                            }
                        },
                        actions = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                val aboutHomeReady = LocalR26HomeReady.current
                                LaunchedEffect(aboutHomeReady, restoreAboutFocus) {
                                    if (aboutHomeReady && restoreAboutFocus) {
                                        restoreAboutFocus = false
                                        runCatching { aboutFocusRequester.requestFocus() }
                                    }
                                }
                                ExpressiveIconButton(
                                    onClick = {
                                        restoreAboutFocus = true
                                        aboutOrigin = r22Origin(aboutTrigger, aboutRoot)
                                        showAbout = true
                                    },
                                    modifier = Modifier.testTag("btn_about").focusRequester(aboutFocusRequester).r22CaptureBounds { aboutTrigger = it }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Info,
                                        contentDescription = "Acerca de",
                                        tint = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                                ExpressiveIconButton(
                                    onClick = {
                                        val nextMode = when (themeMode) {
                                            "LIGHT" -> "DARK"
                                            "DARK" -> "SYSTEM"
                                            else -> "LIGHT"
                                        }
                                        viewModel.setThemeMode(nextMode)
                                    },
                                    modifier = Modifier.testTag("btn_theme_toggle")
                                ) {
                                    val iconRes = when (themeMode) {
                                        "LIGHT" -> Icons.Rounded.LightMode
                                        "DARK" -> Icons.Rounded.DarkMode
                                        else -> Icons.Rounded.BrightnessAuto
                                    }
                                    Icon(
                                        imageVector = iconRes,
                                        contentDescription = "Cambiar Tema",
                                        tint = MaterialTheme.colorScheme.onBackground
                                    )
                                }
                                Box(contentAlignment = Alignment.TopEnd) {
                                    ExpressiveIconButton(
                                        onClick = { showSettingsSheet = true },
                                        modifier = Modifier
                                            .padding(end = 4.dp)
                                            .testTag("btn_settings")
                                            .guidedAnchor(GuidedTarget.Settings, 18)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Settings,
                                            contentDescription = "Configuración",
                                            tint = MaterialTheme.colorScheme.onBackground
                                        )
                                    }

                                    androidx.compose.animation.AnimatedVisibility(
                                        visible = hasPendingUpdateBadge,
                                        enter = fadeIn(
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        ) + scaleIn(
                                            initialScale = 0.2f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        ),
                                        exit = fadeOut(
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        ) + scaleOut(
                                            targetScale = 0.2f,
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        )
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .padding(top = 8.dp, end = 9.dp)
                                                .size(9.dp)
                                                .background(Color(0xFFE53935), CircleShape)
                                                .testTag("settings_update_badge_dot")
                                        )
                                    }
                                }
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent
                        )
                    )
                }
                val homeBottomBar: @Composable () -> Unit = {
                    if (!isSimpleMode) {
                        MegasBottomBar(
                            onOpenPlanes = { showPlanesSheet = true },
                            onOpenGuide = { showGuideSheet = true },
                            onRefresh = refreshHome,
                            isRefreshing = isRefreshing,
                            useWavyProgress = useWavyProgress,
                            refreshIndicatorType = refreshIndicatorType,
                            disableBlur = disableBlurEffects,
                            hasPurchaseAlert = purchaseAlertState.hasAlert,
                            onOpenSettings = { showSettingsSheet = true },
                            onShowAbout = { restoreAboutFocus = false; aboutOrigin = null; showAbout = true }
                        )
                    }
                }
                val homeSimpleFab: @Composable () -> Unit = {
                    if (isSimpleMode) {
                        SimpleModeRefreshFab(
                            onClick = refreshHome,
                            modifier = Modifier.guidedAnchor(GuidedTarget.Refresh, 20),
                            isRefreshing = isRefreshing,
                            useWavyProgress = useWavyProgress,
                            refreshIndicatorType = refreshIndicatorType
                        )
                    }
                }
                val homeSimpleResources: @Composable () -> Unit = {
                            com.ams.megascu.ui.components.SimplePriorityStatusCard(
                                planStatus = planStatus,
                                selectedSimSlot = selectedSimSlot,
                                dualSimEnabled = dualSimEnabled,
                                hasPurchaseAlert = purchaseAlertState.hasAlert,
                                onSelectSimSlot = { viewModel.selectSimSlot(it, context) },
                                onUserSelectSimSlot = selectSimWithFeedback,
                                onExecuteConsulta = { code, title -> safeRunUssd { viewModel.executeUssdQuery(code, title = title, simSlot = selectedSimSlot) } },
                                onRefresh = { safeRunUssd { viewModel.refreshAllStatus(simSlot = selectedSimSlot) } },
                                onOpenPlanes = { showPlanesSheet = true }
                            )
                }
                val homeSimpleLoading: @Composable () -> Unit = {
                            AnimatedVisibility(visible = isRefreshing || ussdState is UssdUiState.Executing) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 12.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    if (useWavyProgress) {
                                        com.ams.megascu.ui.components.LinearWavyProgressIndicator(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(com.ams.megascu.ui.components.LoadingIndicatorsConfig.linearWavyHeight.dp),
                                            color = MaterialTheme.colorScheme.primary,
                                            trackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                                        )
                                    } else {
                                        LinearProgressIndicator(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(com.ams.megascu.ui.components.LoadingIndicatorsConfig.linearIndetHeight.dp)
                                                .clip(RoundedCornerShape(com.ams.megascu.ui.components.LoadingIndicatorsConfig.linearIndetCornerRadius.dp)),
                                            color = MaterialTheme.colorScheme.primary,
                                            trackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = if (ussdState is UssdUiState.Executing) {
                                            "Ejecutando consulta USSD: ${(ussdState as UssdUiState.Executing).code}..."
                                        } else {
                                            "Actualizando datos..."
                                        },
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                }
                val homeExpertResources: @Composable () -> Unit = {
                            PriorityStatusCard(
                                planStatus = planStatus,
                                disableBlurEffects = disableBlurEffects,
                                selectedSimSlot = selectedSimSlot,
                                dualSimEnabled = dualSimEnabled,
                                onSelectSimSlot = { viewModel.selectSimSlot(it, context) },
                                onUserSelectSimSlot = selectSimWithFeedback,
                                onExecuteConsulta = { code, title -> safeRunUssd { viewModel.executeUssdQuery(code, title = title, simSlot = selectedSimSlot) } },
                                onCalendarOpenChanged = { isCalendarOpen = it },
                                onCalendarProgress = { calendarSheetProgress = it },
                                onCardClick = { safeRunUssd { viewModel.refreshAllStatus(simSlot = selectedSimSlot) } }
                            )
                }
                val homeExpertLoading: @Composable () -> Unit = {
                        AnimatedVisibility(visible = isRefreshing || ussdState is UssdUiState.Executing) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (useWavyProgress) {
                                    com.ams.megascu.ui.components.LinearWavyProgressIndicator(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(com.ams.megascu.ui.components.LoadingIndicatorsConfig.linearWavyHeight.dp),
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                                    )
                                } else {
                                    LinearProgressIndicator(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(com.ams.megascu.ui.components.LoadingIndicatorsConfig.linearIndetHeight.dp)
                                            .clip(RoundedCornerShape(com.ams.megascu.ui.components.LoadingIndicatorsConfig.linearIndetCornerRadius.dp)),
                                        color = MaterialTheme.colorScheme.primary,
                                        trackColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (ussdState is UssdUiState.Executing) {
                                        "Ejecutando consulta USSD: ${(ussdState as UssdUiState.Executing).code}..."
                                    } else {
                                        "Actualizando datos USSD..."
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                }
                val homeConsumption: @Composable () -> Unit = {
                                UsageHistoryChart(
                                    usageHistory = remember(usageHistory, selectedSimSlot) { usageHistory.filter { it.simSlot == selectedSimSlot } },
                                    planStatus = planStatus,
                                    onRequestRefresh = { safeRunUssd { viewModel.refreshAllStatus(simSlot = selectedSimSlot) } },
                                    hasUsagePermission = hasUsageStatsPermission,
                                    onRequestPermission = onRequestUsageStatsPermission,
                                    useAlternativeEstimator = useAlternativeUsageEstimator,
                                    onToggleAlternativeEstimator = { viewModel.setUseAlternativeUsageEstimator(it) }
                                )
                }
                val homeOperations: @Composable () -> Unit = {
                                ConsultasSection(
                                    modifier = Modifier.guidedAnchor(GuidedTarget.Queries, 24),
                                    planStatus = planStatus,
                                    disableBlur = disableBlurEffects,
                                    isBusy = isAnyUssdRunning,
                                    activeQuery = ussdState.takeIf { it.origin == com.ams.megascu.ui.viewmodel.UssdPresentationOrigin.QuickQueries } as? UssdUiState.Executing,
                                    resultState = ussdState.takeIf { it.origin == com.ams.megascu.ui.viewmodel.UssdPresentationOrigin.QuickQueries },
                                    onExecuteConsulta = { code, title -> if (!isAnyUssdRunning) safeRunUssd { viewModel.executeUssdQuery(code, title = title, simSlot = selectedSimSlot, origin = com.ams.megascu.ui.viewmodel.UssdPresentationOrigin.QuickQueries) } }
                                )

                                Spacer(modifier = Modifier.height(24.dp))

                                // Main Action Area: Botón de acción rápida configurable
                                val isQuickActionProtected = securityEnabled && (protectionScope == "PURCHASES" || protectionScope == "BOTH") && quickActionCode.contains("*133*")
                                MainActionButton(
                                    quickActionCode = quickActionCode,
                                    quickActionLabel = quickActionLabel,
                                    isPinProtected = isQuickActionProtected,
                                    loading = viewModel.activeQuickAction.collectAsStateWithLifecycle().value == quickActionCode,
                                    onConfigureClick = { showQuickActionSelector = true },
                                    onExecuteClick = { code ->
                                        if (isAnyUssdRunning || viewModel.ussdExecutor.isBusy()) return@MainActionButton
                                        if (code.startsWith("*133*") && code !in setOf("*133*1#", "*133*2#", "*133*3#")) {
                                            quickPurchaseCode = code
                                            showPlanesSheet = true
                                        } else if (code.startsWith("*133*") && securityEnabled && (protectionScope == "PURCHASES" || protectionScope == "BOTH")) {
                                            requestPurchaseAuth(code, selectedSimSlot, com.ams.megascu.data.ussd.SimOperatorUtils.getSubscriptionIdForSlot(context, selectedSimSlot))
                                        } else {
                                            val title = if (quickActionLabel.isNotBlank()) quickActionLabel else "Consulta Rápida"
                                            safeRunUssd { viewModel.executeUssdQuery(code, title = title, simSlot = selectedSimSlot, showLoading = false,
                                                origin = com.ams.megascu.ui.viewmodel.UssdPresentationOrigin.QuickAction) }
                                        }
                                    }
                                )

                                if (r18EtecsaVisible) {
                                    Spacer(Modifier.height(24.dp))
                                    EtecsaAppsCard(prefs, onOpenApp = { r18EtecsaRequestId = it })
                                }
                }
                R192HomeCommandCenter(
                    simple = isSimpleMode,
                    // Guided tours depend on the compact anchors and a single scroll path.
                    allowSplit = !tourActive && !coachActive,
                    busy = isAnyUssdRunning,
                    refreshContainer = homeRefreshContainer,
                    topBar = homeTopBar,
                    bottomBar = homeBottomBar,
                    simpleFab = homeSimpleFab,
                    resources = {
                        CompositionLocalProvider(LocalResourceUpdateStamp provides resourceStamp) {
                            if (isSimpleMode) homeSimpleResources() else homeExpertResources()
                        }
                    },
                    loading = {
                        if (isSimpleMode) homeSimpleLoading() else homeExpertLoading()
                        val confirmation = refreshConfirmation?.takeIf { it.simSlot == selectedSimSlot && !isRefreshing && !showAbout }
                        RefreshConfirmationBanner(confirmation, onPresented = { id ->
                            if (feedbackLifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) && viewModel.claimRefreshFeedback(id)) {
                                haptic.megasFeedback(MegasFeedback.Confirm)
                            }
                        })
                    },
                    consumption = homeConsumption,
                    operations = homeOperations,
                    onOpenPlans = { showPlanesSheet = true },
                    onRefresh = refreshHome,
                    refreshing = isRefreshing
                )
            }
        }

        // Capa de oscurecimiento de fondo (atrás de hojas y diálogos)
        if (backgroundOverlayAlpha > 0.001f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = backgroundOverlayAlpha))
                    .pointerInput(Unit) {}
            )
        }

        // Sheets and Dialogs
         if (!showAbout) {
            if (showPlanesSheet) {
                PlanesBottomSheet(
                    planStatus = planStatus,
                    onDismiss = { showPlanesSheet = false; quickPurchaseCode = null },
                    simSlot = selectedSimSlot,
                    isBusy = isAnyUssdRunning || viewModel.ussdExecutor.isBusy(),
                    isEmulator = viewModel.ussdExecutor.isEmulator(),
                    initialPurchaseCode = quickPurchaseCode,
                    onSelectPlan = { /* compatibility: production uses onConfirmedPurchase */ },
                    onConfirmedPurchase = { code, slot, subscription ->
                        if (slot != selectedSimSlot || (!viewModel.ussdExecutor.isEmulator() &&
                                (subscription == null || subscription != com.ams.megascu.data.ussd.SimOperatorUtils.getSubscriptionIdForSlot(context, slot)))) {
                            android.widget.Toast.makeText(context, "La SIM cambió. Confirma de nuevo.", android.widget.Toast.LENGTH_LONG).show()
                        } else if (securityEnabled && (protectionScope == "PURCHASES" || protectionScope == "BOTH")) {
                            requestPurchaseAuth(code, slot, subscription)
                        } else {
                            safeRunUssd { viewModel.executePurchaseUssd(code, slot) }
                        }
                        showPlanesSheet = false 
                    },
                    onRequestRefresh = { safeRunUssd { viewModel.refreshAllStatus(simSlot = selectedSimSlot) } },
                    disableBlur = disableBlurEffects,
                    onProgress = { primarySheetProgress = it }
                )
            }
            if (showGuideSheet) {
                GuideBottomSheet(
                    simple = isSimpleMode,
                    disableBlur = disableBlurEffects,
                    onDismiss = { showGuideSheet = false },
                    onStartInteractiveTutorial = {
                        showGuideSheet = false
                        showUssdTutorial = true
                    },
                    onExecuteConsulta = { code, title ->
                        safeRunUssd { viewModel.executeUssdQuery(code, title = title, simSlot = selectedSimSlot) }
                        showGuideSheet = false
                    },
                    onProgress = { primarySheetProgress = it }
                )
            }
            if (showQuickActionSelector) {
                QuickActionSelectorBottomSheet(
                    currentCode = quickActionCode,
                    disableBlur = disableBlurEffects,
                    onDismiss = { showQuickActionSelector = false },
                    onSelectCode = { code, label ->
                        viewModel.setQuickAction(code, label)
                    },
                    onProgress = { primarySheetProgress = it }
                )
            }
            
            if (pendingPurchaseCode != null) {
                AuthDialog(
                    correctPin = securityPin,
                    biometricsEnabled = biometricsEnabled,
                    onAuthSuccess = {
                        val code = pendingPurchaseCode
                        val target = pendingPurchaseSim
                        pendingPurchaseCode = null
                        pendingPurchaseSim = null
                        if (code != null && target != null) {
                            val (slot, subscription) = target
                            val current = com.ams.megascu.data.ussd.SimOperatorUtils.getSubscriptionIdForSlot(context, slot)
                            if (slot == selectedSimSlot && ((subscription != null && subscription == current) ||
                                    viewModel.ussdExecutor.isEmulator())) {
                                safeRunUssd { viewModel.executePurchaseUssd(code, slot) }
                            } else {
                                android.widget.Toast.makeText(context, "La SIM cambió o no está disponible. Confirma la compra de nuevo.", android.widget.Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    onDismiss = { pendingPurchaseCode = null; pendingPurchaseSim = null }
                )
            }

            
            if (showSettingsSheet) {
                SettingsBottomSheet(
                    smsAlertsEnabled = smsAlertsEnabled,
                    dailyLimitAlertsEnabled = dailyLimitAlertsEnabled,
                    dataThresholdAlertEnabled = dataThresholdAlertEnabled,
                    dataThresholdPercent = dataThresholdPercent,
                    expirationAlertDays = expirationAlertDays,
                    secondExpirationAlertEnabled = secondExpirationAlertEnabled,
                    secondExpirationAlertDays = secondExpirationAlertDays,
                    rechargeAlertEnabled = rechargeAlertEnabled,
                    isSimpleMode = isSimpleMode,
                    useMonospace = useMonospace,
                    useDynamicColors = useDynamicColors,
                    disableBlurEffects = disableBlurEffects,
                    paletteStyle = paletteStyle,
                    dualSimEnabled = dualSimEnabled,
                    detectedSims = detectedSims,
                    themeMode = themeMode,
                    isAmoledMode = isAmoledMode,
                    syncIntervalHours = syncIntervalHours,
                    lowDataThresholdMb = lowDataThresholdMb,
                    onToggleDynamicColors = { viewModel.toggleDynamicColors(it) },
                    onToggleDisableBlurEffects = { viewModel.setDisableBlurEffects(it) },
                    onSelectPaletteStyle = { viewModel.setPaletteStyle(it) },
                    onToggleAmoledMode = { viewModel.setAmoledMode(it) },
                    onToggleSmsAlerts = { viewModel.toggleSmsAlerts(it) },
                    onToggleDailyLimitAlerts = { viewModel.toggleDailyLimitAlerts(it) },
                    onToggleDataThresholdAlerts = { viewModel.toggleDataThresholdAlerts(it) },
                    onSelectDataThresholdPercent = { viewModel.setDataThresholdPercent(it) },
                    onSelectExpirationAlertDays = { viewModel.setExpirationAlertDays(it) },
                    onToggleSecondExpirationAlert = { viewModel.setSecondExpirationAlertEnabled(it) },
                    onSelectSecondExpirationAlertDays = { viewModel.setSecondExpirationAlertDays(it) },
                    onToggleRechargeAlerts = { viewModel.toggleRechargeAlerts(it) },
                    onToggleSimpleMode = { viewModel.toggleSimpleMode(it) },
                    onToggleMonospace = { viewModel.toggleMonospaceFont(it) },
                    onToggleDualSim = { viewModel.toggleDualSim(it, context) },
                    onSelectThemeMode = { viewModel.setThemeMode(it) },
                    onSelectSyncInterval = { viewModel.setSyncIntervalHours(it) },
                    onSelectLowDataThreshold = { viewModel.setLowDataThresholdMb(it) },
                    onClearData = { viewModel.clearAllData() },
                    onResetCoachMark = { viewModel.restartCoachMark() },
                    onStartTutorial = {
                        showSettingsSheet = false
                        showUssdTutorial = true
                    },
                    onResetOnboarding = { viewModel.resetOnboarding() },
                    onOpenSecurity = { showSecurityPinGate = true },
                    onRequestPermissions = onRequestPermissions,
                    onRequestNotificationPermission = onRequestNotificationPermission,
                    onRequestUsageStatsPermission = onRequestUsageStatsPermission,
                    hasPhonePermission = hasPhonePermission,
                    hasNotificationPermission = hasNotificationPermission,
                    hasUsageStatsPermission = hasUsageStatsPermission,
                    useAlternativeUsageEstimator = useAlternativeUsageEstimator,
                    onToggleAlternativeUsageEstimator = { viewModel.setUseAlternativeUsageEstimator(it) },
                    onExecuteConsulta = { code, title ->
                        safeRunUssd { viewModel.executeUssdQuery(code, title = title, simSlot = selectedSimSlot) }
                    },
                    onExecutePurchase = { code ->
                        safeRunUssd { viewModel.executePurchaseUssd(code, selectedSimSlot) }
                    },
                    onDismiss = {
                        showSecuritySettings = false
                        showSecurityPinGate = false
                        showSettingsSheet = false
                    },
                    onProgress = { primarySheetProgress = it },
                    obscuringSheetProgress = securitySheetProgress
                )
            }

            if (showSecurityPinGate && showSettingsSheet) {
                if (securityPin.isBlank()) {
                    PinSetupDialog(
                        onPinSet = { pin ->
                            viewModel.setSecurityPin(pin)
                            viewModel.setSecurityEnabled(true)
                            onSecurityUnlocked()
                            showSecurityPinGate = false
                            showSecuritySettings = true
                        },
                        onDismiss = { showSecurityPinGate = false }
                    )
                } else {
                    AuthDialog(
                        correctPin = securityPin,
                        biometricsEnabled = false,
                        compact = true,
                        onAuthSuccess = {
                            showSecurityPinGate = false
                            showSecuritySettings = true
                        },
                        onDismiss = { showSecurityPinGate = false }
                    )
                }
            }
            if (showSecuritySettings) {
                com.ams.megascu.ui.components.SecuritySettingsDialog(
                    viewModel = viewModel,
                    onDismiss = { showSecuritySettings = false },
                    onSecurityUnlocked = onSecurityUnlocked,
                    onProgress = { securitySheetProgress = it }
                )
            }
            if (showChangelogSheet) {
                ChangelogBottomSheet(
                    onDismiss = { showChangelogSheet = false },
                    onProgress = { primarySheetProgress = it }
                )
            }
            if (showMatrixTerminal) {
                com.ams.megascu.ui.components.MatrixTerminalDialog(
                    onAmoledChange = { active -> viewModel.setEasterEggAmoledActive(active) },
                    onDismiss = { showMatrixTerminal = false }
                )
            }

            if (showStableReleaseDialog) {
                StableReleaseDialog(
                    onDismiss = { showStableReleaseDialog = false },
                    onContinue = {
                        showStableReleaseDialog = false
                        showWhatsNewDialog = true
                    }
                )
            }
            if (showWhatsNewDialog) {
                com.ams.megascu.ui.components.WhatsNewDialog(
                    onDismiss = { showWhatsNewDialog = false },
                    onViewFullChangelog = {
                        showWhatsNewDialog = false
                        showChangelogSheet = true
                    }
                )
            }

            if (updateCheckResult != null && updateCheckResult!!.isUpdateAvailable) {
                UpdateAvailableDialog(
                    updateResult = updateCheckResult!!,
                    onDismiss = { viewModel.dismissUpdateDialog() }
                )
            }

            if (tourActive) {
                guidedState.SaveableStateProvider("guided_home_tour") {
                    GuidedTour(guidedAnchors, isSimpleMode, disableBlurEffects = disableBlurEffects, onDismiss = {
                        showUssdTutorial = false
                        guidedState.removeState("guided_home_tour")
                    })
                }
            } else if (coachActive && refreshAnchor != null) {
                GuidedRefreshCoach(refreshAnchor, onDismiss = { viewModel.completeCoachMark() })
            }

            // Full-screen overlay removed so system USSD prompts (e.g. reply 1 to buy) remain visible and unobscured.

            // Shared result dialog; do not cover the system USSD prompts while executing.
            if (ussdState is UssdUiState.Success || ussdState is UssdUiState.Error) {
                UssdResultDialog(
                    state = ussdState,
                    onDismiss = { viewModel.dismissUssdDialog() },
                    onBuyPlan = {
                        viewModel.dismissUssdDialog()
                        showPlanesSheet = true
                    }
                )
            }

            // Alerta de SIM no compatible con Cubacel
            nonCubacelSimAlert?.let { alertDetails ->
                R21AlertDialog(
                    onDismissRequest = { viewModel.dismissNonCubacelAlert() },
                    modifier = Modifier.expressiveModalEntrance(),
                    shape = RoundedCornerShape(28.dp),
                    icon = { ExpressiveStatusIcon(Icons.Rounded.SimCard, error = true) },
                    title = {
                        Text(
                            text = "SIM no compatible con Cubacel",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    },
                    text = {
                        Text(
                            text = "La tarjeta SIM en la Ranura ${alertDetails.simSlot} ('${alertDetails.operatorName}') no pertenece a la operadora Cubacel (ETECSA).\n\nMegasCU es una aplicación diseñada exclusivamente para la red móvil de Cuba. Se ha bloqueado la ejecución de códigos USSD en esta SIM para evitar llamadas o cobros no deseados.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    confirmButton = {
                        ExpressiveButton(
                            onClick = {
                                viewModel.dismissNonCubacelAlert()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            )
                        ) {
                            Text("Entendido", fontWeight = FontWeight.Bold)
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.surface
                )
            }

            // Alerta de SIM no detectada o no instalada
            missingSimAlertSlot?.let { slot ->
                R21AlertDialog(
                    onDismissRequest = { viewModel.dismissMissingSimAlert() },
                    modifier = Modifier.expressiveModalEntrance(),
                    shape = RoundedCornerShape(28.dp),
                    icon = { ExpressiveStatusIcon(Icons.Rounded.SimCard, error = true) },
                    title = {
                        Text(
                            text = "Segunda SIM no detectada",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    },
                    text = {
                        Text(
                            text = "No se detectó una segunda tarjeta SIM (SIM $slot) instalada o activa en el dispositivo.\n\nAsegúrate de tener una tarjeta SIM insertada en la ranura $slot para poder consultar o gestionar esta línea.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    confirmButton = {
                        ExpressiveButton(
                            onClick = {
                                viewModel.dismissMissingSimAlert()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            )
                        ) {
                            Text("Entendido", fontWeight = FontWeight.Bold)
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.surface
                )
            }

            // Alerta de permiso telefónico faltante para ejecutar consultas
            if (showPhonePermissionRequiredDialog) {
                val context = LocalContext.current
                R21AlertDialog(
                    onDismissRequest = { showPhonePermissionRequiredDialog = false },
                    modifier = Modifier.expressiveModalEntrance(),
                    shape = RoundedCornerShape(28.dp),
                    icon = { ExpressiveStatusIcon(Icons.Rounded.Call) },
                    title = {
                        Text(
                            text = "Permiso de Teléfono Necesario",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    },
                    text = {
                        Text(
                            text = "MegasCU requiere permisos de Teléfono para consultar automáticamente tus saldos, megas y planes mediante la red móvil de Cubacel.\n\nPuedes conceder el permiso ahora o abrir los ajustes del sistema.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    confirmButton = {
                        ExpressiveButton(
                            onClick = {
                                showPhonePermissionRequiredDialog = false
                                onRequestPermissions()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("dialog_grant_phone_permission")
                        ) {
                            Text("Conceder", fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        ExpressiveTextButton(
                            onClick = {
                                showPhonePermissionRequiredDialog = false
                                PermissionUtils.openAppSettings(context)
                            },
                            modifier = Modifier.testTag("dialog_open_app_settings")
                        ) {
                            Text("Abrir Ajustes")
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.surface
                )
            }
         }
        }
    }
    }
    // Outside AnimatedContent: keep download state while a priority dialog or About is shown.
    if (r18EtecsaVisible) {
        com.ams.megascu.etecsa.EtecsaCatalog.apps.firstOrNull { it.id == r18EtecsaDialogId }?.let { spec ->
            key(spec.id) {
                EtecsaUpdateDialog(spec, prefs, visible = !r18EtecsaHardBlocked && guidedLifecycle == Lifecycle.State.RESUMED &&
                    (!isSimpleMode || r18EtecsaManual), onDismiss = { r18EtecsaDialogId = null })
            }
        }
    }
    }

@Composable
fun SimpleModeRefreshFab(
    onClick: () -> Unit,
    isRefreshing: Boolean,
    useWavyProgress: Boolean,
    refreshIndicatorType: String,
    modifier: Modifier = Modifier
) {
    var isExpanded by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        delay(3500)
        isExpanded = false
    }

    ExtendedFloatingActionButton(
        text = {
            Text(
                text = "Actualizar",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            )
        },
        icon = {
            R28RefreshGlyph(isRefreshing, useWavyProgress, refreshIndicatorType,
                MaterialTheme.colorScheme.onPrimary, 24.dp)
        },
        onClick = { if (!isRefreshing) onClick() },
        expanded = isExpanded && !isRefreshing,
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shape = RoundedCornerShape(20.dp),
        elevation = FloatingActionButtonDefaults.elevation(
            defaultElevation = 2.dp,
            pressedElevation = 4.dp
        ),
        modifier = modifier.testTag("simple_mode_refresh_fab")
            .semantics { if (isRefreshing) disabled() }
    )
}
