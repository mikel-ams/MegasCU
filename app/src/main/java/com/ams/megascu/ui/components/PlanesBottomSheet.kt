package com.ams.megascu.ui.components

import androidx.compose.runtime.remember
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.SideEffect


import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PhoneInTalk
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.SettingsPhone
import androidx.compose.material.icons.automirrored.rounded.Message
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.ams.megascu.R
import com.ams.megascu.ui.theme.CyberCyan
import com.ams.megascu.ui.theme.ElectricIndigo
import com.ams.megascu.data.db.PlanStatusEntity
import com.ams.megascu.utils.PurchaseAlertHelper
import com.ams.megascu.ui.components.PurchaseAlertCard
import com.ams.megascu.ui.modifiers.progressiveBlur
import com.ams.megascu.ui.modifiers.BlurDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch

data class EtecsaPlan(
    val title: String,
    val description: String,
    val price: String,
    val ussdCode: String
)

data class EtecsaCategory(
    val title: String,
    val description: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector?,
    val iconText: String? = null,
    val plans: List<EtecsaPlan>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlanesBottomSheet(
    planStatus: PlanStatusEntity?,
    onDismiss: () -> Unit,
    onSelectPlan: (String) -> Unit,
    onRequestRefresh: (() -> Unit)? = null,
    disableBlur: Boolean = false,
    onProgress: (Float) -> Unit = {},
    simSlot: Int = 1,
    isBusy: Boolean = false,
    isEmulator: Boolean = false,
    onConfirmedPurchase: ((String, Int, Int?) -> Unit)? = null,
    initialPurchaseCode: String? = null
) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("megas_prefs", android.content.Context.MODE_PRIVATE) }
    val alertState = remember(planStatus, prefs) {
        PurchaseAlertHelper.calculateAlertState(planStatus, prefs)
    }
    val scope = rememberCoroutineScope()
    val categories = listOf(
        EtecsaCategory(
            title = "Planes de Datos y Combos Combinados",
            description = "Vigencia 35 días",
            icon = Icons.Rounded.SwapVert,
            plans = listOf(
                EtecsaPlan("Plan 240 CUP", "4.5 GB", "240 CUP", "*133*1*4*1#"),
                EtecsaPlan("Plan 120 CUP", "2 GB + 15 min + 20 SMS", "120 CUP", "*133*1*4*2#"),
                EtecsaPlan("Plan 240 CUP", "4 GB + 35 min + 40 SMS", "240 CUP", "*133*1*4*3#"),
                EtecsaPlan("Plan 360 CUP", "6 GB + 60 min + 70 SMS", "360 CUP", "*133*1*4*4#"),
                EtecsaPlan("Plan toDus (600 MB)", "ToDus / Nauta", "25 CUP", "*133*1*2#"),
                EtecsaPlan("Bolsa LTE Diaria (200 MB)", "200 MB", "25 CUP", "*133*1*3#")
            )
        ),
        EtecsaCategory(
            title = "Planes de Voz / Minutos",
            description = "Vigencia 35 días",
            icon = Icons.Rounded.PhoneInTalk,
            plans = listOf(
                EtecsaPlan("5 Minutos", "", "37.50 CUP", "*133*3*1#"),
                EtecsaPlan("10 Minutos", "", "72.50 CUP", "*133*3*2#"),
                EtecsaPlan("15 Minutos", "", "105.00 CUP", "*133*3*3#"),
                EtecsaPlan("25 Minutos", "", "162.50 CUP", "*133*3*4#"),
                EtecsaPlan("40 Minutos", "", "250.00 CUP", "*133*3*5#")
            )
        ),
        EtecsaCategory(
            title = "Planes de Mensajería / SMS",
            description = "Vigencia 35 días",
            icon = Icons.AutoMirrored.Rounded.Message,
            plans = listOf(
                EtecsaPlan("20 SMS", "", "15.00 CUP", "*133*2*1#"),
                EtecsaPlan("50 SMS", "", "30.00 CUP", "*133*2*2#"),
                EtecsaPlan("90 SMS", "", "50.00 CUP", "*133*2*3#"),
                EtecsaPlan("120 SMS", "", "60.00 CUP", "*133*2*4#")
            )
        )
    )

    fun subscriptionFor(slot: Int): Int? = com.ams.megascu.data.ussd.SimOperatorUtils.getSubscriptionIdForSlot(context, slot)
    var planToConfirm by remember { mutableStateOf<EtecsaPlan?>(null) }
    var purchaseTarget by remember { mutableStateOf<Pair<Int, Int?>?>(null) }
    fun selectPlan(plan: EtecsaPlan) {
        if (isBusy || planToConfirm != null) return
        purchaseTarget = simSlot to subscriptionFor(simSlot)
        planToConfirm = plan
    }
    fun clearConfirmation() { planToConfirm = null; purchaseTarget = null }
    LaunchedEffect(initialPurchaseCode) {
        initialPurchaseCode?.let { code ->
            categories.flatMap { it.plans }.firstOrNull { it.ussdCode == code }?.let { selectPlan(it) }
        }
    }
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current

    if (planToConfirm != null) {
        val plan = planToConfirm!!
        val priceVal = plan.price.trim().removeSuffix("CUP").trim().toDoubleOrNull()?.takeIf { it.isFinite() && it > 0 }
        val currentBalance = planStatus?.balanceCup?.takeIf { it.isFinite() && it >= 0 } ?: -1.0
        val target = purchaseTarget
        val targetValid = target != null && target.first == simSlot && (isEmulator || (target.second != null && target.second == subscriptionFor(target.first)))
        val canAfford = priceVal != null && (currentBalance < 0 || currentBalance >= priceVal)
        
        AlertDialog(
            onDismissRequest = { clearConfirmation() },
            modifier = Modifier.expressiveModalEntrance(),
            title = { Text(when {
                !targetValid -> "SIM sin confirmar"
                priceVal == null -> "Precio no válido"
                !canAfford -> stringResource(R.string.insufficient_balance_title)
                else -> stringResource(R.string.confirm_purchase_title)
            }) },
            shape = RoundedCornerShape(28.dp),
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(plan.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(plan.description, style = MaterialTheme.typography.bodySmall)
                            Text(plan.price, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text("SIM ${target?.first ?: simSlot}", style = MaterialTheme.typography.titleSmall)
                    Text(if (currentBalance < 0) "Saldo sin consultar"
                        else "Saldo disponible: ${String.format(java.util.Locale.US, "%.2f", currentBalance)} CUP",
                        style = MaterialTheme.typography.bodyMedium)
                    val message = when {
                        !targetValid -> "La SIM no está disponible o cambió. Cancela y confirma de nuevo."
                        priceVal == null -> "No se pudo verificar el precio."
                        currentBalance < 0 -> "Saldo desconocido: la compra puede fallar. Comprueba tu saldo antes de continuar."
                        !canAfford -> "Saldo insuficiente para esta compra."
                        else -> "Saldo restante estimado: ${String.format(java.util.Locale.US, "%.2f", currentBalance - priceVal)} CUP"
                    }
                    Surface(shape = RoundedCornerShape(16.dp),
                        color = if (canAfford) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.errorContainer,
                        contentColor = if (canAfford) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onErrorContainer) {
                        Text(message, Modifier.fillMaxWidth().padding(12.dp), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                if (canAfford && targetValid && target != null) {
                    ExpressiveButton(
                        enabled = !isBusy,
                        onClick = {
                            if (planToConfirm != plan || isBusy) return@ExpressiveButton
                            if (!isEmulator && (target.second == null || subscriptionFor(target.first) != target.second)) {
                                clearConfirmation()
                                android.widget.Toast.makeText(context, "La SIM cambió. Confirma de nuevo.", android.widget.Toast.LENGTH_LONG).show()
                                return@ExpressiveButton
                            }
                            clearConfirmation()
                            if (onConfirmedPurchase != null) onConfirmedPurchase(plan.ussdCode, target.first, target.second)
                            else onSelectPlan(plan.ussdCode)
                            onDismiss()
                        }
                    ) {
                        Text(stringResource(R.string.btn_buy))
                    }
                }
            },
            dismissButton = {
                ExpressiveTextButton(
                    onClick = {
                        planToConfirm = null
                    }
                ) {
                    Text(if (canAfford) stringResource(R.string.btn_cancel) else stringResource(R.string.btn_understood), color = MaterialTheme.colorScheme.error)
                }
            }
        )
    }

    val view = androidx.compose.ui.platform.LocalView.current
    SideEffect {
        var parent = view.parent
        while (parent != null) {
            if (parent is androidx.compose.ui.window.DialogWindowProvider) {
                androidx.core.view.WindowCompat.setDecorFitsSystemWindows(parent.window, false)
                break
            }
            parent = parent.parent
        }
    }

    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    SheetProgressTracker(sheetState = sheetState, onProgress = onProgress)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        modifier = Modifier
            .statusBarsPadding()
            .padding(top = 40.dp),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
        dragHandle = { ExpressiveDragHandle() },
        scrimColor = Color.Black.copy(alpha = 0.35f),
        contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .align(Alignment.CenterHorizontally)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .testTag("planes_bottom_sheet")
        ) {
            ExpressiveSheetHeader("Planes Cubacel", Icons.Rounded.ShoppingCart, subtitle = "Paquetes de datos, llamadas y SMS")
            Spacer(modifier = Modifier.height(12.dp))

            val listState = rememberLazyListState()
            var selectedCategory by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(categories.firstOrNull { category -> category.plans.any { it.ussdCode == initialPurchaseCode } }?.title ?: categories.first().title) }
            val density = LocalDensity.current
            val (topScrollProgress, bottomScrollProgress) = expressiveScrollEdges(listState, 32.dp)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .progressiveBlur(
                        blurRadius = if (disableBlur) 0f else (16f * topScrollProgress),
                        height = with(LocalDensity.current) { (20.dp.toPx() * topScrollProgress) },
                        direction = BlurDirection.TOP
                    )
                    .progressiveBlur(
                        blurRadius = if (disableBlur) 0f else 20f * bottomScrollProgress,
                        height = with(LocalDensity.current) { 24.dp.toPx() * bottomScrollProgress },
                        direction = BlurDirection.BOTTOM
                    )
            ) {
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp)
                ) {
                    if (alertState.hasAlert) {
                        item {
                            PurchaseAlertCard(
                                alertState = alertState,
                                onScrollToCatalog = {
                                    scope.launch {
                                        listState.animateScrollToItem(index = 2)
                                    }
                                }
                            )
                        }
                    }

                    item {
                        ActivePlanHeaderCard(
                            planStatus = planStatus,
                            onRequestRefresh = onRequestRefresh
                        )
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Catálogo de planes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            ConnectedSegmentedGroup(
                                items = categories.mapIndexed { index, category ->
                                    SegmentOption(category.title, listOf("Datos", "Voz", "SMS")[index], category.icon)
                                },
                                selectedValue = selectedCategory,
                                onItemSelected = { selectedCategory = it },
                                showDotIndicator = false,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    item(key = "selected_plan_catalog") {
                        androidx.compose.animation.AnimatedContent(
                            targetState = selectedCategory,
                            transitionSpec = {
                                val direction = if (categories.indexOfFirst { it.title == targetState } > categories.indexOfFirst { it.title == initialState }) 1 else -1
                                (androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(ExpressiveMotion.Expand)) { it / 6 * direction } +
                                    androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(ExpressiveMotion.Fade)))
                                    .togetherWith(androidx.compose.animation.slideOutHorizontally(androidx.compose.animation.core.tween(ExpressiveMotion.Expand)) { -it / 6 * direction } +
                                        androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(ExpressiveMotion.Fade)))
                            }, label = "planCategory"
                        ) { categoryTitle ->
                            val category = categories.first { it.title == categoryTitle }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(category.title, style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp))
                                if (category.description.isNotBlank()) {
                                    Text(category.description, style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp))
                                }
                                category.plans.forEachIndexed { index, plan ->
                                    val top = if (index == 0) 24.dp else 4.dp
                                    val bottom = if (index == category.plans.lastIndex) 24.dp else 4.dp
                                    val colors = MaterialTheme.colorScheme
                                    Surface(
                                        onClick = { if (plan.ussdCode.startsWith("*")) selectPlan(plan) },
                                        enabled = !isBusy,
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                        shape = RoundedCornerShape(top, top, bottom, bottom),
                                        color = colors.surfaceContainerHigh,
                                        contentColor = colors.onSurface
                                    ) {
                                        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Column(Modifier.weight(1f)) {
                                                Text(plan.title, style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold)
                                                if (plan.description.isNotBlank()) Text(plan.description,
                                                    style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                                            }
                                            Surface(shape = RoundedCornerShape(14.dp), color = colors.primaryContainer,
                                                contentColor = colors.onPrimaryContainer) {
                                                Text(plan.price, Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Top fade overlay
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(16.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.surface.copy(alpha = topScrollProgress),
                                    Color.Transparent
                                )
                            )
                        )
                        .align(Alignment.TopCenter)
                )

                // Bottom fade overlay
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(16.dp)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0f),
                                    MaterialTheme.colorScheme.surface.copy(alpha = bottomScrollProgress)
                                )
                            )
                        )
                        .align(Alignment.BottomCenter)
                )
            }
        }
    }
}

@Composable
fun ActivePlanHeaderCard(
    planStatus: PlanStatusEntity?,
    onRequestRefresh: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    fun formatMb(value: Long?): String = when {
        value == null -> "—"
        value >= 1024L -> String.format(java.util.Locale.US, "%.2f GB", value / 1024.0)
        else -> "$value MB"
    }
    Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(shape = RoundedCornerShape(14.dp), color = colors.primary, contentColor = colors.onPrimary) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Saldo disponible", style = MaterialTheme.typography.labelMedium)
                        Text(planStatus?.let { String.format(java.util.Locale.US, "%.2f CUP", it.balanceCup) } ?: "—",
                            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                    }
                    if (onRequestRefresh != null) ExpressiveIconButton(onClick = onRequestRefresh, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Rounded.SwapVert, "Actualizar", tint = colors.onPrimary)
                    }
                }
            }
            val metric = homeMetricColors(HomeCardStyle.Bento, false, colors.primaryContainer, colors.onPrimaryContainer, colors.surface)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Datos restantes" to formatMb(planStatus?.let { it.dataMb + it.dataLteMb }),
                    "Bono .CU" to formatMb(planStatus?.bonusDataMb)).forEach { (title, value) ->
                    Surface(Modifier.weight(1f), shape = RoundedCornerShape(14.dp), color = metric.surface, contentColor = metric.foreground) {
                        Column(Modifier.padding(12.dp)) {
                            Text(title, style = MaterialTheme.typography.labelSmall)
                            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            planStatus?.let { plan ->
                if (plan.dataDays > 0) Text("Vencimiento de datos: ${plan.dataDays} días restantes", style = MaterialTheme.typography.labelMedium)
                if (!plan.nextRechargeDateStr.isNullOrBlank()) Text("Próxima recarga: ${plan.nextRechargeDateStr}", style = MaterialTheme.typography.labelMedium)
            } ?: Text("Actualiza tus recursos para consultar los datos disponibles.", style = MaterialTheme.typography.bodySmall)
        }
    }
}
