package com.ams.megascu.ui.components

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.hypot

internal object R30WelcomeMotion {
    const val RevealDurationMs = 700

    /** The smallest visible axis defines the initial diameter. Grow beyond every corner. */
    fun revealDiameter(origin: Rect, viewport: Size, progress: Float): Float {
        val x = maxOf(origin.center.x, viewport.width - origin.center.x)
        val y = maxOf(origin.center.y, viewport.height - origin.center.y)
        val start = minOf(origin.width, origin.height).coerceAtLeast(1f)
        // The cookie is not a circle: allow room for the rounded recesses.
        val end = maxOf(start, 3f * hypot(x, y))
        return start + (end - start) * progress.coerceIn(0f, 1f)
    }
}

/** A single native shape clips the incoming live screen, then is removed when settled. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
internal class R30WelcomeRevealShape(private val origin: Rect, private val progress: Float) : Shape {
    private companion object {
        val cookie = MaterialShapes.Cookie9Sided.toShape()
    }

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        if (progress >= 1f) return Outline.Rectangle(Rect(Offset.Zero, size))
        val diameter = R30WelcomeMotion.revealDiameter(origin, size, progress)
        val local = cookie.createOutline(Size(diameter, diameter), layoutDirection, density)
        val offset = origin.center - Offset(diameter / 2f, diameter / 2f)
        val path = Path()
        when (local) {
            is Outline.Generic -> path.addPath(local.path, offset)
            is Outline.Rectangle -> path.addRect(local.rect.translate(offset))
            is Outline.Rounded -> {
                val rounded = Path().apply { addRoundRect(local.roundRect) }
                path.addPath(rounded, offset)
            }
        }
        return Outline.Generic(path)
    }
}
