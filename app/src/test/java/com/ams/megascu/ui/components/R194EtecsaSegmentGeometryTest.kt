package com.ams.megascu.ui.components

import org.junit.Assert.*
import org.junit.Test

class R194EtecsaSegmentGeometryTest {
    @Test fun minimumHeightAndGapAreUniform() {
        val g = r194SegmentGeometry(72, 3, listOf(60, 64, 48))
        assertEquals(72, g.height)
        assertEquals(222, g.totalHeight)
        assertEquals(listOf(0, 75, 150), (0..2).map(g::top))
        assertEquals(162, g.contentTop(2, 48))
    }

    @Test fun longestContentExpandsEverySegment() {
        val g = r194SegmentGeometry(72, 3, listOf(94, 68, 48))
        assertEquals(94, g.height)
        assertEquals(288, g.totalHeight)
        assertEquals(97 + 13, g.contentTop(1, 68))
        assertEquals(194 + 23, g.contentTop(2, 48))
    }

    @Test fun equalHeightAdaptsToNarrowAndLargeText() {
        val heights = listOf(139, 157, 103)
        val g = r194SegmentGeometry(72, 3, heights)
        assertEquals(157, g.height)
        heights.forEachIndexed { i, h ->
            val y = g.contentTop(i, h)
            assertTrue(y >= g.top(i))
            assertTrue(y + h <= g.top(i) + g.height)
        }
    }

    @Test fun existingStackingThresholdIsPreserved() {
        assertTrue(r194StackActions(259.9f, 1f))
        assertFalse(r194StackActions(260f, 1f))
        assertFalse(r194StackActions(300f, 1.3f))
        assertTrue(r194StackActions(300f, 1.31f))
    }
}
