@file:OptIn(androidx.compose.animation.ExperimentalSharedTransitionApi::class)

package com.ams.megascu.ui.components

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier

internal const val StartupTravelMs = 350
internal val LocalStartupSharedScope = compositionLocalOf<SharedTransitionScope?> { null }
internal val LocalStartupSplashVisible = compositionLocalOf { false }

/** Shared bounds cross-fade the different splash/title styles while their bounds travel. */
@Composable
internal fun Modifier.startupSharedBounds(key: String, visibility: AnimatedVisibilityScope): Modifier {
    val scope = LocalStartupSharedScope.current ?: return this
    return with(scope) {
        this@startupSharedBounds.sharedBounds(rememberSharedContentState(key), animatedVisibilityScope = visibility,
            boundsTransform = { _, _ -> androidx.compose.animation.core.tween(StartupTravelMs) }
        )
    }
}

@Composable
internal fun Modifier.r28CategoryBounds(scope: SharedTransitionScope, key: String, visibility: AnimatedVisibilityScope): Modifier {
    if (!LocalMotionPolicy.current.loopsEnabled) return this
    return with(scope) {
        this@r28CategoryBounds.sharedBounds(rememberSharedContentState("settings-$key"), animatedVisibilityScope = visibility,
            boundsTransform = { _, _ -> androidx.compose.animation.core.tween(StartupTravelMs) }
        )
    }
}
