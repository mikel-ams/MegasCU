@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.ams.megascu.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Move the existing composition, rather than constructing a second card or USSD entry point. */
@Composable
private fun rememberHomeSlot(content: @Composable () -> Unit): @Composable () -> Unit {
    val latest = rememberUpdatedState(content)
    val holder = rememberSaveableStateHolder()
    return remember { movableContentOf { holder.SaveableStateProvider("slot") { latest.value() } } }
}

/**
 * The production callbacks are owned by MegasMainApp. Each slot is invoked once per layout.
 * Compact keeps the original fixed resources card and scrolling body. Expanded assigns
 * resources/consumption and operations to independently scrolling, hinge-safe panes.
 */
@Composable
internal fun R192HomeCommandCenter(
    simple: Boolean,
    allowSplit: Boolean,
    busy: Boolean,
    refreshContainer: @Composable (@Composable () -> Unit) -> Unit,
    topBar: @Composable () -> Unit,
    bottomBar: @Composable () -> Unit,
    simpleFab: @Composable () -> Unit,
    resources: @Composable () -> Unit,
    loading: @Composable () -> Unit,
    consumption: @Composable () -> Unit,
    operations: @Composable () -> Unit,
    onOpenPlans: () -> Unit,
    onRefresh: () -> Unit,
    refreshing: Boolean = false
) {
    val top = rememberHomeSlot(topBar)
    val bottom = rememberHomeSlot(bottomBar)
    val fab = rememberHomeSlot(simpleFab)
    val resource = rememberHomeSlot(resources)
    val progress = rememberHomeSlot(loading)
    val usage = rememberHomeSlot(consumption)
    val actions = rememberHomeSlot(operations)
    // Each scroll position is retained even while its layout is not composed.
    val compactSimpleScroll = rememberScrollState()
    val compactExpertScroll = rememberScrollState()
    val supervisionScroll = rememberScrollState()
    val operationsScroll = rememberScrollState()
    val horizontalInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)

    R192AdaptivePanes(
        modifier = Modifier.fillMaxSize(),
        allowSplit = allowSplit,
        primary = {
            Box(Modifier.fillMaxSize().windowInsetsPadding(horizontalInsets)) {
                refreshContainer {
                    Scaffold(
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        topBar = { CompositionLocalProvider(LocalR28HeaderScroll provides supervisionScroll) { top() } },
                        containerColor = MaterialTheme.colorScheme.background
                    ) { padding ->
                        Column(
                            Modifier.fillMaxSize().hideFromGuidedCoach()
                                .padding(padding).consumeWindowInsets(padding)
                                .navigationBarsPadding()
                                .r15AlphaEdges(supervisionScroll).verticalScroll(supervisionScroll)
                                .padding(horizontal = 16.dp)
                        ) {
                            Spacer(Modifier.height(8.dp))
                            resource()
                            progress()
                            if (!simple) {
                                Spacer(Modifier.height(16.dp))
                                usage()
                            }
                            Spacer(Modifier.height(24.dp))
                        }
                    }
                }
            }
        },
        secondary = {
            Box(Modifier.fillMaxSize().windowInsetsPadding(horizontalInsets)) {
                Scaffold(
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    topBar = {
                        TopAppBar(
                            modifier = Modifier.r28ProgressiveHeader(operationsScroll),
                            title = { Text(if (simple) "Acciones rápidas" else "Operaciones",
                                style = MaterialTheme.typography.titleLarge) },
                            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                        )
                    },
                    bottomBar = { if (!simple) bottom() },
                    containerColor = MaterialTheme.colorScheme.background
                ) { padding ->
                    Column(
                        Modifier.fillMaxSize().hideFromGuidedCoach()
                            .padding(padding).consumeWindowInsets(padding)
                            .navigationBarsPadding()
                            .r15AlphaEdges(operationsScroll).verticalScroll(operationsScroll)
                            .padding(horizontal = 16.dp)
                    ) {
                        Spacer(Modifier.height(8.dp))
                        if (simple) {
                            Surface(shape = MaterialTheme.shapes.extraLarge,
                                color = MaterialTheme.colorScheme.r133Card,
                                contentColor = r133ReadableForeground(MaterialTheme.colorScheme.r133Card,
                                    MaterialTheme.colorScheme.onSurface)) {
                                Column(Modifier.fillMaxWidth().padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text("Modo Simple", style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold)
                                    Text("Solo recursos y acciones esenciales.", style = MaterialTheme.typography.bodyMedium)
                                    Button(onClick = onOpenPlans, modifier = Modifier.fillMaxWidth(), enabled = !busy) {
                                        Icon(Icons.Rounded.ShoppingCart, null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Comprar Paquetes")
                                    }
                                    FilledTonalButton(onClick = onRefresh, modifier = Modifier.fillMaxWidth(), enabled = !busy && !refreshing) {
                                        R28RefreshGlyph(refreshing, false, "loading_indicator", LocalContentColor.current, 20.dp)
                                        Spacer(Modifier.width(8.dp))
                                        Text(if (refreshing) "Actualizando recursos" else "Actualizar recursos")
                                    }
                                }
                            }
                        } else {
                            actions()
                        }
                        Spacer(Modifier.height(24.dp))
                    }
                }
            }
        },
        compact = {
            Box(Modifier.fillMaxSize().windowInsetsPadding(horizontalInsets)) {
                refreshContainer {
                    Scaffold(
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        topBar = { CompositionLocalProvider(LocalR28HeaderScroll provides (if (simple) compactSimpleScroll else compactExpertScroll)) { top() } },
                        bottomBar = { if (!simple) bottom() },
                        floatingActionButton = { if (simple) fab() },
                        containerColor = MaterialTheme.colorScheme.background
                    ) { padding ->
                        Box(Modifier.fillMaxSize().hideFromGuidedCoach(), contentAlignment = Alignment.TopCenter) {
                            Column(Modifier.widthIn(max = 680.dp).fillMaxSize()) {
                                if (simple) {
                                    Column(Modifier.fillMaxSize().verticalScroll(compactSimpleScroll)
                                        .padding(horizontal = 16.dp)
                                        .padding(top = padding.calculateTopPadding() + 8.dp,
                                            bottom = padding.calculateBottomPadding() + 24.dp)) {
                                        resource()
                                        progress()
                                    }
                                } else {
                                    Box(Modifier.padding(horizontal = 16.dp)
                                        .padding(top = padding.calculateTopPadding() + 8.dp, bottom = 4.dp)) {
                                        resource()
                                    }
                                    progress()
                                    Box(Modifier.weight(1f)) {
                                        Column(Modifier.fillMaxWidth().r15AlphaEdges(compactExpertScroll)
                                            .verticalScroll(compactExpertScroll).padding(horizontal = 16.dp)) {
                                            Spacer(Modifier.height(16.dp))
                                            usage()
                                            Spacer(Modifier.height(24.dp))
                                            actions()
                                            Spacer(Modifier.height(padding.calculateBottomPadding() + 24.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    )
}
