package com.ams.megascu.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Visual-only input. The parent owns the PIN, biometric flow and lockout state. */
@Composable
internal fun ExpressivePinKeypad(
    remaining: Int,
    biometric: Boolean = false,
    enabled: Boolean = true,
    fullExpressive: Boolean = false,
    compact: Boolean = false,
    onKey: (String) -> Unit
) {
    val keys = listOf(
        listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"),
        listOf(if (biometric) "BIO" else "", "0", "DEL")
    )
    val gap = if (fullExpressive) 12.dp else 8.dp
    val keyHeight = if (!fullExpressive) 52.dp else if (compact) 56.dp else 66.dp
    Column(horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(gap)) {
        if (!fullExpressive) Text("Dígitos restantes: ${remaining.coerceIn(0, 4)}", style = MaterialTheme.typography.labelMedium)
        BoxWithConstraints(if (fullExpressive) Modifier.widthIn(max = 330.dp).fillMaxWidth() else Modifier.fillMaxWidth().widthIn(max = 280.dp)) {
            val keyWidth = if (fullExpressive) ((maxWidth - gap * 2) / 3).coerceIn(0.dp, keyHeight) else ((maxWidth - 16.dp) / 3).coerceIn(48.dp, 72.dp)
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(gap)) {
                keys.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        row.forEach { key ->
                            if (key.isEmpty()) {
                                Spacer(Modifier.size(keyWidth, keyHeight))
                            } else {
                                val interaction = remember { MutableInteractionSource() }
                                val special = key == "DEL" || key == "BIO"
                                val colors = MaterialTheme.colorScheme
                                val keyTone = if (fullExpressive) {
                                    if (special) colors.r133Card else colors.r133Raised
                                } else if (special) colors.surfaceVariant else colors.secondaryContainer
                                Surface(
                                    onClick = { onKey(key) }, enabled = enabled,
                                    interactionSource = interaction,
                                    shape = rememberExpressiveMorphShape(defaultRadius = if (!fullExpressive) 18.dp else if (special) 22.dp else keyHeight / 2,
                                        pressedRadius = if (fullExpressive) 12.dp else 8.dp, interactionSource = interaction),
                                    modifier = Modifier.size(keyWidth, keyHeight),
                                    color = keyTone,
                                    contentColor = if (fullExpressive) r133ReadableForeground(keyTone, if (special) colors.primary else colors.onSurface) else contentColorFor(keyTone)
                                ) {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        when (key) {
                                            "DEL" -> Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "Borrar")
                                            "BIO" -> Icon(Icons.Rounded.Fingerprint, contentDescription = "Biometría")
                                            else -> Text(key, style = (if (fullExpressive) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleLarge).copy(fontWeight = FontWeight.Bold))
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
