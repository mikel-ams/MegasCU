package com.ams.megascu.ui.components

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

internal val r17SheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

/** Shared expanded height for purchases, guide and compact donations. */
internal fun Modifier.r17FullSheetHeight(): Modifier =
    statusBarsPadding().padding(top = 40.dp).fillMaxHeight()
