package com.ams.megascu.ui.components

import android.media.AudioAttributes
import android.media.SoundPool
import androidx.compose.ui.platform.LocalContext
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ams.megascu.BuildConfig
import com.ams.megascu.ui.theme.SpaceMono
import kotlinx.coroutines.delay
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlin.random.Random

/**
 * 8-Bit Retro Terminal Easter Egg Overlay.
 * Características:
 * 1. Simulación de escritura humana aleatoria con pausas, micro-vacilaciones y autocorrección de errores tipográficos (Typo + Backspace).
 * 2. Visualización 100% fondo negro puro sin dependencias de insets edge-to-edge que causen recortes en capas del sistema.
 * 3. Margen seguro inferior estricto y elevado para que los botones y la tarjeta queden siempre 100% visibles.
 * 4. Tipografía permanente Space Mono en todos los textos de la terminal.
 * 5. Crónica hacker de telecomunicaciones incluyendo las reformas tarifarias / tarifazo de 2025 en sintaxis de código/terminal.
 * 6. Post-procesado CRT: Scanlines, viñeta curva de cristal de tubo y micro-glitch aleatorio.
 */
@Composable
fun MatrixTerminalDialog(
    onAmoledChange: ((Boolean) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    // Manejo de botón Atrás del sistema para cerrar el huevo de pascua
    BackHandler(onBack = onDismiss)

    // Activa el tema AMOLED puro mientras el huevo de pascua esté abierto y lo restaura automáticamente al salir
    DisposableEffect(Unit) {
        onAmoledChange?.invoke(true)
        onDispose {
            onAmoledChange?.invoke(false)
        }
    }

    var remainingSeconds by remember { mutableIntStateOf(10) }

    val context = LocalContext.current
    val primaryGreen = Color(0xFF00FF66)
    val containerGreen = Color(0xFF081C0E)
    val motionEnabled = LocalMotionPolicy.current.loopsEnabled
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val lifecycleState by lifecycle.currentStateFlow.collectAsState()
    val resumed = lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    val loopsEnabled = resumed && motionEnabled

    // Micro-glitch aleatorio para distorsión CRT
    var glitchShiftX by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(loopsEnabled) {
        glitchShiftX = 0f
        if (!loopsEnabled) return@LaunchedEffect
        while (true) {
            delay(Random.nextLong(1800, 4200))
            glitchShiftX = if (Random.nextBoolean()) Random.nextFloat() * 7f - 3.5f else 0f
            delay(Random.nextLong(50, 130))
            glitchShiftX = 0f
        }
    }

    val terminalLines = remember { r30AntennaArchive(BuildConfig.VERSION_NAME) }
    var typedLines by remember { mutableStateOf<List<String>>(emptyList()) }
    var currentTypingLine by remember { mutableStateOf("") }
    var showCursor by remember { mutableStateOf(true) }
    val complete = typedLines.size == terminalLines.size
    val keySoundPool = remember {
        runCatching {
            SoundPool.Builder().setMaxStreams(1).setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
            ).build()
        }.getOrNull()
    }
    var keySoundReady by remember { mutableStateOf(false) }
    val keySoundId = remember(keySoundPool) {
        runCatching { keySoundPool?.load(context, com.ams.megascu.R.raw.antenna_keyclick, 1) ?: 0 }.getOrDefault(0)
    }
    DisposableEffect(keySoundPool, keySoundId) {
        keySoundPool?.setOnLoadCompleteListener { _, sampleId, status ->
            if (sampleId == keySoundId) keySoundReady = status == 0
        }
        onDispose {
            keySoundPool?.setOnLoadCompleteListener(null)
            keySoundPool?.release()
        }
    }

    // The screen can be read at once, or animated in bounded batches. Resources are
    // released on cancellation (exit, background, motion policy change or skip).
    LaunchedEffect(motionEnabled, resumed) {
        if (!motionEnabled) {
            typedLines = terminalLines
            currentTypingLine = ""
            return@LaunchedEffect
        }
        if (!resumed || complete) return@LaunchedEffect
        try {
            currentTypingLine = ""

            fun playKey() {
                if (keySoundReady) {
                    // One quiet, identical key sound; no pitch randomization or layered streams.
                    keySoundPool?.play(keySoundId, 0.075f, 0.075f, 1, 0, 1.0f)
                }
            }

            suspend fun typeHumanCommand(line: String) {
                val eligibleErrorPositions = line.indices.filter { line[it].isLetterOrDigit() }
                val errorAt = if (eligibleErrorPositions.isNotEmpty() && Random.nextFloat() < 0.38f) {
                    eligibleErrorPositions.filter { it >= 5 }.randomOrNull()
                } else null
                val delayedDiscovery = errorAt != null && Random.nextBoolean()
                val expected = errorAt?.let { line[it] }
                val wrong = expected?.let { original ->
                    if (original.isLetter()) {
                        val candidates = "abcdefghijklmnopqrstuvwxyz".filterNot { candidate ->
                            candidate == original.lowercaseChar()
                        }
                        val candidate = candidates.random()
                        if (original.isUpperCase()) candidate.uppercaseChar() else candidate
                    } else if (original == '-') '_' else original
                }

                var typed = ""
                var hesitation = Random.nextInt(5, 10)
                for (index in line.indices) {
                    val character = if (index == errorAt) wrong!! else line[index]
                    typed += character
                    currentTypingLine = typed
                    playKey()

                    if (index == errorAt && !delayedDiscovery) {
                        delay(Random.nextLong(180, 360))
                        typed = typed.dropLast(1)
                        currentTypingLine = typed
                        playKey()
                        delay(Random.nextLong(90, 150))
                        typed += line[index]
                        currentTypingLine = typed
                        playKey()
                    } else {
                        val characterDelay = when {
                            character in ".,:;!?…" -> Random.nextLong(145, 245)
                            character == ' ' -> Random.nextLong(65, 125)
                            else -> Random.nextLong(38, 88)
                        }
                        delay(characterDelay)
                    }

                    hesitation--
                    if (hesitation <= 0 && index < line.lastIndex) {
                        if (Random.nextFloat() < 0.62f) delay(Random.nextLong(170, 430))
                        hesitation = Random.nextInt(5, 11)
                    }
                }

                if (delayedDiscovery && errorAt != null) {
                    // The operator notices only after finishing the command, backs up,
                    // fixes the typo and re-enters the remaining suffix.
                    delay(Random.nextLong(520, 950))
                    val backspaces = line.length - errorAt
                    repeat(backspaces) {
                        typed = typed.dropLast(1)
                        currentTypingLine = typed
                        playKey()
                        delay(Random.nextLong(48, 86))
                    }
                    delay(Random.nextLong(120, 240))
                    for (index in errorAt until line.length) {
                        typed += line[index]
                        currentTypingLine = typed
                        playKey()
                        delay(if (line[index] == ' ') Random.nextLong(60, 100) else Random.nextLong(36, 72))
                    }
                }
            }

            suspend fun printSystemLine(line: String) {
                if (line.isEmpty()) {
                    currentTypingLine = ""
                    return
                }
                var rendered = 0
                while (rendered < line.length) {
                    val chunk = when {
                        line.startsWith("[BIOS]") || line.startsWith("[POST]") -> Random.nextInt(5, 10)
                        line.startsWith("[LOAD]") || line.startsWith("[I/O]") -> Random.nextInt(3, 7)
                        else -> Random.nextInt(2, 6)
                    }
                    rendered = (rendered + chunk).coerceAtMost(line.length)
                    currentTypingLine = line.take(rendered)
                    delay(when {
                        line.startsWith("[BIOS]") || line.startsWith("[POST]") -> Random.nextLong(18, 34)
                        else -> Random.nextLong(24, 48)
                    })
                }
            }

            for (i in typedLines.size until terminalLines.size) {
                val line = terminalLines[i]
                currentTypingLine = ""
                if (line.startsWith("C:\\")) {
                    typeHumanCommand(line)
                } else {
                    printSystemLine(line)
                }

                typedLines = typedLines + line
                currentTypingLine = ""
                val processPause = when {
                    line.startsWith("[BIOS]") || line.startsWith("[POST]") -> Random.nextLong(45, 110)
                    line.startsWith("[INIT]") || line.startsWith("[MODEM]") || line.startsWith("[SEC]") -> Random.nextLong(90, 190)
                    line.startsWith("[ANTENA]") -> Random.nextLong(220, 420)
                    line.startsWith("[LOAD]") -> Random.nextLong(180, 380)
                    line.startsWith("[PROCESS]") || line.startsWith("[I/O]") -> Random.nextLong(420, 850)
                    line.startsWith("[WARN") || line.startsWith("[ERR") || line.startsWith("[ALERT") -> Random.nextLong(900, 1400)
                    line.startsWith("[OK]") -> Random.nextLong(100, 220)
                    line.startsWith("C:\\") -> Random.nextLong(550, 900)
                    line.isBlank() -> Random.nextLong(100, 190)
                    else -> Random.nextLong(160, 330)
                }
                delay(processPause)
            }
        } finally {
            // SoundPool is released by DisposableEffect when the terminal closes.
        }
    }
    LaunchedEffect(complete, resumed, motionEnabled) {
        if (complete && resumed && motionEnabled) {
            while (remainingSeconds > 0) {
                delay(1000)
                remainingSeconds--
            }
        }
    }

    // Cursor parpadeante estilo DOS
    LaunchedEffect(loopsEnabled) {
        showCursor = true
        if (!loopsEnabled) return@LaunchedEffect
        while (true) {
            delay(320)
            showCursor = !showCursor
        }
    }

    // Animación de flicker CRT
    val crtFlickerAlpha by rememberLoopFloat(
        initialValue = 0.97f,
        targetValue = 1.0f,
        restValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(90, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "crtFlickerAlpha", enabled = resumed
    )

    // Contenedor Full-Screen Nativo dentro de la Activity
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 16.dp).navigationBarsPadding()
                .graphicsLayer {
                    alpha = crtFlickerAlpha
                    translationX = if (loopsEnabled) glitchShiftX else 0f
                }
        ) {
            // --- HEADER DE TERMINAL ---
            ContainerHeader(containerGreen = containerGreen, primaryGreen = primaryGreen)

            Spacer(modifier = Modifier.height(10.dp))

            // --- CUERPO DEL TEXTO (TERMINAL SCROLLABLE) ---
            val scrollState = rememberScrollState()
            LaunchedEffect(scrollState.maxValue) {
                scrollState.scrollTo(scrollState.maxValue)
            }
            Box(Modifier.fillMaxWidth().weight(1f)) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(scrollState)
                        .padding(horizontal = 4.dp, vertical = 24.dp)
                ) {
                    typedLines.forEach { line -> RenderTerminalLine(line = line, primaryGreen = primaryGreen) }
                    if (!complete && currentTypingLine.isNotEmpty()) {
                        RenderTerminalLine(line = currentTypingLine + if (showCursor) "█" else "", primaryGreen = primaryGreen)
                    } else if (complete && showCursor) {
                        Text("█", style = MaterialTheme.typography.bodySmall.copy(fontFamily = SpaceMono, fontSize = 13.sp), color = primaryGreen)
                    }
                }
                Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(28.dp)
                    .background(Brush.verticalGradient(listOf(Color.Black, Color.Transparent))))
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(34.dp)
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black))))
            }

            Spacer(modifier = Modifier.height(14.dp))

            // --- CAJA DE ESTADO Y TEMPORIZADOR ---
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = containerGreen,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, primaryGreen.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (complete) "ARCHIVO RESTAURADO · SIMULACIÓN" else "ESTADO: EJECUTANDO SCRIPT...",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = SpaceMono,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        ),
                        color = primaryGreen
                    )
                    if (complete && motionEnabled && remainingSeconds > 0) {
                        Text(
                            text = "${remainingSeconds}s",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = SpaceMono,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            ),
                            color = Color.White
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // --- BOTÓN CERRAR CON MARGEN SEGURO INFERIOR ELEVADO (+40dp) ---
            ExpressiveButton(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = primaryGreen,
                    contentColor = Color.Black
                ),
                shape = RoundedCornerShape(12.dp),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp)
            ) {
                Text(
                    text = "[ CERRAR TERMINAL ]",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = SpaceMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        letterSpacing = 1.sp
                    )
                )
            }
        }

        // --- POST-PROCESADO DE IMAGEN CRT (Scanlines + Edge Vignette + Glitch) ---
        CrtPostProcessingOverlay(
            primaryGreen = primaryGreen,
            glitchShiftX = glitchShiftX
        )
    }
}

/**
 * Superposición de monitor CRT con líneas de barrido horizontal, viñeta curva de cristal y glitch aleatorio.
 */
@Composable
private fun BoxScope.CrtPostProcessingOverlay(
    primaryGreen: Color,
    glitchShiftX: Float
) {
    Canvas(
        modifier = Modifier
            .matchParentSize()
            .clip(RoundedCornerShape(20.dp))
    ) {
        val w = size.width
        val h = size.height

        // 1. Horizontal Scanlines (Textura de líneas CRT)
        val lineSpacing = 3.dp.toPx()
        var y = 0f
        while (y < h) {
            drawLine(
                color = Color.Black.copy(alpha = 0.22f),
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.2f
            )
            y += lineSpacing
        }

        // 2. Viñeta de cristal curvo CRT (Oscurecimiento realista en los bordes de la pantalla)
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.Black.copy(alpha = 0.15f),
                    Color.Black.copy(alpha = 0.55f),
                    Color.Black.copy(alpha = 0.88f)
                ),
                center = Offset(w / 2f, h / 2f),
                radius = Math.max(w, h) * 0.62f
            )
        )

        // 3. Línea de interferencia / glitch aleatorio
        if (glitchShiftX != 0f) {
            val glitchY = (h * 0.4f) + (glitchShiftX * 12f)
            drawRect(
                color = primaryGreen.copy(alpha = 0.35f),
                topLeft = Offset(0f, glitchY),
                size = Size(w, 3.dp.toPx())
            )
            drawRect(
                color = Color(0xFF00E5FF).copy(alpha = 0.25f),
                topLeft = Offset(glitchShiftX * 4f, glitchY + 3.dp.toPx()),
                size = Size(w, 2.dp.toPx())
            )
        }
    }
}

@Composable
private fun ContainerHeader(
    containerGreen: Color,
    primaryGreen: Color
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = containerGreen,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "> MegasCU v${BuildConfig.VERSION_NAME} [KERNEL]",
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = SpaceMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                ),
                color = primaryGreen
            )
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(primaryGreen, shape = CircleShape)
            )
        }
    }
}

@Composable
private fun RenderTerminalLine(
    line: String,
    primaryGreen: Color
) {
    if (line.isEmpty()) {
        Spacer(modifier = Modifier.height(5.dp))
        return
    }

    val textColor = when {
        line.startsWith("C:\\") -> Color(0xFF00FFCC)
        line.startsWith("[SYS") -> Color(0xFF00FF99)
        line.startsWith("[CORE") -> Color(0xFF00FF88)
        line.startsWith("[KERNEL") -> Color(0xFF00FF99)
        line.startsWith("[PATCH") -> Color(0xFF33FFCC)
        line.startsWith("[DATA") -> Color(0xFF00FFCC)
        line.startsWith("[NET") -> Color(0xFF33FF99)
        line.startsWith("[ALERT") -> Color(0xFFFF5555)
        line.startsWith("[SEC") -> Color(0xFF66FF99)
        line.startsWith("[EXPLOIT") -> Color(0xFF00FFCC)
        line.startsWith("[OK]") -> Color(0xFF00FF66)
        line.startsWith("[WARN") -> Color(0xFFFFCC00)
        line.startsWith(">>>") -> Color(0xFF00FF66)
        else -> primaryGreen
    }

    val isHighlight = line.startsWith(">>>") || line.startsWith("Velocidad") || line.startsWith("¡Aprovecha")

    Text(
        text = line,
        style = MaterialTheme.typography.bodySmall.copy(
            fontFamily = SpaceMono,
            fontWeight = if (isHighlight) FontWeight.Bold else FontWeight.Medium,
            fontSize = if (isHighlight) 12.sp else 11.2.sp,
            lineHeight = 15.5.sp
        ),
        color = textColor,
        modifier = Modifier.padding(vertical = 0.7.dp)
    )
}
