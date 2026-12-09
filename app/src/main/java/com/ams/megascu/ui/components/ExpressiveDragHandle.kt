package com.ams.megascu.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Material 3 geometry with explicit vertical spacing; the sheet owns drag and dismiss actions. */
@Composable
fun ExpressiveDragHandle(
    modifier: Modifier = Modifier
) {
    val progress = LocalR21SheetProgress.current
    Surface(
        modifier = modifier.padding(top = 12.dp, bottom = 12.dp)
            .graphicsLayer { scaleX = 0.75f + 0.25f * progress().coerceIn(0f, 1f) }
            .semantics { contentDescription = "Jalador de la ventana inferior" },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        shape = MaterialTheme.shapes.extraLarge
    ) {
        Box(Modifier.size(width = 32.dp, height = 4.dp))
    }
}
