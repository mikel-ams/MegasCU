package com.ams.megascu.ui.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.core.InfiniteRepeatableSpec
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.ams.megascu.utils.DeviceUtils

/**
 * Motion preferences resolved from the system. It never enables more motion than the system
 * allows: it only removes motion when the user or the battery saver asks for less.
 */
@Immutable
internal data class MotionPolicy(
    /** System animation scale is 0 (Developer options or "Remove animations"). */
    val reduceMotion: Boolean = false,
    /** Battery saver is on. */
    val powerSaver: Boolean = false
) {
    /** Infinite or decorative loops stop when motion is reduced or battery saver is on. */
    val loopsEnabled: Boolean get() = !reduceMotion && !powerSaver
}

internal val LocalMotionPolicy = compositionLocalOf { MotionPolicy() }

private fun readMotionPolicy(context: Context): MotionPolicy {
    val scale = runCatching {
        Settings.Global.getFloat(
            context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f
        )
    }.getOrDefault(0f)
    return MotionPolicy(
        reduceMotion = !scale.isFinite() || scale <= 0f,
        powerSaver = runCatching { DeviceUtils.isPowerSaveMode(context) }.getOrDefault(true)
    )
}

/** Observes the animation scale and the battery saver. Provide it once, at the theme root. */
@Composable
internal fun rememberMotionPolicy(): MotionPolicy {
    val appContext = LocalContext.current.applicationContext
    var policy by remember(appContext) { mutableStateOf(readMotionPolicy(appContext)) }
    DisposableEffect(appContext) {
        var observerRegistered = false
        var receiverRegistered = false
        fun refresh() {
            val current = readMotionPolicy(appContext)
            policy = current.copy(
                reduceMotion = current.reduceMotion || !observerRegistered,
                powerSaver = current.powerSaver || !receiverRegistered
            )
        }
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                refresh()
            }
        }
        observerRegistered = runCatching {
            appContext.contentResolver.registerContentObserver(
                Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer
            )
        }.isSuccess
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == PowerManager.ACTION_POWER_SAVE_MODE_CHANGED) {
                    refresh()
                }
            }
        }
        receiverRegistered = runCatching {
            ContextCompat.registerReceiver(
                appContext, receiver,
                IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }.isSuccess
        // Close the gap between the initial read and registration.
        refresh()
        onDispose {
            if (receiverRegistered) appContext.unregisterReceiver(receiver)
            if (observerRegistered) appContext.contentResolver.unregisterContentObserver(observer)
        }
    }
    return policy
}

/**
 * Infinite float animation that stays at [restValue], without running any transition,
 * when the motion policy disables loops or the effect is not visible. Read the returned
 * State inside a draw, layout or graphicsLayer lambda to avoid frame-by-frame recomposition.
 */
@Composable
internal fun rememberLoopFloat(
    initialValue: Float,
    targetValue: Float,
    restValue: Float,
    animationSpec: InfiniteRepeatableSpec<Float>,
    label: String,
    enabled: Boolean = true
): State<Float> =
    if (enabled && LocalMotionPolicy.current.loopsEnabled) {
        rememberInfiniteTransition(label = label).animateFloat(
            initialValue = initialValue,
            targetValue = targetValue,
            animationSpec = animationSpec,
            label = label
        )
    } else {
        remember(restValue) { mutableStateOf(restValue) }
    }
