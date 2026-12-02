package com.ams.megascu.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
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
import compose.icons.fontawesomeicons.brands.Telegram
import compose.icons.fontawesomeicons.brands.Whatsapp
import kotlinx.coroutines.delay

private fun openR132Link(context: Context, url: String) {
    try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    catch (_: Exception) { Toast.makeText(context, "No se pudo abrir el enlace.", Toast.LENGTH_SHORT).show() }
}

/** Opaque full-size destination, no scrim, dimming, drag handle or sheet progress. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun R132AboutScreen(onDismiss: () -> Unit, onOpenChangelog: () -> Unit = {}, onProgress: (Float) -> Unit = {}) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    val repo = "https://github.com/${GitHubUpdateChecker.DEFAULT_REPO}"
    val prefs = remember(context) { context.getSharedPreferences("megas_prefs", Context.MODE_PRIVATE) }
    var devMode by remember { mutableStateOf(prefs.getBoolean("developer_mode_enabled", false)) }
    var taps by remember { mutableIntStateOf(0) }
    var lastTap by remember { mutableLongStateOf(0L) }
    var playLogo by remember { mutableStateOf(false) }
    var pressed by remember { mutableStateOf(false) }
    var superSaiyan by remember { mutableStateOf(false) }
    var showDonations by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { onProgress(0f); delay(200); playLogo = true }
    LaunchedEffect(pressed) { if (pressed && !superSaiyan) { delay(3000); superSaiyan = true } }
    var showLicenses by rememberSaveable { mutableStateOf(false) }
    if (showLicenses) {
        OpenSourceLicensesScreen(onBack = { showLicenses = false })
        return
    }
    BackHandler(enabled = !showDonations, onBack = onDismiss)
    Scaffold(modifier = Modifier.fillMaxSize().zIndex(10f), containerColor = colors.background,
        topBar = { TopAppBar(title = { Text("Acerca de", fontWeight = FontWeight.Bold) },
            navigationIcon = { IconButton(onClick = onDismiss) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Volver") } }) }) { insets ->
        Box(Modifier.fillMaxSize().padding(insets), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 680.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)) {
                R132AboutCard {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.pointerInput(superSaiyan) { detectTapGestures(onPress = {
                            if (!superSaiyan) { pressed = true; try { tryAwaitRelease() } finally { pressed = false } }
                        }) }) { AnimatedAboutLogo(playAnimation = playLogo, isSuperSaiyan = superSaiyan) }
                        if (superSaiyan) Text("SÚPER SAYAYIN 8-BIT", color = colors.primary, style = MaterialTheme.typography.labelMedium)
                        Text("MegasCU", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                        Text(stringResource(R.string.app_subtitle), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = colors.onSurfaceVariant)
                        OutlinedButton(onClick = {
                            if (!devMode) {
                                val now = System.currentTimeMillis(); if (now - lastTap > 2000L) taps = 0
                                lastTap = now; taps++
                                if (taps >= 7) { devMode = true; prefs.edit().putBoolean("developer_mode_enabled", true).apply(); taps = 0
                                    Toast.makeText(context, "Modo de Pruebas Activado. Revisa la Configuración.", Toast.LENGTH_LONG).show()
                                } else if (taps >= 3) Toast.makeText(context, "Faltan ${7 - taps} toques", Toast.LENGTH_SHORT).show()
                            }
                        }) { Text("Versión ${BuildConfig.VERSION_NAME}", textAlign = TextAlign.Center); if (devMode) { Spacer(Modifier.width(6.dp)); Icon(Icons.Rounded.BugReport, "Modo desarrollador") } }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            R132SocialButton("Telegram", FontAwesomeIcons.Brands.Telegram, Modifier.weight(1f)) { openR132Link(context, "https://t.me/megascu_app") }
                            R132SocialButton("GitHub", FontAwesomeIcons.Brands.Github, Modifier.weight(1f)) { openR132Link(context, repo) }
                        }
                    }
                }
                R132AboutCard {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Surface(shape = CircleShape, color = colors.secondaryContainer, modifier = Modifier.size(64.dp)) {
                            Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Code, null, tint = colors.onSecondaryContainer, modifier = Modifier.size(32.dp)) }
                        }
                        Text("DESARROLLADO Y DISEÑADO POR", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                        Text("App Móvil Shop", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            R132SocialIcon("WhatsApp", FontAwesomeIcons.Brands.Whatsapp) { openR132Link(context, "https://wa.me/5353226526") }
                            R132SocialIcon("Facebook", FontAwesomeIcons.Brands.Facebook) { openR132Link(context, "https://www.facebook.com/appmovilshop.cu") }
                            R132SocialIcon("Instagram", FontAwesomeIcons.Brands.Instagram) { openR132Link(context, "https://www.instagram.com/appmovilshop") }
                        }
                        Text(stringResource(R.string.copyright_text), style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center, color = colors.onSurfaceVariant)
                    }
                }
                R132AboutCard {
                    Text("SOPORTE", style = MaterialTheme.typography.labelLarge, color = colors.primary, fontWeight = FontWeight.Bold)
                    R132SupportRow(Icons.Rounded.History, "Historial de cambios", onOpenChangelog)
                    R132SupportRow(Icons.Rounded.FavoriteBorder, "Donar") { showDonations = true }
                    R132SupportRow(Icons.Rounded.Feedback, "Enviar comentarios") { openR132Link(context, "https://t.me/megascu_app") }
                    R132SupportRow(Icons.Rounded.StarBorder, "Dar una estrella en GitHub") { openR132Link(context, repo) }
                    R132SupportRow(Icons.Rounded.Info, "Licencias de código abierto") { showLicenses = true }
                }
            }
        }
    }
    if (showDonations) R132DonationSheet(repo = repo, onDismiss = { showDonations = false })
}

@Composable
private fun R132AboutCard(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
private fun R132SocialButton(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    OutlinedButton(onClick, modifier.heightIn(min = 48.dp), shape = RoundedCornerShape(18.dp), contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp)) {
        Icon(icon, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)); Text(label, textAlign = TextAlign.Center)
    }
}

@Composable
private fun R132SocialIcon(label: String, icon: ImageVector, onClick: () -> Unit) {
    OutlinedIconButton(onClick, modifier = Modifier.size(48.dp)) { Icon(icon, label, Modifier.size(23.dp)) }
}

@Composable
private fun R132SupportRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface) {
        Row(Modifier.padding(vertical = 12.dp, horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary); Text(label, modifier = Modifier.weight(1f)); Icon(Icons.Rounded.KeyboardArrowRight, null)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun R132DonationSheet(repo: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var selected by rememberSaveable { mutableStateOf<Int?>(null) }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = colors.surface) {
        Column(Modifier.fillMaxWidth().widthIn(max = 680.dp).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(shape = RoundedCornerShape(30.dp), color = colors.primaryContainer, contentColor = colors.onPrimaryContainer) {
                Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(shape = CircleShape, color = colors.primary, modifier = Modifier.size(72.dp)) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Favorite, null, tint = colors.onPrimary, modifier = Modifier.size(34.dp)) } }
                    Text("Gracias por usar MegasCU", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                    Text("MegasCU es un proyecto hecho para facilitar el día a día de quienes usamos Cubacel. Si te resulta útil, puedes apoyar su desarrollo con una pequeña donación en CUP. Cada aporte cuenta, y seguir usando y compartiendo la app también ayuda.")
                }
            }
            Surface(onClick = { openR132Link(context, repo) }, shape = RoundedCornerShape(24.dp), color = colors.surfaceContainerHigh, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(Icons.Rounded.Star, null, tint = colors.primary, modifier = Modifier.size(32.dp))
                    Column(Modifier.weight(1f)) { Text("Dale una estrella en GitHub", fontWeight = FontWeight.Bold); Text("Es gratis y ayuda a que más personas conozcan MegasCU.", style = MaterialTheme.typography.bodySmall) }
                    Icon(Icons.Rounded.KeyboardArrowRight, null)
                }
            }
            R132DonationOption(500, "Invítame a una pizza", Icons.Rounded.LocalPizza, true, Modifier.fillMaxWidth()) { selected = 500 }
            listOf(listOf(250, 1000), listOf(1500, 2000)).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { amount ->
                        val (label, icon) = when (amount) {
                            250 -> "Un pequeño apoyo" to Icons.Rounded.FavoriteBorder
                            1000 -> "Regálame un refresco" to Icons.Rounded.LocalDrink
                            1500 -> "Invítame a una merienda" to Icons.Rounded.Fastfood
                            else -> "Invítame a comer algo rico" to Icons.Rounded.Restaurant
                        }
                        R132DonationOption(amount, label, icon, false, Modifier.weight(1f)) { selected = amount }
                    }
                }
            }
            Text("Las cantidades son sugerencias. Transfermóvil se abrirá para que completes la operación manualmente; MegasCU no realiza cobros ni confirma transferencias.", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
    selected?.let { amount ->
        AlertDialog(onDismissRequest = { selected = null }, title = { Text("Apoyar con $amount CUP") },
            text = { Text("Se abrirá Transfermóvil. Comprueba los datos del destinatario y el importe antes de confirmar en esa aplicación. Si no tienes los datos de donación, consulta al desarrollador por sus canales oficiales.") },
            confirmButton = { Button(onClick = { selected = null; PurchaseAlertHelper.launchTransfermovil(context) }) { Text("Abrir Transfermóvil") } },
            dismissButton = { TextButton(onClick = { selected = null }) { Text("Cancelar") } })
    }
}

@Composable
private fun R132DonationOption(amount: Int, label: String, icon: ImageVector, featured: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = onClick, modifier = modifier.heightIn(min = 112.dp), shape = RoundedCornerShape(24.dp),
        color = if (featured) colors.primaryContainer else colors.r133Card, contentColor = if (featured) colors.onPrimaryContainer else colors.onSurface) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, null, tint = colors.primary, modifier = Modifier.size(28.dp))
            if (featured) Text("SUGERENCIA PREFERIDA", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Text("$amount CUP", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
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
    OpenSourceLicense("Google Material Icons", "Apache 2.0", "apache-2.0.txt", "https://github.com/google/material-design-icons"),
    OpenSourceLicense("Compose Icons", "MIT", "compose-icons.txt", "https://github.com/DevSrSouza/compose-icons"),
    OpenSourceLicense("Font Awesome Free", "CC BY 4.0 (iconos)", "font-awesome.txt", "https://github.com/FortAwesome/Font-Awesome"),
    OpenSourceLicense("Space Mono", "SIL Open Font License 1.1", "space-mono.txt", "https://github.com/googlefonts/spacemono"),
    OpenSourceLicense("Caveat", "SIL Open Font License 1.1", "caveat-ofl.txt", "https://github.com/googlefonts/caveat")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OpenSourceLicensesScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var selectedName by rememberSaveable { mutableStateOf<String?>(null) }
    val entry = openSourceLicenses.find { it.name == selectedName }
    val back = { if (entry == null) onBack() else selectedName = null }
    BackHandler(onBack = back)
    Scaffold(topBar = {
        TopAppBar(title = { Text(entry?.name ?: "Licencias de código abierto") },
            navigationIcon = { IconButton(onClick = back) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Volver") } })
    }) { insets ->
        key(entry) {
            Column(Modifier.fillMaxSize().padding(insets).verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (entry == null) {
                    Text("MegasCU utiliza bibliotecas, iconos y fuentes de código abierto. Consulta sus licencias, avisos de autoría y proyectos originales.")
                    openSourceLicenses.forEach { license ->
                        OutlinedButton(onClick = { selectedName = license.name }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            Column(Modifier.fillMaxWidth()) {
                                Text(license.name)
                                Text(license.license, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                } else {
                    val licenseText = remember(entry, context) {
                        runCatching { context.assets.open("licenses/${entry.asset}").bufferedReader().use { it.readText() } }
                            .getOrDefault("El texto de la licencia no está disponible.")
                    }
                    Text(entry.license, style = MaterialTheme.typography.titleMedium)
                    OutlinedButton(onClick = { openR132Link(context, entry.url) }) { Text("Ver proyecto original") }
                    Text(licenseText, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
