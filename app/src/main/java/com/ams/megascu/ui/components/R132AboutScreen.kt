package com.ams.megascu.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.graphics.Color
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.ams.megascu.BuildConfig
import com.ams.megascu.R
import com.ams.megascu.utils.GitHubUpdateChecker
import com.ams.megascu.utils.PurchaseAlertHelper
import compose.icons.FontAwesomeIcons
import compose.icons.fontawesomeicons.Brands
import compose.icons.fontawesomeicons.brands.Facebook
import compose.icons.fontawesomeicons.brands.Github
import compose.icons.fontawesomeicons.brands.Instagram
import compose.icons.fontawesomeicons.brands.Whatsapp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import kotlinx.coroutines.delay

private fun openR132Link(context: Context, url: String) {
    try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    catch (_: Exception) { Toast.makeText(context, "No se pudo abrir el enlace.", Toast.LENGTH_SHORT).show() }
}

/** Opaque full-size destination, no scrim, dimming, drag handle or sheet progress. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun R132AboutScreen(onDismiss: () -> Unit, onOpenChangelog: () -> Unit = {}, onProgress: (Float) -> Unit = {}, active: Boolean = true) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val repo = "https://github.com/${GitHubUpdateChecker.DEFAULT_REPO}"
    val prefs = remember(context) { context.getSharedPreferences("megas_prefs", Context.MODE_PRIVATE) }
    var devMode by remember { mutableStateOf(com.ams.megascu.utils.DeveloperPreferences.enabled(prefs)) }
    var taps by remember { mutableIntStateOf(0) }
    var lastTap by remember { mutableLongStateOf(0L) }
    val logoProgress = LocalR26AboutProgress.current
    var pressed by remember { mutableStateOf(false) }
    var superSaiyan by remember { mutableStateOf(false) }
    var showDonations by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { onProgress(0f) }
    LaunchedEffect(pressed) { if (pressed && !superSaiyan) { delay(3000); superSaiyan = true } }
    var showLicenses by rememberSaveable { mutableStateOf(false) }
    val aboutScroll = rememberScrollState()
    val appPhase = rememberSaveable { mutableFloatStateOf(0f) }
    val developerPhase = rememberSaveable { mutableFloatStateOf(0f) }
    val heartPhase = rememberSaveable { mutableFloatStateOf(0f) }
    BackHandler(enabled = active && !showLicenses && !showDonations, onBack = onDismiss)
    val navigationMotion = LocalMotionPolicy.current.loopsEnabled
    val pageForeground = r133ReadableForeground(colors.r133Page, colors.onSurface)
    AnimatedContent(
        targetState = showLicenses,
        modifier = Modifier.fillMaxSize().zIndex(10f),
        transitionSpec = { r16SharedAxisX(forward = targetState, motion = navigationMotion) },
        label = "r16AboutLicenses"
    ) { licenses ->
    val destinationActive = active && licenses == showLicenses
    if (licenses) {
        OpenSourceLicensesScreen(onBack = { showLicenses = false }, active = destinationActive)
    } else {
    Scaffold(modifier = Modifier.fillMaxSize().r15DestinationInput(destinationActive), containerColor = colors.r133Page,
        contentColor = pageForeground,
        topBar = { TopAppBar(title = { Text("Acerca de", fontWeight = FontWeight.Bold) },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent,
                scrolledContainerColor = Color.Transparent, titleContentColor = pageForeground,
                navigationIconContentColor = pageForeground),
            navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Volver") } }) }) { insets ->
        val intro: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                R132AboutCard(containerOverride = colors.r16AboutApp) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.pointerInput(superSaiyan) { detectTapGestures(onPress = {
                            if (!superSaiyan) { pressed = true; try { tryAwaitRelease() } finally { pressed = false } }
                        }) }.graphicsLayer {
                            val p = logoProgress?.value ?: 1f
                            val t = r26LogoProgress(p)
                            scaleX = r26LogoScale(p)
                            scaleY = scaleX
                            rotationZ = -18f * (1f - t)
                            alpha = t
                        }) {
                            R28RotatingCookie(112.dp, colors.primaryContainer, appPhase, destinationActive && !showDonations) {
                                AnimatedAboutLogo(playAnimation = false, isSuperSaiyan = superSaiyan, staticEntry = true)
                            }
                        }
                        if (superSaiyan) Text("SÚPER SAYAYIN 8-BIT", color = r133ReadableForeground(colors.r16AboutApp, colors.primary), style = MaterialTheme.typography.labelMedium)
                        Text("MegasCU", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                        Text(stringResource(R.string.app_subtitle), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
                            color = r133ReadableForeground(colors.r16AboutApp, colors.onSurfaceVariant))
                        FilledTonalButton(onClick = {
                            if (!devMode) {
                                val now = System.currentTimeMillis(); if (now - lastTap > 2000L) taps = 0
                                lastTap = now; taps++
                                if (taps >= 7) { devMode = true; prefs.edit().putBoolean(com.ams.megascu.utils.DeveloperPreferences.key, true).apply(); taps = 0
                                    Toast.makeText(context, "Modo de Pruebas Activado. Revisa la Configuración.", Toast.LENGTH_LONG).show()
                                } else if (taps >= 3) Toast.makeText(context, "Faltan ${7 - taps} toques", Toast.LENGTH_SHORT).show()
                            }
                        }, colors = ButtonDefaults.filledTonalButtonColors(containerColor = colors.r16AboutDeveloper,
                            contentColor = r133ReadableForeground(colors.r16AboutDeveloper, colors.onSurface))) {
                            Text("Versión ${BuildConfig.VERSION_NAME}", textAlign = TextAlign.Center)
                            if (devMode) { Spacer(Modifier.width(6.dp)); Icon(Icons.Rounded.BugReport, "Modo desarrollador") }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            R132SocialButton("Telegram", Modifier.weight(1f), icon = {
                                Icon(painterResource(R.drawable.ic_telegram_modern), null, Modifier.size(20.dp))
                            }) { openR132Link(context, "https://t.me/megascu_app") }
                            R132SocialButton("GitHub", Modifier.weight(1f), icon = {
                                Icon(FontAwesomeIcons.Brands.Github, null, Modifier.size(20.dp))
                            }) { openR132Link(context, repo) }
                        }
                    }
                }
                R132AboutCard(containerOverride = colors.r16AboutDeveloper) {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        R28RotatingCookie(132.dp, Color(0xFFF4DCBD), developerPhase, destinationActive && !showDonations) {
                            Image(
                                painter = painterResource(R.drawable.app_movil_shop),
                                contentDescription = "App Móvil Shop",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(100.dp).clip(CircleShape)
                            )
                        }
                        Text("DESARROLLADO Y DISEÑADO POR", style = MaterialTheme.typography.labelMedium,
                            color = r133ReadableForeground(colors.r16AboutDeveloper, colors.onSurfaceVariant))
                        Text("App Móvil Shop", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            R132SocialIcon("WhatsApp", FontAwesomeIcons.Brands.Whatsapp) { openR132Link(context, "https://wa.me/5353226526") }
                            R132SocialIcon("Facebook", FontAwesomeIcons.Brands.Facebook) { openR132Link(context, "https://www.facebook.com/appmovilshop.cu") }
                            R132SocialIcon("Instagram", FontAwesomeIcons.Brands.Instagram) { openR132Link(context, "https://www.instagram.com/appmovilshop") }
                        }
                        Text(stringResource(R.string.copyright_text), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center,
                            color = r133ReadableForeground(colors.r16AboutDeveloper, colors.onSurfaceVariant))
                    }
                }
            }
        }
        val support: @Composable () -> Unit = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("SOPORTE", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.labelLarge,
                        color = r133ReadableForeground(colors.r133Page, colors.primary), fontWeight = FontWeight.Bold)
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        R132SupportRow(Icons.Rounded.History, "Historial de cambios", 0, onOpenChangelog)
                        R132SupportRow(Icons.Rounded.FavoriteBorder, "Donar", 1) { showDonations = true }
                        R132SupportRow(Icons.Rounded.StarBorder, "Dar una estrella en GitHub", 2) { openR132Link(context, repo) }
                        R132SupportRow(Icons.Rounded.Feedback, "Enviar comentarios", 3) { openR132Link(context, "https://t.me/megascu_app") }
                        R132SupportRow(Icons.Rounded.Info, "Licencias de código abierto", 4) { showLicenses = true }
                    }
                }
        }
        R192AdaptivePanes(Modifier.fillMaxSize().padding(insets),
            primary = { Column(Modifier.fillMaxSize().r15AlphaEdges(aboutScroll).verticalScroll(aboutScroll).padding(20.dp)) { intro() } },
            secondary = {
                if (showDonations && destinationActive) R132DonationSheet(repo, heartPhase, onDismiss = { showDonations = false }, embedded = true)
                else {
                    val supportScroll = rememberScrollState()
                    Column(Modifier.fillMaxSize().r15AlphaEdges(supportScroll).verticalScroll(supportScroll).padding(20.dp)) { support() }
                }
            },
            compact = {
                Column(Modifier.widthIn(max = 680.dp).fillMaxWidth().r15AlphaEdges(aboutScroll).verticalScroll(aboutScroll).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)) { intro(); support() }
                if (showDonations && destinationActive) R132DonationSheet(repo, heartPhase, onDismiss = { showDonations = false })
            })
    }
    }
    }
}

@Composable
private fun R132AboutCard(highlighted: Boolean = false, containerOverride: Color? = null, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    val container = containerOverride ?: if (highlighted) colors.r133Raised else colors.r133Card
    Surface(shape = RoundedCornerShape(28.dp), color = container,
        contentColor = r133ReadableForeground(container, colors.onSurface), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
private fun R132SocialButton(label: String, modifier: Modifier, icon: @Composable () -> Unit, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val foreground = if (colors.r133Page.luminance() < 0.45f) Color.Black else Color.White
    val background = r192ContrastBackground(colors.primary, foreground)
    FilledTonalButton(onClick, modifier.heightIn(min = 48.dp), shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.filledTonalButtonColors(containerColor = background, contentColor = foreground),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)) {
        icon(); Spacer(Modifier.width(8.dp)); Text(label, textAlign = TextAlign.Center)
    }
}

@Composable
private fun R132SocialIcon(label: String, icon: ImageVector, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    FilledTonalIconButton(onClick, modifier = Modifier.size(48.dp),
        colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = colors.r16AboutApp,
            contentColor = r133ReadableForeground(colors.r16AboutApp, colors.primary))) {
        Icon(icon, label, Modifier.size(23.dp))
    }
}

@Composable
private fun R132SupportRow(icon: ImageVector, label: String, index: Int, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val top = if (index == 0) 24.dp else 5.dp
    val bottom = if (index == 4) 24.dp else 5.dp
    val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale.coerceAtLeast(1f)
    val rowHeight = 60.dp * scale
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth().height(rowHeight),
        shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom),
        color = colors.r133Card, contentColor = r133ReadableForeground(colors.r133Card, colors.onSurface)) {
        Row(Modifier.padding(vertical = 6.dp, horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, null, tint = r133ReadableForeground(colors.r133Card, colors.primary))
            Text(label, modifier = Modifier.weight(1f), maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Icon(Icons.Rounded.KeyboardArrowRight, null, tint = r133ReadableForeground(colors.r133Card, colors.onSurfaceVariant))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun R132DonationSheet(repo: String, heartPhase: MutableFloatState, onDismiss: () -> Unit, embedded: Boolean = false) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var selected by rememberSaveable { mutableStateOf<Int?>(null) }
    BackHandler(enabled = embedded && selected == null, onBack = onDismiss)
    val donationBody: @Composable () -> Unit = {
        val donationScroll = rememberScrollState()
        Column(Modifier.widthIn(max = 680.dp).fillMaxWidth()
            .then(if (embedded) Modifier else Modifier.navigationBarsPadding())
            .r15AlphaEdges(donationScroll).verticalScroll(donationScroll)
            .padding(horizontal = 20.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(shape = RoundedCornerShape(30.dp), color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
                Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    R28RotatingCookie(80.dp, colors.primary, heartPhase, selected == null) {
                        Icon(Icons.Rounded.Favorite, null, tint = colors.onPrimary, modifier = Modifier.size(34.dp))
                    }
                    Text("Gracias por usar MegasCU", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                    Text("MegasCU es un proyecto hecho para facilitar el día a día de quienes usamos Cubacel. Si te resulta útil, puedes apoyar su desarrollo con una pequeña donación en CUP. Cada aporte cuenta, y seguir usando y compartiendo la app también ayuda.")
                }
            }
            val starInteraction = remember { MutableInteractionSource() }
            Surface(onClick = { openR132Link(context, repo) }, interactionSource = starInteraction,
                shape = rememberExpressiveMorphShape(24.dp, 12.dp, starInteraction),
                color = colors.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.Star, null, tint = colors.primary, modifier = Modifier.size(32.dp))
                    Column(Modifier.weight(1f)) { Text("Dale una estrella en GitHub", fontWeight = FontWeight.Bold); Text("Es gratis y ayuda a que más personas conozcan MegasCU.", style = MaterialTheme.typography.bodySmall) }
                    Icon(Icons.Rounded.KeyboardArrowRight, null)
                }
            }
            R132DonationOption(500, "Invítame a una pizza", Icons.Rounded.LocalPizza, true, Modifier.fillMaxWidth()) { selected = 500 }
            R192DonationGrid(onSelect = { selected = it })
            Text("Las cantidades son sugerencias. Transfermóvil se abrirá para que completes la operación manualmente; MegasCU no realiza cobros ni confirma transferencias.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
    if (embedded) Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Volver") }
            Text("Donaciones", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
        Box(Modifier.weight(1f).fillMaxWidth()) { donationBody() }
    } else {
        val sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
        )
        R21ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState,
            modifier = Modifier.r17FullSheetHeight(),
            containerColor = colors.surface,
            contentColor = colors.onSurface,
            tonalElevation = 0.dp,
            shape = r17SheetShape,
            dragHandle = { ExpressiveDragHandle() },
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
        ) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) { donationBody() }
        }
    }
    selected?.let { amount ->
        R21AlertDialog(onDismissRequest = { selected = null }, title = { Text("Apoyar con $amount CUP") },
            text = { Text("Se abrirá Transfermóvil. Comprueba los datos del destinatario y el importe antes de confirmar en esa aplicación. Si no tienes los datos de donación, consulta al desarrollador por sus canales oficiales.") },
            confirmButton = { ExpressiveButton(onClick = { selected = null; PurchaseAlertHelper.launchTransfermovil(context) }) { Text("Abrir Transfermóvil") } },
            dismissButton = { TextButton(onClick = { selected = null }) { Text("Cancelar") } })
    }
}

@Composable
private fun R132DonationOption(amount: Int, label: String, icon: ImageVector, featured: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val container = if (featured) colors.primaryContainer else colors.r133Card
    val interaction = remember { MutableInteractionSource() }
    Surface(onClick = onClick, interactionSource = interaction, modifier = modifier.heightIn(min = 112.dp),
        shape = rememberExpressiveMorphShape(if (featured) 30.dp else 24.dp, 12.dp, interaction),
        color = container, contentColor = r133ReadableForeground(container, if (featured) colors.onPrimaryContainer else colors.onSurface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, null, tint = r133ReadableForeground(container, colors.primary), modifier = Modifier.size(28.dp))
            if (featured) Text("SUGERENCIA PREFERIDA", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            if (!featured) Spacer(Modifier.weight(1f))
            Text("$amount CUP", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
        }
    }
}

/** Only the backing shape turns. Preserve its phase while a modal obscures it. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun R28RotatingCookie(size: androidx.compose.ui.unit.Dp, color: Color, phase: MutableFloatState, active: Boolean,
    content: @Composable () -> Unit) {
    val shape = MaterialShapes.Cookie9Sided.toShape()
    val motion = LocalMotionPolicy.current
    val owner = LocalLifecycleOwner.current
    var visible by remember { mutableStateOf(false) }
    val running = active && visible && motion.loopsEnabled
    LaunchedEffect(running, owner) {
        if (!running) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val start = phase.floatValue
            animate(start, start + 360f,
                animationSpec = infiniteRepeatable(tween<Float>(12_000, easing = LinearEasing))
            ) { angle, _ -> phase.floatValue = angle % 360f }
        }
    }
    Box(Modifier.size(size).onGloballyPositioned { coordinates ->
        visible = !coordinates.boundsInWindow().isEmpty
    }, contentAlignment = Alignment.Center) {
        Box(Modifier.matchParentSize()
            .graphicsLayer { rotationZ = phase.floatValue }
            .background(color, shape))
        content()
    }
}

/** Measure all four options at their actual column width, then give every card the maximum height. */
@Composable
private fun R192DonationGrid(onSelect: (Int) -> Unit) {
    val options = listOf(Triple(250, "Un pequeño apoyo", Icons.Rounded.FavoriteBorder),
        Triple(1000, "Regálame un refresco", Icons.Rounded.LocalDrink),
        Triple(1500, "Invítame a una merienda", Icons.Rounded.Fastfood),
        Triple(2000, "Invítame a comer algo rico", Icons.Rounded.Restaurant))
    SubcomposeLayout(Modifier.fillMaxWidth()) { constraints ->
        val gap = 10.dp.roundToPx()
        val columns = if (constraints.maxWidth >= 280.dp.roundToPx()) 2 else 1
        val width = ((constraints.maxWidth - gap * (columns - 1)) / columns).coerceAtLeast(1)
        fun measureOption(i: Int, probe: Boolean, height: Int? = null): androidx.compose.ui.layout.Placeable {
            val (amount, label, icon) = options[i]
            val measurable = subcompose("${if (probe) "probe" else "card"}-$i") {
                R132DonationOption(amount, label, icon, false, Modifier.fillMaxWidth()) { onSelect(amount) }
            }.single()
            return measurable.measure(if (height == null) Constraints.fixedWidth(width) else Constraints.fixed(width, height))
        }
        val height = options.indices.maxOf { measureOption(it, true).height }
        val cards = options.indices.map { measureOption(it, false, height) }
        val rows = (options.size + columns - 1) / columns
        layout(constraints.maxWidth, constraints.constrainHeight(rows * height + (rows - 1) * gap)) {
            cards.forEachIndexed { i, card -> card.placeRelative((i % columns) * (width + gap), (i / columns) * (height + gap)) }
        }
    }
}


private data class OpenSourceLicense(val name: String, val license: String, val asset: String, val url: String)

private val openSourceLicenses = listOf(
    OpenSourceLicense("MegasCU", "MIT", "megascu.txt", "https://github.com/mikel-ams/MegasCU"),
    OpenSourceLicense("AndroidX y Jetpack Compose", "Apache 2.0", "apache-2.0.txt", "https://github.com/androidx/androidx"),
    OpenSourceLicense("Kotlin", "Apache 2.0", "apache-2.0.txt", "https://github.com/JetBrains/kotlin"),
    OpenSourceLicense("Kotlin Coroutines", "Apache 2.0", "apache-2.0.txt", "https://github.com/Kotlin/kotlinx.coroutines"),
    OpenSourceLicense("Vico", "Apache 2.0", "apache-2.0.txt", "https://github.com/patrykandpatrick/vico"),
    OpenSourceLicense("Android APK Signature Scheme (apksig)", "Apache 2.0", "apksig-9.1.1.txt", "https://android.googlesource.com/platform/tools/apksig/"),
    OpenSourceLicense("Google Material Icons", "Apache 2.0", "apache-2.0.txt", "https://github.com/google/material-design-icons"),
    OpenSourceLicense("Compose Icons", "MIT", "compose-icons.txt", "https://github.com/DevSrSouza/compose-icons"),
    OpenSourceLicense("Font Awesome Free", "CC BY 4.0 (iconos)", "font-awesome.txt", "https://github.com/FortAwesome/Font-Awesome"),
    OpenSourceLicense("Space Mono", "SIL Open Font License 1.1", "space-mono.txt", "https://github.com/googlefonts/spacemono"),
    OpenSourceLicense("Caveat", "SIL Open Font License 1.1", "caveat-ofl.txt", "https://github.com/googlefonts/caveat")
)

/** R14: connected tonal license catalog and full, selectable legal text. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OpenSourceLicensesScreen(onBack: () -> Unit, active: Boolean = true) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val navigationMotion = LocalMotionPolicy.current.loopsEnabled
    val pageForeground = r133ReadableForeground(colors.r133Page, colors.onSurface)
    var selectedName by rememberSaveable { mutableStateOf<String?>(null) }
    val back = { if (selectedName == null) onBack() else selectedName = null }
    val listScroll = rememberScrollState()
    BackHandler(enabled = active, onBack = back)
    AnimatedContent(
        targetState = selectedName,
        modifier = Modifier.fillMaxSize(),
        transitionSpec = { r16SharedAxisX(forward = targetState != null, motion = navigationMotion) },
        label = "r16LicenseDetail"
    ) { destination ->
    val entry = openSourceLicenses.find { it.name == destination }
    Scaffold(
        modifier = Modifier.fillMaxSize().r15DestinationInput(active && destination == selectedName),
        containerColor = colors.r133Page,
        contentColor = pageForeground,
        topBar = {
            TopAppBar(
                title = { Text(entry?.name ?: "Licencias de código abierto") },
                navigationIcon = {
                    IconButton(onClick = back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Volver") }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.r133Page,
                    scrolledContainerColor = colors.r133Page,
                    titleContentColor = pageForeground,
                    navigationIconContentColor = pageForeground
                )
            )
        }
    ) { insets ->
        Box(Modifier.fillMaxSize().padding(insets), contentAlignment = Alignment.TopCenter) {
            key(entry?.name) {
                val detailScroll = rememberScrollState()
                Column(
                    Modifier.widthIn(max = 680.dp).fillMaxWidth()
                        .r15AlphaEdges(if (entry == null) listScroll else detailScroll)
                        .verticalScroll(if (entry == null) listScroll else detailScroll).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (entry == null) {
                        R132AboutCard(highlighted = true) {
                            R14LicenseIcon(Icons.Rounded.Info, 56)
                            Text("Construido con código abierto", style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold)
                            Text("MegasCU utiliza bibliotecas, iconos y fuentes de código abierto. Consulta sus licencias, avisos de autoría y proyectos originales.",
                                style = MaterialTheme.typography.bodyMedium)
                            Text("${openSourceLicenses.size} proyectos y recursos", style = MaterialTheme.typography.labelLarge,
                                color = r133ReadableForeground(colors.r133Raised, colors.primary))
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            openSourceLicenses.forEachIndexed { index, license ->
                                val top = if (index == 0) 24.dp else 5.dp
                                val bottom = if (index == openSourceLicenses.lastIndex) 24.dp else 5.dp
                                Surface(
                                    onClick = { selectedName = license.name },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                                    shape = RoundedCornerShape(topStart = top, topEnd = top,
                                        bottomStart = bottom, bottomEnd = bottom),
                                    color = colors.r133Card,
                                    contentColor = r133ReadableForeground(colors.r133Card, colors.onSurface)
                                ) {
                                    Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                        R14LicenseIcon(r14LicenseIcon(license), 42)
                                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(license.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(license.license, style = MaterialTheme.typography.bodySmall,
                                                color = r133ReadableForeground(colors.r133Card, colors.onSurfaceVariant))
                                        }
                                        Icon(Icons.Rounded.KeyboardArrowRight, null,
                                            tint = r133ReadableForeground(colors.r133Card, colors.onSurfaceVariant))
                                    }
                                }
                            }
                        }
                    } else {
                        val licenseText = remember(entry, context) {
                            runCatching { context.assets.open("licenses/${entry.asset}").bufferedReader().use { it.readText() } }
                                .getOrDefault("El texto de la licencia no está disponible.")
                        }
                        R132AboutCard(highlighted = true) {
                            R14LicenseIcon(r14LicenseIcon(entry), 52)
                            Text(entry.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Surface(shape = CircleShape, color = colors.r133Card,
                                contentColor = r133ReadableForeground(colors.r133Card, colors.onSurface)) {
                                Text(entry.license, Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
                            }
                            FilledTonalButton(onClick = { openR132Link(context, entry.url) },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(containerColor = colors.primaryContainer,
                                    contentColor = r133ReadableForeground(colors.primaryContainer, colors.onPrimaryContainer))) {
                                Icon(Icons.Rounded.OpenInNew, null, Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Ver proyecto original")
                            }
                        }
                        R132AboutCard {
                            Row(verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Description, null,
                                    tint = r133ReadableForeground(colors.r133Card, colors.primary))
                                Text("Texto de la licencia", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            HorizontalDivider(color = colors.r133Raised)
                            SelectionContainer {
                                Text(licenseText, style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.fillMaxWidth())
                            }
                        }
                        FilledTonalButton(onClick = back, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(containerColor = colors.r133Raised,
                                contentColor = r133ReadableForeground(colors.r133Raised, colors.onSurface))) {
                            Text("Volver a las licencias")
                        }
                    }
                }
            }
        }
    }
    }
}

private fun r14LicenseIcon(license: OpenSourceLicense): ImageVector = when (license.name) {
    "MegasCU" -> Icons.Rounded.Code
    "AndroidX y Jetpack Compose" -> Icons.Rounded.Layers
    "Kotlin", "Kotlin Coroutines" -> Icons.Rounded.Code
    "Vico" -> Icons.Rounded.AutoGraph
    "Google Material Icons", "Compose Icons", "Font Awesome Free" -> Icons.Rounded.StarBorder
    "Space Mono", "Caveat" -> Icons.Rounded.TextFields
    else -> Icons.Rounded.Description
}

@Composable
private fun R14LicenseIcon(icon: ImageVector, size: Int) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(14.dp), color = colors.r133Raised,
        contentColor = r133ReadableForeground(colors.r133Raised, colors.primary), modifier = Modifier.size(size.dp)) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, null, Modifier.size(24.dp)) }
    }
}
