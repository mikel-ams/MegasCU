package com.ams.megascu.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import kotlin.math.roundToInt
import com.ams.megascu.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class JourneyStep { Welcome, Features, Permissions, Experience, Alerts, Finish }

@Composable
fun OnboardingScreen(
    onRequestPhonePermission: () -> Unit = {},
    onRequestNotificationPermission: () -> Unit = {},
    onRequestUsageStatsPermission: () -> Unit = {},
    hasPhonePermission: Boolean,
    hasNotificationPermission: Boolean,
    hasUsageStatsPermission: Boolean = false,
    themeMode: String = "SYSTEM",
    useDynamicColors: Boolean = true,
    useMonospace: Boolean = false,
    isSimpleMode: Boolean = false,
    dailyLimitAlertsEnabled: Boolean = true,
    dataThresholdAlertEnabled: Boolean = true,
    dataThresholdPercent: Int = 80,
    expirationAlertDays: Int = 5,
    secondExpirationAlertEnabled: Boolean = false,
    secondExpirationAlertDays: Int = 2,
    onSelectThemeMode: (String) -> Unit = {},
    onToggleDynamicColors: (Boolean) -> Unit = {},
    onToggleMonospace: (Boolean) -> Unit = {},
    onToggleSimpleMode: (Boolean) -> Unit = {},
    onToggleDailyLimitAlerts: (Boolean) -> Unit = {},
    onToggleDataThresholdAlerts: (Boolean) -> Unit = {},
    onSetDataThresholdPercent: (Int) -> Unit = {},
    onSetExpirationAlertDays: (Int) -> Unit = {},
    onToggleSecondExpirationAlert: (Boolean) -> Unit = {},
    onSetSecondExpirationAlertDays: (Int) -> Unit = {},
    onFinish: () -> Unit
) {
    val totalPages = JourneyStep.entries.size
    val lastPage = JourneyStep.Finish.ordinal
    val pagerState = rememberPagerState(pageCount = { totalPages })
    val coroutineScope = rememberCoroutineScope()

    var navigating by remember { mutableStateOf(false) }
    var finished by rememberSaveable { mutableStateOf(false) }
    fun navigate(page: Int) {
        if (navigating || finished || pagerState.isScrollInProgress) return
        navigating = true
        coroutineScope.launch {
            try {
                pagerState.animateScrollToPage(page.coerceIn(0, lastPage))
            } finally {
                navigating = false
            }
        }
    }
    BackHandler(enabled = pagerState.currentPage > 0 || navigating) {
        navigate(pagerState.settledPage - 1)
    }
    var rootPosition by remember { mutableStateOf(Offset.Zero) }
    var footerSlotPos by remember { mutableStateOf<Offset?>(null) }
    var footerSlotSize by remember { mutableStateOf<IntSize?>(null) }
    var finishSlotPos by remember { mutableStateOf<Offset?>(null) }
    var finishSlotSize by remember { mutableStateOf<IntSize?>(null) }
    var viewportTop by remember { mutableStateOf(0f) }
    var viewportBottom by remember { mutableStateOf(0f) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize().onGloballyPositioned { rootPosition = it.positionInRoot() }) {
        val density = LocalDensity.current
        val textMeasurer = rememberTextMeasurer()
        val labelStyle = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
        val rootWidthPx = with(density) { maxWidth.toPx() }
        // Reserve one height for both anchors before moving the CTA. No measurement feedback
        // from the moving button: the pager viewport must not change when the label wraps.
        val availableWidthPx = with(density) { (maxWidth - 48.dp).roundToPx() }.coerceAtLeast(1)
        val backTextWidth = textMeasurer.measure(AnnotatedString("Atrás"), style = labelStyle).size.width
        val fullBackWidth = with(density) { maxOf(58.dp.roundToPx(), backTextWidth + 72.dp.roundToPx()) + 8.dp.roundToPx() }
        val compactBack = availableWidthPx - fullBackWidth < with(density) { 112.dp.roundToPx() }
        val backWidth = if (compactBack) with(density) { 66.dp.roundToPx() } else fullBackWidth
        val actionSlotHeight = with(density) {
            val footerWidth = (availableWidthPx - backWidth).coerceAtLeast(1)
            fun labelHeight(label: String, horizontalPadding: Dp): Dp {
                val width = (footerWidth - horizontalPadding.roundToPx()).coerceAtLeast(1)
                return textMeasurer.measure(AnnotatedString(label), style = labelStyle,
                    constraints = Constraints(maxWidth = width)).size.height.toDp()
            }
            val nextHeight = labelHeight(R134_NEXT_LABEL, 52.dp)
            val finishHeight = labelHeight(R134_FINISH_LABEL, 24.dp)
            val backHeight = textMeasurer.measure(AnnotatedString("Atrás"), style = labelStyle).size.height.toDp()
            maxOf(56.dp, maxOf(nextHeight, finishHeight, 20.dp) + 24.dp,
                maxOf(backHeight, 20.dp) + 28.dp)
        }
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopOnboardingHeader(
                    currentPage = pagerState.currentPage,
                    totalPages = totalPages,
                    onSkip = { navigate(lastPage) }
                )
            },
            bottomBar = {
                BottomNavigationFooter(
                    currentPage = pagerState.currentPage,
                    totalPages = totalPages,
                    onPrev = { navigate(pagerState.settledPage - 1) },
                    actionSlotHeight = actionSlotHeight,
                    compactBack = compactBack,
                    onFooterSlotPositioned = { pos, size ->
                        footerSlotPos = pos
                        footerSlotSize = size
                    }
                )
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        top = innerPadding.calculateTopPadding(),
                        bottom = innerPadding.calculateBottomPadding()
                    )
            ) {
                HorizontalPager(
                    state = pagerState,
                    beyondViewportPageCount = 1,
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    when (JourneyStep.entries[page]) {
                        JourneyStep.Welcome -> WelcomePage()
                        JourneyStep.Features -> FeaturesShowcasePage()
                        JourneyStep.Permissions -> PermissionsPage(
                            hasPhonePermission = hasPhonePermission,
                            hasNotificationPermission = hasNotificationPermission,
                            hasUsageStatsPermission = hasUsageStatsPermission,
                            onRequestPhonePermission = onRequestPhonePermission,
                            onRequestNotificationPermission = onRequestNotificationPermission,
                            onRequestUsageStatsPermission = onRequestUsageStatsPermission
                        )
                        JourneyStep.Experience -> CustomizationPage(
                            modeChoices = { ModeChoices(isSimpleMode, onToggleSimpleMode) },
                            themeMode = themeMode,
                            useDynamicColors = useDynamicColors,
                            useMonospace = useMonospace,
                            onSelectThemeMode = onSelectThemeMode,
                            onToggleDynamicColors = onToggleDynamicColors,
                            onToggleMonospace = onToggleMonospace
                        )
                        JourneyStep.Alerts -> AlertsAndSyncPage(
                            dataThresholdAlertEnabled = dataThresholdAlertEnabled,
                            dataThresholdPercent = dataThresholdPercent,
                            expirationAlertDays = expirationAlertDays,
                            secondExpirationAlertEnabled = secondExpirationAlertEnabled,
                            secondExpirationAlertDays = secondExpirationAlertDays,
                            dailyLimitAlertsEnabled = dailyLimitAlertsEnabled,
                            onToggleDataThresholdAlerts = onToggleDataThresholdAlerts,
                            onSetDataThresholdPercent = onSetDataThresholdPercent,
                            onSetExpirationAlertDays = onSetExpirationAlertDays,
                            onToggleSecondExpirationAlert = onToggleSecondExpirationAlert,
                            onSetSecondExpirationAlertDays = onSetSecondExpirationAlertDays,
                            onToggleDailyLimitAlerts = onToggleDailyLimitAlerts
                        )
                        JourneyStep.Finish -> FinishPage(
                            permissionSummary = "Teléfono: " + permissionStatus(hasPhonePermission) +
                                "\nNotificaciones: " + notificationPermissionStatus(hasNotificationPermission) +
                                "\nUso de datos: " + permissionStatus(hasUsageStatsPermission),
                            notificationsBlocked = android.os.Build.VERSION.SDK_INT >= 33 && !hasNotificationPermission,
                            experienceSummary = (if (isSimpleMode) "Modo Simple" else "Modo Normal") +
                                "\nTema: " + when (themeMode) {
                                    "LIGHT" -> "Claro"
                                    "DARK" -> "Oscuro"
                                    "AMOLED" -> "AMOLED"
                                    else -> "Sistema"
                                } +
                                " · Alertas de consumo " + (if (dataThresholdAlertEnabled || dailyLimitAlertsEnabled) "activas" else "desactivadas"),
                            hasAllPermissions = hasPhonePermission && (hasNotificationPermission || android.os.Build.VERSION.SDK_INT < 33) && hasUsageStatsPermission,
                            onViewport = { top, bottom ->
                                viewportTop = top
                                viewportBottom = bottom
                            },
                            actionSlotHeight = actionSlotHeight,
                            onFinishSlotPositioned = { pos, size ->
                                finishSlotPos = pos
                                finishSlotSize = size
                            }
                        )
                    }
                }
            }
        }

        // R13.4: the same CTA follows the original vertical anchor interpolation.
        // Its visual label follows continuous pager progress; only its action uses settledPage.
        val start = footerSlotPos
        val startSize = footerSlotSize
        val end = finishSlotPos
        val endSize = finishSlotSize
        val position = pagerState.currentPage + pagerState.currentPageOffsetFraction
        val pageProgress = (position - (lastPage - 1)).coerceIn(0f, 1f)
        val slotHeightPx = with(density) { actionSlotHeight.toPx() }
        val endFits = end != null && endSize != null &&
            r134JourneyAnchorFits(viewportTop, viewportBottom, end.y, slotHeightPx)
        // A short/scrolling Finish page may need the footer fallback. Blend instead of
        // switching to zero when isScrollInProgress changes at the end of the gesture.
        val anchorAvailability by animateFloatAsState(if (endFits) 1f else 0f,
            animationSpec = tween(200, easing = FastOutSlowInEasing), label = "finishAnchorAvailability")
        if (start != null && startSize != null) {
            val progress = pageProgress * anchorAvailability
            val targetWidth = endSize?.width?.toFloat() ?: startSize.width.toFloat()
            // Finish is centered in the pager. Normalize X to the stationary root rather
            // than following the horizontally translated offscreen page's coordinates.
            val targetX = rootPosition.x + (rootWidthPx - targetWidth) / 2f
            val targetY = if (end != null && viewportBottom - viewportTop >= slotHeightPx) {
                end.y.coerceIn(viewportTop, viewportBottom - slotHeightPx)
            } else start.y
            val x = lerp(start.x, targetX, progress) - rootPosition.x
            val y = lerp(start.y, targetY, progress) - rootPosition.y
            val width = lerp(startSize.width.toFloat(), targetWidth, progress)
            val finalPage = pagerState.settledPage == lastPage
            if (width > 0f) {
                R132JourneyButton(
                    finalPage = finalPage,
                    labelProgress = r134JourneyLabelBlend(pageProgress),
                    enabled = !navigating && !finished && !pagerState.isScrollInProgress,
                    onClick = {
                        if (!navigating && !finished && !pagerState.isScrollInProgress) {
                            if (pagerState.settledPage == lastPage) {
                                finished = true
                                onFinish()
                            } else navigate(pagerState.settledPage + 1)
                        }
                    },
                    modifier = Modifier
                        .absoluteOffset { IntOffset(x.roundToInt(), y.roundToInt()) }
                        .width(with(density) { width.toDp() })
                        .height(actionSlotHeight)
                )
            }
        }
    }
}

/**
 * Contenedor con difuminado superior e inferior progresivo e inteligente.
 * Solo es visible si el contenido excede la pantalla y requiere desplazamiento,
 * apareciendo y desvaneciéndose armónicamente con el scroll.
 */
@Composable
private fun ProgressiveFadedBox(
    scrollState: ScrollState,
    modifier: Modifier = Modifier,
    fadeHeight: Dp = 36.dp,
    fadeColor: Color = MaterialTheme.colorScheme.background,
    showScrollIndicator: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier = modifier) {
        content()

        // Difuminado superior: solo visible si se requiere desplazamiento y el usuario ha scrolleado hacia abajo
        val topAlpha by remember {
            derivedStateOf {
                if (scrollState.maxValue > 0) {
                    (scrollState.value.toFloat() / 30f).coerceIn(0f, 1f)
                } else {
                    0f
                }
            }
        }

        if (topAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(fadeHeight)
                    .graphicsLayer { alpha = topAlpha }
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                fadeColor,
                                fadeColor.copy(alpha = 0.85f),
                                fadeColor.copy(alpha = 0.40f),
                                Color.Transparent
                            )
                        )
                    )
                    .align(Alignment.TopCenter)
            )
        }

        // Difuminado inferior: solo visible si se requiere desplazamiento y queda contenido por scrollear hacia abajo
        val bottomAlpha by remember {
            derivedStateOf {
                if (scrollState.maxValue > 0) {
                    ((scrollState.maxValue - scrollState.value).toFloat() / 30f).coerceIn(0f, 1f)
                } else {
                    0f
                }
            }
        }

        if (bottomAlpha > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(fadeHeight)
                    .graphicsLayer { alpha = bottomAlpha }
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Transparent,
                                fadeColor.copy(alpha = 0.40f),
                                fadeColor.copy(alpha = 0.85f),
                                fadeColor
                            )
                        )
                    )
                    .align(Alignment.BottomCenter)
            )
        }

        // Indicador de bajar integrado estilo Material M3 Expressive
        if (showScrollIndicator) {
            ScrollDownIndicator(
                scrollState = scrollState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp)
            )
        }
    }
}

/**
 * Señalización animada sutil para indicar la presencia de más contenido debajo.
 * Estilo Material M3 Expressive con fondo de color sólido, sin transparencias ni efectos glassmórficos,
 * manteniendo las dimensiones, forma y la animación de rebote en el chevron.
 */
@Composable
private fun ScrollDownIndicator(
    scrollState: ScrollState,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = scrollState.value < scrollState.maxValue,
        enter = fadeIn(animationSpec = tween(280)) + scaleIn(initialScale = 0.8f),
        exit = fadeOut(animationSpec = tween(220)) + scaleOut(targetScale = 0.8f),
        modifier = modifier
    ) {
        val infiniteTransition = rememberInfiniteTransition(label = "ScrollDownBounce")
        val offsetY by infiniteTransition.animateFloat(
            initialValue = -3f,
            targetValue = 4f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ScrollDownBounceY"
        )

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .height(30.dp)
                .width(54.dp)
                .shadow(
                    elevation = 4.dp,
                    shape = CircleShape,
                    spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                )
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer)
                .border(
                    BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    shape = CircleShape
                )
        ) {
            // Indicador chevron interno nítido con animación de rebote M3 Expressive
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Hay más contenido debajo",
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier
                    .size(22.dp)
                    .offset(y = offsetY.dp)
            )
        }
    }
}

@Composable
private fun TopOnboardingHeader(
    currentPage: Int,
    totalPages: Int,
    onSkip: () -> Unit
) {
    val showSkip = currentPage < totalPages - 1
    val skipAlpha by animateFloatAsState(if (showSkip) 1f else 0f,
        animationSpec = tween(200), label = "journeySkipAlpha")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .background(Color.Transparent)
            .heightIn(min = 52.dp)
            .padding(horizontal = 20.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Step Badge (se mantiene totalmente fijo en posición y tamaño sin saltos verticales)
        Badge(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.heightIn(min = 32.dp).padding(horizontal = 4.dp)
        ) {
            Text(
                text = "Paso ${currentPage + 1} de $totalPages",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }

        // Keep the measured Skip slot even when invisible. Removing the child changes
        // the Scaffold topBar height (including its padding) and shifts the whole pager.
        ExpressiveTextButton(
            onClick = onSkip,
            enabled = showSkip,
            modifier = Modifier.heightIn(min = 48.dp)
                .graphicsLayer { alpha = skipAlpha }
                .then(if (showSkip) Modifier else Modifier.clearAndSetSemantics {}),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
        ) {
            Text(
                text = "Omitir",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            )
        }
    }
}

private fun permissionStatus(granted: Boolean) = if (granted) "concedido" else "pendiente"

private fun notificationPermissionStatus(granted: Boolean) =
    if (android.os.Build.VERSION.SDK_INT < 33) "no requiere permiso" else permissionStatus(granted)

@Composable
private fun BottomNavigationFooter(
    currentPage: Int,
    totalPages: Int,
    onPrev: () -> Unit,
    actionSlotHeight: Dp,
    compactBack: Boolean,
    onFooterSlotPositioned: (Offset, IntSize) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Indicators Expressivos
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(bottom = 20.dp)
        ) {
            for (i in 0 until totalPages) {
                val isSelected = currentPage == i
                val width by animateDpAsState(
                    targetValue = if (isSelected) 36.dp else 10.dp,
                    label = "indicatorWidth"
                )
                val color by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    label = "indicatorColor"
                )

                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .height(10.dp)
                        .width(width)
                        .clip(CircleShape)
                        .background(color)
                )
            }
        }

        // Buttons Row Expressivo
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            AnimatedVisibility(
                visible = currentPage > 0,
                enter = expandHorizontally(expandFrom = Alignment.Start, animationSpec = tween(320, easing = FastOutSlowInEasing)) +
                        fadeIn(tween(240)) + scaleIn(initialScale = 0.85f, animationSpec = tween(320)),
                exit = shrinkHorizontally(shrinkTowards = Alignment.Start, animationSpec = tween(280)) + fadeOut(tween(180))
            ) {
                ExpressiveOutlinedButton(
                    onClick = onPrev,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = if (compactBack) 14.dp else 22.dp, vertical = 14.dp),
                    modifier = Modifier.padding(end = 8.dp).height(actionSlotHeight)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = if (compactBack) "Atrás" else null,
                        modifier = Modifier.size(20.dp)
                    )
                    if (!compactBack) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Atrás", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Box(Modifier.weight(1f).height(actionSlotHeight)
                .onGloballyPositioned { onFooterSlotPositioned(it.positionInRoot(), it.size) }
                .clearAndSetSemantics {})
        }
    }
}

private sealed interface AnimatedIconSource {
    data class Vector(val imageVector: ImageVector) : AnimatedIconSource
    data class Resource(val resId: Int) : AnimatedIconSource
}

// ----------------------------------------------------
// PAGE 0: WELCOME
// ----------------------------------------------------
@Composable
private fun WelcomePage() {
    val iconList = remember {
        listOf(
            AnimatedIconSource.Resource(R.drawable.ic_launcher_foreground),
            AnimatedIconSource.Vector(Icons.Rounded.SimCard),
            AnimatedIconSource.Vector(Icons.Rounded.Smartphone),
            AnimatedIconSource.Vector(Icons.Rounded.DataUsage),
            AnimatedIconSource.Vector(Icons.Rounded.RocketLaunch),
            AnimatedIconSource.Vector(Icons.Rounded.Call),
            AnimatedIconSource.Vector(Icons.Rounded.Sms),
            AnimatedIconSource.Vector(Icons.Rounded.Security),
            AnimatedIconSource.Vector(Icons.Rounded.Bolt),
            AnimatedIconSource.Vector(Icons.Rounded.CellTower)
        )
    }

    var currentIconIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(2000L)
            currentIconIndex = (currentIconIndex + 1) % iconList.size
        }
    }

    // Animación de rotación spin rápida al cambiar de ícono
    val rotationAngle by animateFloatAsState(
        targetValue = currentIconIndex * 360f,
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        label = "WelcomeIconRotationZ"
    )

    val scrollState = rememberScrollState()

    ProgressiveFadedBox(
        scrollState = scrollState,
        modifier = Modifier.fillMaxSize()
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val minHeight = maxHeight
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = minHeight)
                    .verticalScroll(scrollState)
                    .padding(start = 24.dp, top = 16.dp, end = 24.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
            // Hero Icon Box sin resplandor
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(top = 2.dp, bottom = 8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.primary,
                    shadowElevation = 8.dp,
                    tonalElevation = 4.dp,
                    modifier = Modifier.size(86.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                    AnimatedContent(
                        targetState = currentIconIndex,
                        transitionSpec = {
                            (fadeIn(animationSpec = tween(durationMillis = 350, easing = LinearOutSlowInEasing)) +
                             scaleIn(initialScale = 0.85f, animationSpec = tween(durationMillis = 350))) togetherWith
                            (fadeOut(animationSpec = tween(durationMillis = 350, easing = FastOutLinearInEasing)) +
                             scaleOut(targetScale = 1.15f, animationSpec = tween(durationMillis = 350)))
                        },
                        label = "WelcomeIconFadeSpinTransition"
                    ) { targetIndex ->
                        val iconSource = iconList[targetIndex]
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(76.dp)
                                .graphicsLayer {
                                    rotationZ = rotationAngle
                                }
                        ) {
                            when (iconSource) {
                                is AnimatedIconSource.Vector -> {
                                    Icon(
                                        imageVector = iconSource.imageVector,
                                        contentDescription = "Icono animado megascu",
                                        tint = Color.White,
                                        modifier = Modifier.size(48.dp)
                                    )
                                }
                                is AnimatedIconSource.Resource -> {
                                    Icon(
                                        painter = painterResource(id = iconSource.resId),
                                        contentDescription = "Logo principal MegasCU",
                                        tint = Color.White,
                                        modifier = Modifier.requiredSize(106.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Tus megas. Tu control.",
            style = MaterialTheme.typography.headlineLarge.copy(
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground
            ),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Gestiona tu saldo, bonos y consumo de datos móviles Cubacel de forma inteligente, automática y rápida.",
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 22.sp
            ),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Segmented Highlights Card Group
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            // Segment 1 (Top)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 4.dp, bottomEnd = 4.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
            ) {
                Box(modifier = Modifier.padding(16.dp)) {
                    WelcomeHighlightRow(
                        icon = Icons.Rounded.Bolt,
                        title = "Consultas en 1 Toque",
                        subtitle = "Accede a tu saldo y bonos sin marcar códigos USSD manualmente"
                    )
                }
            }

            // Segment 2 (Middle)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(4.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
            ) {
                Box(modifier = Modifier.padding(16.dp)) {
                    WelcomeHighlightRow(
                        icon = Icons.Rounded.NotificationsActive,
                        title = "Alertas de Expiración",
                        subtitle = "Avisos antes de que expiren tus megas o minutos"
                    )
                }
            }

            // Segment 3 (Bottom)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 24.dp, bottomEnd = 24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
            ) {
                Box(modifier = Modifier.padding(16.dp)) {
                    WelcomeHighlightRow(
                        icon = Icons.Rounded.DataUsage,
                        title = "Medición de Consumo",
                        subtitle = "Calcula la velocidad y el ritmo de uso diario de tus megas"
                    )
                }
            }
        }
    }
}
}
}

@Composable
private fun WelcomeBalancePreview() {
    val colors = MaterialTheme.colorScheme
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("megas_prefs", android.content.Context.MODE_PRIVATE) }
    var style by remember { mutableStateOf(HomeCardStyle.read(prefs)) }
    val hero = homeMetricColors(style, true, colors.primaryContainer, colors.onPrimaryContainer, colors.primaryContainer)
    val cell = homeMetricColors(style, false, colors.primaryContainer, colors.onPrimaryContainer, colors.primaryContainer)
    val heroTone by animateColorAsState(hero.surface, tween(350, easing = FastOutSlowInEasing), label = "previewHeroTone")
    val cellTone by animateColorAsState(cell.surface, tween(350, easing = FastOutSlowInEasing), label = "previewCellTone")
    val heroRadius by animateDpAsState(if (style == HomeCardStyle.Pure) 8.dp else HomeHeroRadius,
        tween(350, easing = FastOutSlowInEasing), label = "previewHeroRadius")
    val cellRadius by animateDpAsState(if (style == HomeCardStyle.Bento) HomeCellRadius else 8.dp,
        tween(350, easing = FastOutSlowInEasing), label = "previewCellRadius")
    // Keep content stable; choose a readable foreground against the actual animated tone.
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp), color = colors.primaryContainer,
            contentColor = colors.onPrimaryContainer) {
            Column(Modifier.padding(HomeHighlightedInset), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(heroRadius), color = heroTone,
                    contentColor = r133ReadableForeground(heroTone, hero.foreground)) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Saldo principal", style = MaterialTheme.typography.labelMedium)
                        Text("564.02 CUP", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                    }
                }
                listOf(listOf("Datos disponibles" to "8.11 GB", "Bono .CU" to "299 MB"),
                    listOf("Llamadas" to "35 Min", "Mensajes" to "82 SMS")).forEach { metrics ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        metrics.forEach { (title, value) ->
                            Surface(Modifier.weight(1f), shape = RoundedCornerShape(cellRadius), color = cellTone,
                                contentColor = r133ReadableForeground(cellTone, cell.foreground)) {
                                Column(Modifier.padding(8.dp)) {
                                    Text(title, style = MaterialTheme.typography.labelSmall)
                                    Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
                Text("Vista previa · datos de ejemplo", style = MaterialTheme.typography.labelSmall)
            }
        }
        ConnectedSegmentedGroup(items = HomeCardStyle.entries.map { SegmentOption(it, it.name) },
            selectedValue = style, onItemSelected = { style = it; prefs.edit().putString(HomeCardStyle.Preference, it.name).apply() }, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
private fun WelcomeHighlightRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}

// ----------------------------------------------------
// PAGE 1: FEATURES SHOWCASE
// ----------------------------------------------------
@Composable
private fun FeaturesShowcasePage() {
    val scrollState = rememberScrollState()
    ProgressiveFadedBox(
        scrollState = scrollState,
        modifier = Modifier.fillMaxSize()
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val minHeight = maxHeight
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = minHeight)
                    .verticalScroll(scrollState)
                    .padding(start = 24.dp, top = 16.dp, end = 24.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Todo Cubacel, en un lugar.",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground
                    ),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Herramientas creadas específicamente para optimizar el servicio móvil en Cuba:",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))

                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    FeatureCard(
                        icon = Icons.Rounded.PhoneInTalk,
                        title = "Atajos USSD Inteligentes",
                        description = "Ejecuta consultas instantáneas de saldo, bolsa de datos (*222*328#), minutos y SMS con un solo toque."
                    )
                    FeatureCard(
                        icon = Icons.Rounded.Shield,
                        title = "Alertas de Consumo y Vencimiento",
                        description = "Monitorea tus paquetes activos, recibe avisos antes de que expiren y alertas personalizadas de límite de datos."
                    )
                    FeatureCard(
                        icon = Icons.Rounded.AutoGraph,
                        title = "Consumo y Registros Detallados",
                        description = "Analiza tu tasa de consumo diario, estadísticas semanales y mantén un historial organizado de todas tus recargas."
                    )
                    FeatureCard(
                        icon = Icons.Rounded.Lock,
                        title = "PIN y Privacidad Local",
                        description = "Bloqueo con PIN o huella biométrica y almacenamiento 100% privado en tu dispositivo."
                    )
                }
            }
        }
    }
}

@Composable
private fun FeatureCard(
    icon: ImageVector,
    title: String,
    description: String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
        )
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(46.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 15.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                )
            }
        }
    }
}

// ----------------------------------------------------
// PAGE 2: PERMISSIONS
// ----------------------------------------------------
@Composable
private fun PermissionsPage(
    hasPhonePermission: Boolean,
    hasNotificationPermission: Boolean,
    hasUsageStatsPermission: Boolean,
    onRequestPhonePermission: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onRequestUsageStatsPermission: () -> Unit
) {
    val scrollState = rememberScrollState()
    ProgressiveFadedBox(
        scrollState = scrollState,
        modifier = Modifier.fillMaxSize()
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val minHeight = maxHeight
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = minHeight)
                    .verticalScroll(scrollState)
                    .padding(start = 24.dp, top = 16.dp, end = 24.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
        Text(
            text = "Tú tienes el control.",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground
            ),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Activa los permisos que necesites. Puedes continuar y configurarlos más tarde.",
            style = MaterialTheme.typography.bodyMedium.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Tarjeta Segmentada: Permisos
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            // Segmento Superior: Notificaciones
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 4.dp, bottomEnd = 4.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            ) {
                PermissionSegmentRow(
                    icon = Icons.Rounded.NotificationsActive,
                    title = "Notificaciones",
                    description = if (android.os.Build.VERSION.SDK_INT < 33) "Este Android no requiere solicitar este permiso." else "Envío de alertas a tiempo sobre el vencimiento de tus datos.",
                    isGranted = hasNotificationPermission || android.os.Build.VERSION.SDK_INT < 33,
                    statusLabel = if (android.os.Build.VERSION.SDK_INT < 33) "No aplica" else if (hasNotificationPermission) "Activo" else "Conceder",
                    onClick = onRequestNotificationPermission
                )
            }

            // Segmento Medio: Llamadas (USSD)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(4.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            ) {
                PermissionSegmentRow(
                    icon = Icons.Rounded.Call,
                    title = "Llamadas (USSD)",
                    description = "Ejecución de códigos *222# y compras directas de paquetes.",
                    isGranted = hasPhonePermission,
                    onClick = onRequestPhonePermission
                )
            }

            // Segmento Inferior: Uso de Datos
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
            ) {
                PermissionSegmentRow(
                    icon = Icons.Rounded.DataUsage,
                    title = "Uso de Datos",
                    description = "Medición del tráfico consumido por el sistema en tiempo real.",
                    isGranted = hasUsageStatsPermission,
                    onClick = onRequestUsageStatsPermission
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        if (!hasNotificationPermission && android.os.Build.VERSION.SDK_INT >= 33) {
            Text("Sin permiso de notificaciones no se podrán mostrar avisos.")
        }
    }
}
}
}

@Composable
private fun PermissionSegmentRow(
    icon: ImageVector,
    title: String,
    description: String,
    isGranted: Boolean,
    statusLabel: String = if (isGranted) "Activo" else "Conceder",
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(),
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Surface(
            shape = CircleShape,
            color = if (isGranted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isGranted) Icons.Rounded.Check else icon,
                    contentDescription = null,
                    tint = if (isGranted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            )
        }
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (isGranted) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        ) {
            Text(
                text = statusLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    color = if (isGranted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

// ----------------------------------------------------
// PAGE 3: CUSTOMIZATION
// ----------------------------------------------------
@Composable
private fun CustomizationPage(
    themeMode: String,
    useDynamicColors: Boolean,
    useMonospace: Boolean,
    modeChoices: @Composable () -> Unit,
    onSelectThemeMode: (String) -> Unit,
    onToggleDynamicColors: (Boolean) -> Unit,
    onToggleMonospace: (Boolean) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val scrollState = rememberScrollState()

    ProgressiveFadedBox(
        scrollState = scrollState,
        modifier = Modifier.fillMaxSize()
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val minHeight = maxHeight
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = minHeight)
                    .verticalScroll(scrollState)
                    .padding(start = 24.dp, top = 16.dp, end = 24.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
        Text(
            text = "A tu manera.",
            style = MaterialTheme.typography.headlineMedium.copy(
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground
            ),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Adapta la apariencia visual según tus preferencias:",
            style = MaterialTheme.typography.bodyMedium.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(20.dp))

        Text("Estilo de tarjeta principal", style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.fillMaxWidth(), fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        WelcomeBalancePreview()
        Spacer(Modifier.height(20.dp))
        modeChoices()
        Spacer(Modifier.height(20.dp))
        Text("Tema de color", style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.fillMaxWidth(), fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        // Same theme selector as Settings; retain the onboarding AMOLED choice.
        ExpressiveThemeSelector(themeMode, onSelectThemeMode, includeAmoled = true)
        Spacer(modifier = Modifier.height(20.dp))

        // Segmented Toggle Cards (M3 Expressive)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            // Segment 1 (Top) - Colores Dinámicos
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 4.dp, bottomEnd = 4.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "Colores Dinámicos",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S)
                                    "Material You basado en tu fondo de pantalla (Android 12+)"
                                else
                                    "No disponible en esta versión de Android (requiere Android 12+)",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                    ExpressiveSwitch(
                        checked = useDynamicColors && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S,
                        enabled = android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S,
                        onCheckedChange = {
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                                onToggleDynamicColors(it)
                            }
                        }
                    )
                }
            }

            // Segment 2 (Bottom) - Fuente personalizada
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TextFields,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "Fuente personalizada",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Estilo técnico para números y registros",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                    ExpressiveSwitch(
                        checked = useMonospace,
                        onCheckedChange = onToggleMonospace
                    )
                }
            }
        }
    }
}
}
}

@Composable
private fun ThemeCardOption(
    title: String,
    icon: ImageVector,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: String? = null
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val cornerRadius by animateDpAsState(
        targetValue = if (isPressed) 10.dp else 18.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "theme_corner_anim"
    )

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.93f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "theme_scale_anim"
    )

    val containerColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
        animationSpec = tween(200),
        label = "theme_bg_anim"
    )

    val contentColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(200),
        label = "theme_content_anim"
    )

    val borderColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        },
        animationSpec = tween(200),
        label = "theme_border_anim"
    )

    Card(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(cornerRadius))
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(
            containerColor = containerColor
        ),
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp, horizontal = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(26.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold,
                        fontSize = 13.sp,
                        color = contentColor
                    )
                )
            }
            if (badge != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.TopEnd)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 8.5.sp
                        ),
                        color = if (isSelected) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
                    )
                }
            }
        }
    }
}

// ----------------------------------------------------
// PAGE 4: FINISH
// ----------------------------------------------------
@Composable
private fun FinishPage(
    hasAllPermissions: Boolean,
    permissionSummary: String,
    experienceSummary: String,
    notificationsBlocked: Boolean,
    onViewport: (Float, Float) -> Unit,
    actionSlotHeight: Dp,
    onFinishSlotPositioned: (Offset, IntSize) -> Unit
) {
    val scrollState = rememberScrollState()
    ProgressiveFadedBox(
        scrollState = scrollState,
        modifier = Modifier.fillMaxSize().onGloballyPositioned {
            val top = it.positionInRoot().y
            onViewport(top, top + it.size.height)
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val minHeight = maxHeight
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = minHeight)
                    .verticalScroll(scrollState)
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                R132FinishCookie()

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = "¡Todo listo!",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 24.sp,
                        color = MaterialTheme.colorScheme.onBackground
                    ),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "MegasCU está preparado para ofrecerte la mejor experiencia en la gestión de tus datos móviles.",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 19.sp
                    ),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Tarjeta Segmentada: Estado Final
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    // Segmento Superior: Estado de Permisos
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 4.dp, bottomEnd = 4.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = if (hasAllPermissions) Icons.Rounded.CheckCircle else Icons.Rounded.Info,
                                contentDescription = null,
                                tint = if (hasAllPermissions) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = permissionSummary,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.5.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    // Segmento Inferior: Privacidad
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Verified,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = experienceSummary,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.5.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (!hasAllPermissions) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        if (notificationsBlocked) "Sin permiso de notificaciones no se podrán entregar avisos."
                        else "Las funciones sin permiso estarán limitadas.",
                        textAlign = TextAlign.Center
                    )
                }
                Spacer(Modifier.height(24.dp))
                Box(Modifier.fillMaxWidth().height(actionSlotHeight)
                    .onGloballyPositioned { onFinishSlotPositioned(it.positionInRoot(), it.size) }
                    .clearAndSetSemantics {})
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

// ----------------------------------------------------
// PAGE 2: MODO SIMPLE VS NORMAL
// ----------------------------------------------------
@Composable
private fun ModeChoices(
    isSimpleMode: Boolean,
    onToggleSimpleMode: (Boolean) -> Unit
) {
    val haptic = LocalHapticFeedback.current
        // Opciones lado a lado en Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Opción 1: Modo Normal
            Box(modifier = Modifier.weight(1f)) {
                ModeSelectionCard(
                    title = "Modo Normal",
                    subtitle = "Desglose completo de bolsas, gráficas y accesos directos.",
                    badge = "Normal",
                    isSelected = !isSimpleMode,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleSimpleMode(false)
                    }
                ) {
                    Image(
                        painter = painterResource(R.drawable.modo_normal),
                        contentDescription = "Vista previa Modo Normal",
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop
                    )
                }
            }

            // Opción 2: Modo Simple
            Box(modifier = Modifier.weight(1f)) {
                ModeSelectionCard(
                    title = "Modo Simple",
                    subtitle = "Vista ultra limpia con cifras gigantes y cero distracciones.",
                    badge = "Simple",
                    isSelected = isSimpleMode,
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleSimpleMode(true)
                    }
                ) {
                    Image(
                        painter = painterResource(R.drawable.modo_simple),
                        contentDescription = "Vista previa Modo Simple",
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop
                    )
                }
            }
        }
}

@Composable
private fun ModeSelectionCard(
    title: String,
    subtitle: String,
    badge: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    previewContent: @Composable () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val cornerRadius by animateDpAsState(
        targetValue = if (isPressed) 14.dp else 22.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "mode_card_corner_anim"
    )

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.95f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "mode_card_scale_anim"
    )

    val containerColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        },
        animationSpec = tween(200),
        label = "mode_container_color"
    )

    val borderColor by animateColorAsState(
        targetValue = if (isSelected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        },
        animationSpec = tween(200),
        label = "mode_border_color"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(cornerRadius))
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(
            containerColor = containerColor
        ),
        border = BorderStroke(
            width = if (isSelected) 2.dp else 1.dp,
            color = borderColor
        )
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    RadioButton(
                        selected = isSelected,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onClick()
                        },
                        modifier = Modifier
                            .size(24.dp)
                            .expressivePressEffect(),
                        colors = RadioButtonDefaults.colors(
                            selectedColor = MaterialTheme.colorScheme.primary
                        )
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                ) {
                    Text(
                        text = badge,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 10.sp,
                    lineHeight = 13.sp
                ),
                minLines = 2,
                maxLines = 2
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp),
                contentAlignment = Alignment.Center
            ) {
                previewContent()
            }
        }
    }
}

@Composable
private fun AlertsAndSyncPage(
    dataThresholdAlertEnabled: Boolean,
    dataThresholdPercent: Int,
    expirationAlertDays: Int,
    secondExpirationAlertEnabled: Boolean,
    secondExpirationAlertDays: Int,
    dailyLimitAlertsEnabled: Boolean,
    onToggleDataThresholdAlerts: (Boolean) -> Unit,
    onSetDataThresholdPercent: (Int) -> Unit,
    onSetExpirationAlertDays: (Int) -> Unit,
    onToggleSecondExpirationAlert: (Boolean) -> Unit,
    onSetSecondExpirationAlertDays: (Int) -> Unit,
    onToggleDailyLimitAlerts: (Boolean) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val scrollState = rememberScrollState()

    ProgressiveFadedBox(
        scrollState = scrollState,
        modifier = Modifier.fillMaxSize()
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val minHeight = maxHeight
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = minHeight)
                    .verticalScroll(scrollState)
                    .padding(start = 24.dp, top = 20.dp, end = 24.dp, bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Que nada te tome por sorpresa.",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground
                    ),
                    textAlign = TextAlign.Center
                )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Configura avisos oportunos antes de que venzan tus datos y la frecuencia de actualización.",
            style = MaterialTheme.typography.bodyMedium.copy(
                color = MaterialTheme.colorScheme.onSurfaceVariant
            ),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Tarjeta Segmentada: Alertas de Vencimiento
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            // Segmento Superior: Alerta Principal de Vencimiento
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 4.dp, bottomEnd = 4.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "Alerta de Vencimiento de Plan",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontSize = 14.sp),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Notificar días antes del vencimiento del paquete",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            )
                        }
                    }

                    Text("Avisar con anticipación:", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold))

                    val expDaysList = listOf(
                        SegmentOption(1, "1d"),
                        SegmentOption(2, "2d"),
                        SegmentOption(3, "3d"),
                        SegmentOption(5, "5d"),
                        SegmentOption(7, "7d")
                    )
                    ConnectedSegmentedGroup(
                        items = expDaysList,
                        selectedValue = expirationAlertDays,
                        onItemSelected = { onSetExpirationAlertDays(it) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Segmento Inferior: Segunda Alerta de Refuerzo
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 20.dp, bottomEnd = 20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationAdd,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column {
                                Text(
                                    text = "Segunda Alerta de Refuerzo",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Aviso urgente de urgencia cercano a expirar",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                )
                            }
                        }
                        ExpressiveSwitch(
                            checked = secondExpirationAlertEnabled,
                            onCheckedChange = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onToggleSecondExpirationAlert(it)
                            }
                        )
                    }

                    if (secondExpirationAlertEnabled) {
                        val secDaysList = listOf(
                            SegmentOption(1, "1d antes"),
                            SegmentOption(2, "2d antes")
                        )
                        ConnectedSegmentedGroup(
                            items = secDaysList,
                            selectedValue = secondExpirationAlertDays,
                            onItemSelected = { onSetSecondExpirationAlertDays(it) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Card 2: Alerta de Umbral de Plan (Slider)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            )
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PieChart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = "Alerta de Consumo de Plan",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontSize = 14.sp),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Aviso al consumir el % especificado de tus datos",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            )
                        }
                    }
                    ExpressiveSwitch(
                        checked = dataThresholdAlertEnabled,
                        onCheckedChange = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleDataThresholdAlerts(it)
                        }
                    )
                }

                if (dataThresholdAlertEnabled) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Notificar al consumir:", style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold))
                        Text("$dataThresholdPercent%", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary))
                    }
                    Slider(
                        value = dataThresholdPercent.toFloat(),
                        modifier = Modifier.expressivePressEffect(),
                        onValueChange = {
                            val newVal = it.toInt()
                            if (newVal != dataThresholdPercent) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSetDataThresholdPercent(newVal)
                            }
                        },
                        valueRange = 50f..95f,
                        steps = 8,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Aviso de límite diario", Modifier.weight(1f))
            ExpressiveSwitch(dailyLimitAlertsEnabled, onToggleDailyLimitAlerts)
        }
        Spacer(Modifier.height(12.dp))
        Text(
            "La sincronización y los parámetros avanzados están en Ajustes.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
}
}

class Cookie9LadosShape : androidx.compose.ui.graphics.Shape {
    override fun createOutline(
        size: androidx.compose.ui.geometry.Size,
        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
        density: androidx.compose.ui.unit.Density
    ): androidx.compose.ui.graphics.Outline {
        val path = androidx.compose.ui.graphics.Path()
        val centerX = size.width / 2f
        val centerY = size.height / 2f
        val baseRadius = size.width.coerceAtMost(size.height) / 2f
        val sides = 9
        val scallopDepth = baseRadius * 0.14f // Profundidad de los 9 lados para dar el efecto cookie

        for (i in 0..360 step 2) {
            val angleRad = Math.toRadians(i.toDouble())
            // Modulación de radio con un coseno de 9 periodos para los 9 lados (cookie)
            val r = baseRadius - scallopDepth * kotlin.math.cos(sides * angleRad).toFloat()
            val x = centerX + r * kotlin.math.cos(angleRad).toFloat()
            val y = centerY + r * kotlin.math.sin(angleRad).toFloat()
            if (i == 0) {
                path.moveTo(x, y)
            } else {
                path.lineTo(x, y)
            }
        }
        path.close()
        return androidx.compose.ui.graphics.Outline.Generic(path)
    }
}
