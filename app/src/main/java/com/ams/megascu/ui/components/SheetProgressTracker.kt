@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.ams.megascu.ui.components

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun SheetProgressTracker(
    sheetState: androidx.compose.material3.SheetState,
    geometry: R21SheetGeometry,
    onProgress: (Float) -> Unit
) {
    val reportProgress by rememberUpdatedState(onProgress)
    LaunchedEffect(sheetState, geometry) {
        snapshotFlow {
            val offset = runCatching { sheetState.requireOffset() }.getOrNull()
            val anchors = geometry.anchors()
            if (offset == null || anchors == null) 0f
            else R21MotionPolicy.sheetFraction(offset, anchors.first, anchors.second)
        }.collect { reportProgress(it) }
    }
    // Do not reset the registry here: the host retains an exit fade if a sheet
    // was removed programmatically before reaching its hidden anchor.
}
