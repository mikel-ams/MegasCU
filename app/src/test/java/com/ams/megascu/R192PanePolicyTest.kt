package com.ams.megascu

import com.ams.megascu.ui.components.R192PanePolicy
import com.ams.megascu.ui.components.R192PanePolicy.Axis
import com.ams.megascu.ui.components.R192PanePolicy.Fold
import com.ams.megascu.ui.components.R192PanePolicy.Plan
import org.junit.Assert.*
import org.junit.Test

class R192PanePolicyTest {
    private fun plan(w: Int, h: Int, fold: Fold? = null) = R192PanePolicy.plan(w, h, fold, 240, 180, 720, 16)
    @Test fun compactAndVirtualWide() {
        assertNull(plan(360, 800))
        assertNull(plan(719, 800))
        assertEquals(Plan(Axis.X, 352, 16, 352, true), plan(720, 800))
        assertEquals(Plan(Axis.X, 392, 16, 393, true), plan(801, 800))
    }
    @Test fun physicalFoldOverridesVirtualWidth() {
        assertEquals(Plan(Axis.X, 280, 20, 300, true), plan(600, 800, Fold(Axis.X, 280, 300)))
        assertEquals(Plan(Axis.X, 300, 0, 300, true), plan(600, 800, Fold(Axis.X, 300, 300)))
        assertEquals(Plan(Axis.Y, 380, 40, 380, true), plan(400, 800, Fold(Axis.Y, 380, 420)))
    }
    @Test fun guidedHomeUsesCompactWithoutCoveringPhysicalHinge() {
        fun guided(w: Int, h: Int, fold: Fold? = null) =
            R192PanePolicy.plan(w, h, fold, 240, 180, 720, 16, allowSplit = false)
        assertNull(guided(900, 800))
        assertEquals(Plan(Axis.X, 280, 20, 300, false), guided(600, 800, Fold(Axis.X, 280, 300)))
        assertEquals(Plan(Axis.X, 300, 0, 300, false), guided(600, 800, Fold(Axis.X, 300, 300)))
        assertEquals(Plan(Axis.Y, 380, 40, 380, false), guided(400, 800, Fold(Axis.Y, 380, 420)))
        assertNull(guided(360, 800))
    }
    @Test fun insufficientSpaceAndOutOfBounds() {
        assertEquals(Plan(Axis.X, 100, 20, 480, false), plan(600, 800, Fold(Axis.X, 100, 120)))
        assertEquals(Plan(Axis.X, 0, 25, 575, false), plan(600, 800, Fold(Axis.X, -10, 25)))
        assertEquals(Plan(Axis.Y, 500, 20, 80, false), plan(400, 600, Fold(Axis.Y, 500, 520)))
        assertNull(plan(360, 800, Fold(Axis.X, 400, 420)))
        assertNull(plan(0, 800))
    }
}
