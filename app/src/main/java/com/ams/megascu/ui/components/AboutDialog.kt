package com.ams.megascu.ui.components

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.ui.window.DialogProperties
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import compose.icons.FontAwesomeIcons
import compose.icons.fontawesomeicons.Brands
import compose.icons.fontawesomeicons.brands.Facebook
import compose.icons.fontawesomeicons.brands.Github
import compose.icons.fontawesomeicons.brands.Instagram
import compose.icons.fontawesomeicons.brands.Telegram
import compose.icons.fontawesomeicons.brands.Whatsapp
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.PathParser
import com.ams.megascu.BuildConfig
import com.ams.megascu.R
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.blur
import androidx.compose.material.icons.rounded.BugReport
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AnimatedAboutLogo(playAnimation: Boolean, isSuperSaiyan: Boolean = false, staticEntry: Boolean = false) {
    val shieldScale = remember { Animatable(if (staticEntry) 1f else 0f) }
    val bar1Alpha = remember { Animatable(if (staticEntry) 1f else 0f) }
    val bar2Alpha = remember { Animatable(if (staticEntry) 1f else 0f) }
    val bar3Alpha = remember { Animatable(if (staticEntry) 1f else 0f) }
    val bar4Alpha = remember { Animatable(if (staticEntry) 1f else 0f) }

    val auraScale by rememberLoopFloat(
        initialValue = 1.0f,
        targetValue = 1.35f,
        restValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "auraScale",
        enabled = isSuperSaiyan
    )
    val auraAlpha by rememberLoopFloat(
        initialValue = 0.5f,
        targetValue = 0.95f,
        restValue = 0.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "auraAlpha",
        enabled = isSuperSaiyan
    )

    val reduceMotion = LocalMotionPolicy.current.reduceMotion
    LaunchedEffect(playAnimation, reduceMotion, staticEntry) {
        if (reduceMotion || staticEntry) {
            shieldScale.snapTo(1f)
            bar1Alpha.snapTo(1f)
            bar2Alpha.snapTo(1f)
            bar3Alpha.snapTo(1f)
            bar4Alpha.snapTo(1f)
        } else if (playAnimation) {
            shieldScale.snapTo(0f)
            bar1Alpha.snapTo(0f)
            bar2Alpha.snapTo(0f)
            bar3Alpha.snapTo(0f)
            bar4Alpha.snapTo(0f)

            // 1. Escudo aparece con rebote acelerado
            shieldScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessHigh
                )
            )

            // 2. Barras de señal se activan con animación ágil
            val spec = tween<Float>(durationMillis = 30, easing = LinearEasing)
            bar1Alpha.animateTo(1f, animationSpec = spec)
            bar2Alpha.animateTo(1f, animationSpec = spec)
            bar3Alpha.animateTo(1f, animationSpec = spec)
            bar4Alpha.animateTo(1f, animationSpec = spec)
        }
    }

    val shieldPath = remember { PathParser.createPathFromPathData("M12,3.5 L5,6.2 V12 C5,16.5 8.1,20.2 12,21.5 C15.9,20.2 19,16.5 19,12 V6.2 L12,3.5 Z") }
    val bar1Path = remember { PathParser.createPathFromPathData("M 8.25,15.5 V 13.5") }
    val bar2Path = remember { PathParser.createPathFromPathData("M 10.75,15.5 V 11.5") }
    val bar3Path = remember { PathParser.createPathFromPathData("M 13.25,15.5 V 9.5") }
    val bar4Path = remember { PathParser.createPathFromPathData("M 15.75,15.5 V 7.5") }

    val logoColor = Color.White

    Box(contentAlignment = Alignment.Center) {
        if (isSuperSaiyan) {
            // Aura Dorada Radiante
            Box(
                modifier = Modifier
                    .size(110.dp)
                    .graphicsLayer {
                        scaleX = auraScale
                        scaleY = auraScale
                        alpha = auraAlpha
                    }
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFFFFD700),
                                Color(0xFFFF9900),
                                Color(0xFFFF4500),
                                Color.Transparent
                            )
                        ),
                        shape = CircleShape
                    )
            )
        }

        Surface(
            shape = CircleShape,
            color = if (isSuperSaiyan) Color(0xFF1E1600) else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(90.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (isSuperSaiyan) {
                    // Renderizado 8-Bit Retro Pixel Art
                    Canvas(modifier = Modifier.size(72.dp)) {
                        val gridSize = 16f
                        val px = size.width / gridSize
                        val goldColor = Color(0xFFFFD700)
                        val cyanAccent = Color(0xFF00E5FF)
                        val darkShieldBg = Color(0xFF0D1B2A)
                        val barColor = Color(0xFFFFFFFF)

                        fun drawPixel(x: Int, y: Int, color: Color) {
                            drawRect(
                                color = color,
                                topLeft = Offset(x * px, y * px),
                                size = androidx.compose.ui.geometry.Size(px, px)
                            )
                        }

                        // 8-bit Shield Outer Border (Gold)
                        val shieldBorderPixels = listOf(
                            3 to 2, 4 to 2, 5 to 2, 6 to 2, 7 to 2, 8 to 2, 9 to 2, 10 to 2, 11 to 2, 12 to 2,
                            2 to 3, 13 to 3,
                            2 to 4, 13 to 4,
                            2 to 5, 13 to 5,
                            2 to 6, 13 to 6,
                            2 to 7, 13 to 7,
                            2 to 8, 13 to 8,
                            2 to 9, 13 to 9,
                            3 to 10, 12 to 10,
                            4 to 11, 11 to 11,
                            5 to 12, 10 to 12,
                            6 to 13, 9 to 13,
                            7 to 14, 8 to 14
                        )
                        shieldBorderPixels.forEach { (x, y) -> drawPixel(x, y, goldColor) }

                        // Inner Cyan Accent Line
                        val innerBorder = listOf(
                            3 to 3, 4 to 3, 5 to 3, 6 to 3, 7 to 3, 8 to 3, 9 to 3, 10 to 3, 11 to 3, 12 to 3,
                            3 to 4, 12 to 4, 3 to 5, 12 to 5, 3 to 6, 12 to 6, 3 to 7, 12 to 7, 3 to 8, 12 to 8, 3 to 9, 12 to 9,
                            4 to 10, 11 to 10, 5 to 11, 10 to 11, 6 to 12, 9 to 12, 7 to 13, 8 to 13
                        )
                        innerBorder.forEach { (x, y) -> drawPixel(x, y, cyanAccent) }

                        // 8-bit Shield Fill (Dark Shield Interior)
                        for (y in 4..12) {
                            for (x in 4..11) {
                                if ((x to y) !in shieldBorderPixels && (x to y) !in innerBorder) {
                                    drawPixel(x, y, darkShieldBg)
                                }
                            }
                        }

                        // 8-Bit 4 Cellular Signal Coverage Bars
                        val fourSignalBars = listOf(
                            4 to listOf(9, 10),              // Bar 1 (shortest - height 2)
                            6 to listOf(8, 9, 10),           // Bar 2 (height 3)
                            8 to listOf(7, 8, 9, 10),        // Bar 3 (height 4)
                            10 to listOf(6, 7, 8, 9, 10)     // Bar 4 (tallest - height 5)
                        )
                        fourSignalBars.forEach { (col, rows) ->
                            rows.forEach { row ->
                                drawPixel(col, row, barColor)
                            }
                        }
                    }
                } else {
                    Canvas(modifier = Modifier.size(72.dp)) {
                        val scaleFactor = size.width / 24f
                        withTransform({
                            scale(scaleFactor, scaleFactor, pivot = Offset.Zero)
                        }) {
                            // Escudo animado blanco
                            withTransform({
                                scale(shieldScale.value, shieldScale.value, pivot = Offset(12f, 12f))
                            }) {
                                drawPath(
                                    path = shieldPath.asComposePath(),
                                    color = logoColor,
                                    style = Stroke(width = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }

                            // Barras animadas blancas
                            drawPath(
                                path = bar1Path.asComposePath(),
                                color = logoColor.copy(alpha = bar1Alpha.value),
                                style = Stroke(width = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                            drawPath(
                                path = bar2Path.asComposePath(),
                                color = logoColor.copy(alpha = bar2Alpha.value),
                                style = Stroke(width = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                            drawPath(
                                path = bar3Path.asComposePath(),
                                color = logoColor.copy(alpha = bar3Alpha.value),
                                style = Stroke(width = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                            drawPath(
                                path = bar4Path.asComposePath(),
                                color = logoColor.copy(alpha = bar4Alpha.value),
                                style = Stroke(width = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                            )
                        }
                    }
                }
            }
        }
    }
}
