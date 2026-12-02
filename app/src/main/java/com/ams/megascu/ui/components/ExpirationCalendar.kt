@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)

package com.ams.megascu.ui.components

import androidx.compose.animation.*
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.ams.megascu.data.db.PlanStatusEntity
import com.ams.megascu.data.ussd.EtecsaUssdParser
import com.ams.megascu.service.upcomingExpirations
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val calendarLocale = Locale.forLanguageTag("es-CU")
private val calendarMonthFormat = DateTimeFormatter.ofPattern("MMMM yyyy", calendarLocale)
private val calendarShortDate = DateTimeFormatter.ofPattern("d MMM", calendarLocale)
private val calendarFullDate = DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'de' yyyy", calendarLocale)

internal const val ExpirationCalendarButtonTag = "expiration_calendar_button"

internal enum class CalendarEventType(val label: String, val icon: ImageVector, val light: Color, val dark: Color) {
    DATA("Datos móviles", Icons.Rounded.DataUsage, Color(0xFF2477C6), Color(0xFF91C8FF)),
    CALLS("Llamadas", Icons.Rounded.Call, Color(0xFFC93B60), Color(0xFFFF9BAE)),
    SMS("SMS", Icons.Rounded.Sms, Color(0xFF9B7200), Color(0xFFF5D36B)),
    RECHARGE("Recarga", Icons.Rounded.AttachMoney, Color(0xFF16874B), Color(0xFF6CE4A2));

    @Composable
    fun accent(): Color = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) dark else light
}

internal enum class CalendarCertainty(val label: String) {
    CONFIRMED("Fecha confirmada"),
    ESTIMATED("Fecha estimada")
}

internal data class CalendarEvent(
    val type: CalendarEventType,
    val date: LocalDate,
    val amount: String,
    val certainty: CalendarCertainty
)

internal fun calendarMonthPositions(month: YearMonth): List<LocalDate?> {
    val firstColumn = month.atDay(1).dayOfWeek.value % 7
    return List(42) { index ->
        val day = index - firstColumn + 1
        if (day in 1..month.lengthOfMonth()) month.atDay(day) else null
    }
}

internal fun calendarMonthSelection(requested: YearMonth, today: LocalDate): LocalDate {
    val current = YearMonth.from(today)
    return if (requested <= current) today else requested.atDay(1)
}

internal fun calendarEventsInMonth(events: List<CalendarEvent>, month: YearMonth): List<CalendarEvent> =
    events.mapNotNull { event ->
        val original = YearMonth.from(event.date)
        when {
            month == original -> event
            month > original -> event.copy(
                date = month.atDay(event.date.dayOfMonth.coerceAtMost(month.lengthOfMonth())),
                amount = "",
                certainty = CalendarCertainty.ESTIMATED
            )
            else -> null
        }
    }

private fun PlanStatusEntity.calendarEvents(today: LocalDate): List<CalendarEvent> = buildList {
    upcomingExpirations(today).forEach { event ->
        val (type, timestamp) = when (event.label) {
            "Datos" -> CalendarEventType.DATA to dataExpirationTimestamp
            "Llamadas" -> CalendarEventType.CALLS to minutesExpirationTimestamp
            "SMS" -> CalendarEventType.SMS to smsExpirationTimestamp
            else -> return@forEach
        }
        add(CalendarEvent(
            type, event.date, event.amount,
            if (timestamp > 0) CalendarCertainty.CONFIRMED else CalendarCertainty.ESTIMATED
        ))
    }
    val days = nextRechargeDateStr?.takeIf { it.any(Char::isDigit) }
        ?.let { EtecsaUssdParser.evaluateExpiration(it).first }
    if (days != null && days >= 0) {
        add(CalendarEvent(CalendarEventType.RECHARGE, today.plusDays(days), "", CalendarCertainty.CONFIRMED))
    }
}

@Composable
internal fun ExpirationCalendarIconButton(
    plan: PlanStatusEntity?,
    onOpenChanged: (Boolean) -> Unit,
    disableBlurEffects: Boolean = false,
    onProgress: (Float) -> Unit = {}
) {
    var open by rememberSaveable { mutableStateOf(false) }
    FilledTonalIconButton(
        onClick = { open = true },
        modifier = Modifier.size(40.dp).testTag(ExpirationCalendarButtonTag)
            .guidedAnchor(GuidedTarget.Calendar, 20),
        shape = CircleShape,
        colors = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) {
            IconButtonDefaults.filledTonalIconButtonColors(
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary
            )
        } else IconButtonDefaults.filledTonalIconButtonColors()
    ) {
        Icon(Icons.Rounded.DateRange, "Calendario", Modifier.size(20.dp))
    }
    if (open) {
        val reportOpen by rememberUpdatedState(onOpenChanged)
        DisposableEffect(Unit) {
            reportOpen(true)
            onDispose { reportOpen(false) }
        }
        ExpirationCalendarSheet(plan, onDismiss = { open = false }, disableBlurEffects = disableBlurEffects, onProgress = onProgress)
    }
}

@Composable
private fun ExpirationCalendarSheet(
    plan: PlanStatusEntity?,
    onDismiss: () -> Unit,
    disableBlurEffects: Boolean,
    onProgress: (Float) -> Unit
) {
    var today by remember { mutableStateOf(LocalDate.now()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                today = LocalDate.now()
                delay(1_000L * (60 - java.time.LocalTime.now().second))
            }
        }
    }

    var selectionEpoch by rememberSaveable { mutableStateOf(today.toEpochDay()) }
    val currentMonth = YearMonth.from(today)
    val storedDate = LocalDate.ofEpochDay(selectionEpoch)
    val selectedDate = if (YearMonth.from(storedDate) < currentMonth) today else storedDate
    val month = YearMonth.from(selectedDate)
    LaunchedEffect(selectedDate, storedDate) {
        if (selectedDate != storedDate) selectionEpoch = selectedDate.toEpochDay()
    }
    val events = remember(plan, today) { plan?.calendarEvents(today).orEmpty() }
    val byDate = remember(events, month) { calendarEventsInMonth(events, month).groupBy { it.date } }
    val confirmed = remember(events) { events.filter { it.certainty == CalendarCertainty.CONFIRMED } }
    val nextDate = remember(confirmed) { confirmed.minOfOrNull { it.date } }
    val scope = rememberCoroutineScope()
    val config = LocalConfiguration.current
    val tablet = config.screenWidthDp >= 600
    val allowPartial = !tablet && config.screenHeightDp < 820
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = if (allowPartial) {
            setOf(SheetValue.Hidden, SheetValue.PartiallyExpanded, SheetValue.Expanded)
        } else setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    SheetProgressTracker(sheetState = sheetState, onProgress = onProgress)
    var direction by remember { mutableIntStateOf(1) }
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val cellHeight = (18.dp * androidx.compose.ui.platform.LocalDensity.current.fontScale + 18.dp).coerceAtLeast(50.dp)
    val haptic = LocalHapticFeedback.current

    fun moveTo(target: YearMonth) {
        val next = calendarMonthSelection(target, today)
        if (YearMonth.from(next) == month) return
        direction = (if (target > month) 1 else -1) * (if (isRtl) -1 else 1)
        haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
        selectionEpoch = next.toEpochDay()
    }

    val scrollState = rememberScrollState()
    val sheetColor = BottomSheetDefaults.ContainerColor
    val (topFade, bottomFade) = expressiveScrollEdges(scrollState, 28.dp)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        sheetMaxWidth = if (tablet) 860.dp else 640.dp,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        containerColor = sheetColor,
        dragHandle = { ExpressiveDragHandle() },
        contentWindowInsets = { WindowInsets.safeDrawing }
    ) {
        Column(
            Modifier.fillMaxWidth()
                .heightIn(max = (config.screenHeightDp - 40).coerceAtLeast(240).dp)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Vencimientos", Modifier.semantics { heading() }, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Text("Tus servicios, bajo control", style = MaterialTheme.typography.bodyMedium)
                }
                if (allowPartial) {
                    // Reserve the slot so the title does not reflow during the fade.
                    val showExpand = sheetState.currentValue == SheetValue.PartiallyExpanded &&
                        sheetState.targetValue != SheetValue.Expanded
                    Box(Modifier.width(48.dp), contentAlignment = Alignment.Center) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = showExpand,
                            enter = fadeIn(tween(280)),
                            exit = fadeOut(tween(280))
                        ) {
                            val blurRadius by transition.animateDp(
                                transitionSpec = { tween(280) },
                                label = "calendarExpandBlur"
                            ) { state ->
                                if (disableBlurEffects || android.os.Build.VERSION.SDK_INT < 31 ||
                                    state == EnterExitState.Visible) 0.dp else 8.dp
                            }
                            ExpressiveFilledTonalIconButton(
                                modifier = Modifier.size(48.dp).blur(blurRadius),
                                enabled = showExpand,
                                onClick = { scope.launch { sheetState.expand() } }
                            ) { Icon(Icons.Rounded.ExpandLess, "Expandir calendario") }
                        }
                    }
                }
            }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        month.format(calendarMonthFormat).replaceFirstChar { it.titlecase(calendarLocale) },
                        Modifier.weight(1f).semantics { heading() },
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold
                    )
                    ExpressiveFilledTonalIconButton(
                        onClick = { moveTo(month.minusMonths(1)) },
                        enabled = month > currentMonth
                    ) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Mes anterior") }
                    ExpressiveFilledTonalIconButton(onClick = { moveTo(month.plusMonths(1)) }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, "Mes siguiente")
                    }
                }
            Column(
                Modifier.fillMaxWidth().weight(1f, fill = false)
                    .drawWithContent {
                        drawContent()
                        val edge = 24.dp.toPx().coerceAtMost(size.height / 2f)
                        if (edge > 0f && topFade > 0f) {
                            drawRect(Brush.verticalGradient(listOf(sheetColor.copy(alpha = topFade), sheetColor.copy(alpha = 0f)), startY = 0f, endY = edge), size = Size(size.width, edge))
                        }
                        if (edge > 0f && bottomFade > 0f) {
                            val start = size.height - edge
                            drawRect(Brush.verticalGradient(listOf(sheetColor.copy(alpha = 0f), sheetColor.copy(alpha = bottomFade)), startY = start, endY = size.height), topLeft = Offset(0f, start), size = Size(size.width, edge))
                        }
                    }
                    .verticalScroll(scrollState)
                    .padding(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
            CalendarHero(today, nextDate, confirmed.filter { it.date == nextDate }, events.isNotEmpty())

            val grid: @Composable () -> Unit = {
                AnimatedContent(
                    targetState = month,
                    transitionSpec = {
                        (slideInHorizontally(tween(240)) { it / 5 * direction } + fadeIn(tween(240)))
                            .togetherWith(slideOutHorizontally(tween(240)) { -it / 5 * direction } + fadeOut(tween(190)))
                    },
                    label = "calendarMonth"
                ) { gridMonth ->
                    val dates = remember(gridMonth) { calendarMonthPositions(gridMonth) }
                    val gridEvents = if (gridMonth == month) byDate else emptyMap()
                    val active = gridMonth == month
                    Column(
                        Modifier.fillMaxWidth()
                            .then(if (active) Modifier else Modifier.clearAndSetSemantics {})
                            .pointerInput(month, today, isRtl, active) {
                                if (!active) return@pointerInput
                                var drag = 0f
                                detectHorizontalDragGestures(
                                    onDragStart = { drag = 0f },
                                    onDragEnd = {
                                        val displacement = drag * (if (isRtl) -1 else 1)
                                        when {
                                            displacement < -36.dp.toPx() -> moveTo(month.plusMonths(1))
                                            displacement > 36.dp.toPx() && month > currentMonth -> moveTo(month.minusMonths(1))
                                        }
                                    }
                                ) { _, amount -> drag += amount }
                            },
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            listOf("D", "L", "M", "X", "J", "V", "S").forEach {
                                Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        dates.chunked(7).forEach { week ->
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                week.forEach { date ->
                                    val cell = Modifier.weight(1f).height(cellHeight)
                                    if (date == null) Spacer(cell) else CalendarDayCell(
                                        date, date == today, date == selectedDate,
                                        gridEvents[date].orEmpty(), active, cell
                                    ) {
                                        haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                                        selectionEpoch = date.toEpochDay()
                                    }
                                }
                            }
                        }
                    }
                }
                CalendarLegend()
            }

            val details: @Composable () -> Unit = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        selectedDate.format(calendarFullDate),
                        Modifier.weight(1f).semantics { heading() },
                        fontWeight = FontWeight.Bold
                    )
                    ExpressiveTextButton(onClick = {
                        direction = if (isRtl) 1 else -1
                        selectionEpoch = today.toEpochDay()
                    }) { Text("Ir a hoy") }
                }
                AnimatedContent(
                    targetState = selectedDate to byDate[selectedDate].orEmpty(),
                    transitionSpec = { fadeIn(tween(200)).togetherWith(fadeOut(tween(150))) },
                    label = "calendarDetails"
                ) { detail ->
                    Column(
                        modifier = if (detail.first == selectedDate) Modifier else Modifier.clearAndSetSemantics {},
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (detail.second.isEmpty()) {
                            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                                    Text("Sin vencimientos", fontWeight = FontWeight.Bold)
                                    Text("No hay eventos registrados este día.", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        } else detail.second.forEach { CalendarEventCard(it, today) }
                    }
                }
            }

            if (tablet) {
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    Column(Modifier.weight(1.2f), verticalArrangement = Arrangement.spacedBy(8.dp)) { grid() }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) { details() }
                }
            } else {
                grid()
                details()
            }
            }
        }
    }
}

private val CalendarCookieEightShape = GenericShape { size, _ ->
    val radius = minOf(size.width, size.height) / 2f
    val centerX = size.width / 2f
    val centerY = size.height / 2f
    // Eight smooth, equally spaced lobes, with a fixed symmetric phase.
    repeat(192) { index ->
        val angle = index * 2.0 * Math.PI / 192.0 - Math.PI / 2.0
        val r = radius * (0.91 + 0.09 * kotlin.math.cos(8.0 * (angle + Math.PI / 2.0)))
        val x = centerX + (r * kotlin.math.cos(angle)).toFloat()
        val y = centerY + (r * kotlin.math.sin(angle)).toFloat()
        if (index == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

@Composable
private fun CalendarHero(today: LocalDate, date: LocalDate?, nextEvents: List<CalendarEvent>, hasEvents: Boolean) {
    val colors = MaterialTheme.colorScheme
    val days = date?.let { ChronoUnit.DAYS.between(today, it) }
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = when (days) {
            0L -> colors.errorContainer
            1L -> colors.tertiaryContainer
            else -> colors.primaryContainer
        },
        contentColor = when (days) {
            0L -> colors.onErrorContainer
            1L -> colors.onTertiaryContainer
            else -> colors.onPrimaryContainer
        }
    ) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Próximo vencimiento", style = MaterialTheme.typography.labelMedium)
                Text(
                    when (days) {
                        null -> if (hasEvents) "Sin fechas próximas confirmadas" else "Sin información"
                        0L -> "Hoy"
                        1L -> "Mañana"
                        else -> "En $days días"
                    },
                    fontSize = if (days == null) 22.sp else 36.sp,
                    lineHeight = if (days == null) 26.sp else 42.sp,
                    fontWeight = FontWeight.Bold
                )
                if (date != null) {
                    Text(nextEvents.joinToString(", ") { it.type.label } + " · " + date.format(calendarShortDate))
                } else if (!hasEvents) {
                    Text("Consulta tus servicios para actualizar las fechas.")
                }
            }
            // Compose's animation clock honors the system animator duration scale.
            val cookieMotion = rememberInfiniteTransition(label = "calendarCookie")
            val rotation by cookieMotion.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(tween(12000, easing = LinearEasing)),
                label = "calendarCookieRotation"
            )
            val cookieColor = LocalContentColor.current
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.matchParentSize()
                        .graphicsLayer { rotationZ = rotation }
                        .background(cookieColor.copy(alpha = 0.12f), CalendarCookieEightShape)
                )
                Icon(Icons.Rounded.Event, null, Modifier.size(24.dp), tint = cookieColor)
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    date: LocalDate, today: Boolean, selectedDate: Boolean,
    events: List<CalendarEvent>, enabled: Boolean, modifier: Modifier, onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val radius by animateDpAsState(
        if (pressed) 12.dp else if (selectedDate) 26.dp else 12.dp,
        MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "calendarDayRadius"
    )
    val shape = RoundedCornerShape(radius)
    val background by animateColorAsState(
        if (selectedDate) colors.primary else colors.surfaceContainerHigh,
        label = "calendarDayColor"
    )
    val foreground = if (selectedDate) colors.onPrimary else colors.onSurface
    val description = events.joinToString { "${it.type.label}, ${it.certainty.label}" }
    Box(
        modifier.pressScale(0.94f, source)
            .clip(shape)
            .background(background)
            .then(if (today) Modifier.border(1.5.dp, if (selectedDate) colors.onPrimary else colors.primary, shape) else Modifier)
            .clickable(source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics {
                selected = selectedDate
                contentDescription = date.format(calendarFullDate)
                stateDescription = buildList {
                    if (today) add("Hoy")
                    if (events.isNotEmpty()) add("${events.size} eventos: $description")
                }.joinToString(". ")
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            Modifier.clearAndSetSemantics {},
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(date.dayOfMonth.toString(), color = foreground, fontSize = 16.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            if (events.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    val maxDots = if (events.size > 3) 2 else 3
                    events.take(maxDots).forEach { event ->
                        CalendarDot(
                            if (selectedDate) foreground else event.type.accent(),
                            event.certainty == CalendarCertainty.ESTIMATED
                        )
                    }
                    if (events.size > 3) Text("+${events.size - maxDots}", fontSize = 9.sp, color = foreground, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun CalendarDot(color: Color, hollow: Boolean = false) {
    Box(Modifier.size(6.dp).then(
        if (hollow) Modifier.border(1.dp, color, CircleShape) else Modifier.background(color, CircleShape)
    ))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CalendarLegend() {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        CalendarEventType.entries.forEach {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                CalendarDot(it.accent())
                Text(it.label, style = MaterialTheme.typography.labelSmall)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            CalendarDot(MaterialTheme.colorScheme.onSurfaceVariant, hollow = true)
            Text("Fecha estimada", style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun CalendarEventCard(event: CalendarEvent, today: LocalDate) {
    val colors = MaterialTheme.colorScheme
    val days = ChronoUnit.DAYS.between(today, event.date)
    val estimated = event.certainty == CalendarCertainty.ESTIMATED
    val status = when {
        estimated -> "Orientativa"
        days == 0L -> "Hoy"
        days == 1L -> "Mañana"
        days in 2..7 -> "En $days días"
        else -> event.certainty.label
    }
    val accent = event.type.accent()
    Surface(shape = RoundedCornerShape(18.dp), color = colors.surfaceContainerHigh) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                Modifier.size(44.dp).background(accent.copy(alpha = 0.12f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(event.type.icon, null, tint = accent)
            }
            Column(Modifier.weight(1f)) {
                Text(event.type.label, fontWeight = FontWeight.Bold)
                val date = event.date.format(calendarShortDate)
                Text(listOf(event.amount, date).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
                val certaintyText = if (status == event.certainty.label) status else "${event.certainty.label} · $status"
                Text(
                    certaintyText,
                    color = when {
                        estimated -> colors.onSurfaceVariant
                        days == 0L -> colors.error
                        days == 1L -> colors.tertiary
                        days in 2..7 -> colors.primary
                        else -> colors.onSurfaceVariant
                    },
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}
