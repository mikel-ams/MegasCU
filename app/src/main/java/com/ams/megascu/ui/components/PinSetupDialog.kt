package com.ams.megascu.ui.components

import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.launch

@Composable
fun PinSetupDialog(
    onPinSet: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    var step by remember { mutableStateOf(1) }
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()
    val flashErrorColor = remember { Animatable(0f) }

    LaunchedEffect(error) {
        if (error) {
            delay(5000)
            error = false
        }
    }

    R21Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 12.dp)
                .expressiveModalEntrance(),
            shape = RoundedCornerShape(32.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()).padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(62.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = ShieldLockIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                androidx.compose.animation.AnimatedContent(targetState = step,
                    transitionSpec = { fadeIn(tween(ExpressiveMotion.Fade)) togetherWith fadeOut(tween(ExpressiveMotion.Fade)) },
                    label = "pinStage") { stage ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Paso $stage de 2", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            repeat(2) { index ->
                                Surface(Modifier.weight(1f).height(5.dp), shape = RoundedCornerShape(4.dp),
                                    color = if (index < stage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant) {}
                            }
                        }
                        Text(if (stage == 1) "Crear Nuevo PIN" else "Confirmar PIN",
                            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                        Text(if (stage == 1) "Introduce un PIN de 4 dígitos para proteger la app" else "Ingresa nuevamente el PIN para confirmar",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
                Spacer(modifier = Modifier.height(22.dp))

                fun triggerErrorFeedback() {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    error = true
                    coroutineScope.launch {
                        flashErrorColor.snapTo(1f)
                        flashErrorColor.animateTo(0f, animationSpec = tween(500))
                    }
                    coroutineScope.launch {
                        kotlinx.coroutines.delay(200)
                        if (step == 1) pin = "" else confirmPin = ""
                    }
                }

                val currentInput = if (step == 1) pin else confirmPin
                val pinShapes = rememberR133PinShapes(currentInput.length, phase = step)

                // Expressive PIN indicators
                Row(
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (i in 0 until 4) {
                        val isFilled = i < currentInput.length
                        val sizeDp by animateDpAsState(
                            targetValue = if (isFilled) 22.dp else 15.dp,
                            animationSpec = spring(stiffness = Spring.StiffnessMedium),
                            label = "pinSetupIndicatorSize_$i"
                        )

                        val baseColor = if (isFilled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest
                        val indicatorColor = lerp(baseColor, MaterialTheme.colorScheme.error, flashErrorColor.value)

                        Surface(
                            shape = r133PinShape(i, isFilled, pinShapes),
                            color = indicatorColor,
                            modifier = Modifier.size(sizeDp)
                        ) {}
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                if (error) {
                    Text(
                        "Los PIN no coinciden o tienen menos de 4 dígitos",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                ExpressivePinKeypad(remaining = 4 - currentInput.length) { key ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    val input = if (step == 1) pin else confirmPin
                    if (key == "DEL") {
                        if (input.isNotEmpty()) {
                            val updated = input.dropLast(1)
                            if (step == 1) pin = updated else confirmPin = updated
                            pinShapes.update(updated.length)
                            error = false
                        }
                    } else {
                        if (input.length < 4) {
                            val updated = input + key
                            if (step == 1) pin = updated else confirmPin = updated
                            pinShapes.update(updated.length)
                            error = false
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ExpressiveTextButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.heightIn(min = 46.dp)
                    ) {
                        Text("Cancelar")
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    ExpressiveButton(
                        onClick = {
                            if (step == 1) {
                                if (pin.length == 4) step = 2 else triggerErrorFeedback()
                            } else {
                                if (pin == confirmPin && confirmPin.length == 4) {
                                    onPinSet(pin)
                                } else {
                                    triggerErrorFeedback()
                                }
                            }
                        },
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.heightIn(min = 46.dp)
                    ) {
                        Text(if (step == 1) "Siguiente" else "Confirmar", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
