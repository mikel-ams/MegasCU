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
    onKey: (String) -> Unit
) {
    val keys = listOf(
        listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"),
        listOf(if (biometric) "BIO" else "", "0", "DEL")
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Dígitos restantes: ${remaining.coerceIn(0, 4)}", style = MaterialTheme.typography.labelMedium)
        BoxWithConstraints(Modifier.fillMaxWidth().widthIn(max = 280.dp)) {
            val keyWidth = ((maxWidth - 16.dp) / 3).coerceIn(48.dp, 72.dp)
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                keys.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { key ->
                            if (key.isEmpty()) {
                                Spacer(Modifier.size(keyWidth, 52.dp))
                            } else {
                                val interaction = remember { MutableInteractionSource() }
                                Surface(
                                    onClick = { onKey(key) }, enabled = enabled,
                                    interactionSource = interaction,
                                    shape = rememberExpressiveMorphShape(defaultRadius = 18.dp,
                                        pressedRadius = 8.dp, interactionSource = interaction),
                                    modifier = Modifier.size(keyWidth, 52.dp),
                                    color = if (key == "DEL" || key == "BIO") MaterialTheme.colorScheme.surfaceVariant
                                        else MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        when (key) {
                                            "DEL" -> Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "Borrar")
                                            "BIO" -> Icon(Icons.Rounded.Fingerprint, contentDescription = "Biometría")
                                            else -> Text(key, style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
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
