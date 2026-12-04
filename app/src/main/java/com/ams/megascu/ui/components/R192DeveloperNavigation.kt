package com.ams.megascu.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun R192DeveloperNavigation(
    selected: R191DevPage,
    simulation: Boolean,
    onSelect: (R191DevPage) -> Unit,
    onBack: () -> Unit,
    onClose: () -> Unit,
    onDisable: () -> Unit,
    detail: @Composable (R191DevPage) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val pageState = rememberSaveableStateHolder()
    val hub: @Composable () -> Unit = {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            R191DeveloperHub(simulation, selected = selected, onOpen = onSelect)
            ExpressiveFilledTonalButton(onClick = onDisable, modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = colors.errorContainer, contentColor = colors.onErrorContainer)) {
                Icon(Icons.Rounded.PowerSettingsNew, null); Spacer(Modifier.width(8.dp)); Text("Desactivar Opciones de Desarrollador")
            }
        }
    }
    val normalSelected = if (selected == R191DevPage.DIAGNOSTICS) R191DevPage.HUB else selected
    val detailContent: @Composable () -> Unit = {
        AnimatedContent(normalSelected, modifier = Modifier.fillMaxSize(),
            transitionSpec = { r16SharedAxisX(targetState != R191DevPage.HUB) }, label = "r192DeveloperDetail") { page ->
            Box(Modifier.fillMaxSize().r192DestinationInput(page == normalSelected)) {
                if (page == R191DevPage.HUB) Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text("Selecciona una herramienta de desarrollo", style = MaterialTheme.typography.titleMedium)
                } else pageState.SaveableStateProvider(page.name) { detail(page) }
            }
        }
    }
    AnimatedContent(selected == R191DevPage.DIAGNOSTICS, modifier = Modifier.fillMaxSize(),
        transitionSpec = { r16SharedAxisX(targetState) }, label = "r192DeveloperDiagnostics") { diagnostics ->
        Box(Modifier.fillMaxSize().r192DestinationInput(diagnostics == (selected == R191DevPage.DIAGNOSTICS))) {
        if (diagnostics) {
            detail(R191DevPage.DIAGNOSTICS)
        } else R192AdaptivePanes(Modifier.fillMaxSize(),
        primary = { R192DeveloperFrame(R191DevPage.HUB.title, onClose, hub) },
        secondary = { R192DeveloperFrame(if (normalSelected == R191DevPage.HUB) "Herramientas" else normalSelected.title, onBack, detailContent) },
        compact = {
            R192DeveloperFrame(normalSelected.title, onBack) {
                AnimatedContent(normalSelected, modifier = Modifier.fillMaxSize(),
                    transitionSpec = { r16SharedAxisX(targetState != R191DevPage.HUB) }, label = "r192DeveloperCompact") { page ->
                    Box(Modifier.fillMaxSize().r192DestinationInput(page == normalSelected)) {
                        if (page == R191DevPage.HUB) hub() else pageState.SaveableStateProvider(page.name) { detail(page) }
                    }
                }
            }
        })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun R192DeveloperFrame(title: String, back: () -> Unit, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        TopAppBar(title = { Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2) },
            navigationIcon = { IconButton(onClick = back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Volver") } },
            windowInsets = WindowInsets(0, 0, 0, 0),
            colors = TopAppBarDefaults.topAppBarColors(containerColor = colors.r133Page,
                titleContentColor = r133ReadableForeground(colors.r133Page, colors.onSurface),
                navigationIconContentColor = r133ReadableForeground(colors.r133Page, colors.onSurface)))
        Box(Modifier.weight(1f).fillMaxWidth()) { content() }
    }
}

private fun Modifier.r192DestinationInput(active: Boolean): Modifier = if (active) this else
    clearAndSetSemantics { }.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
        }
    }
