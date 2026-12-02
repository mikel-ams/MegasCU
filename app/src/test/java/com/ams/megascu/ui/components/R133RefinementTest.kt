package com.ams.megascu.ui.components

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class R133RefinementTest {
    @Test
    fun pinVariantA_keepsEarlierSlotsAndUsesFreshShapeOnRefill() {
        val state = R133PinShapeState()
        state.update(1)
        val first = state.lobes(0)
        state.update(2)
        val second = state.lobes(1)
        assertEquals(first, state.lobes(0))
        assertNotEquals(first, second)
        state.update(1)
        assertEquals(first, state.lobes(0))
        state.update(2)
        assertEquals(first, state.lobes(0))
        assertNotEquals(second, state.lobes(1))
        assertNotEquals(first, state.lobes(1))
        val refill = state.lobes(1)
        repeat(10) { state.update(2) }
        assertEquals(refill, state.lobes(1))
    }

    @Test
    fun pinVariantA_maintainsDistinctOccupiedSlotsAndNeverExhaustsPool() {
        val state = R133PinShapeState()
        repeat(100) {
            state.update(4)
            val active = (0 until 4).map(state::lobes)
            assertEquals(4, active.toSet().size)
            assertTrue(active.all { it in 3..10 })
            state.update(3)
            state.update(4)
            assertNotEquals(active[3], state.lobes(3))
            assertEquals(active.take(3), (0 until 3).map(state::lobes))
            state.update(0)
        }
    }

    @Test
    fun signatureLight_derivesOpaqueTonalRoles() {
        val colors = lightColorScheme(surface = Color.White, background = Color(0xFFF0EBFF), primaryContainer = Color(0xFFBFA3FF))
        assertEquals(lerp(colors.surface, colors.background, 0.55f), colors.r133Page)
        assertEquals(lerp(colors.r133Page, colors.primaryContainer, 0.16f), colors.r133Card)
        assertEquals(lerp(colors.r133Page, colors.primaryContainer, 0.27f), colors.r133Raised)
        assertEquals(1f, colors.r133Card.alpha, 0.001f)
    }

    @Test
    fun amoled_keepsBlackPageAndDistinguishableTonalCards() {
        val colors = darkColorScheme(background = Color.Black, surface = Color.Black,
            primaryContainer = Color(0xFF23006B))
        assertEquals(Color.Black, colors.r133Page)
        assertNotEquals(colors.r133Page, colors.r133Card)
        assertNotEquals(colors.r133Card, colors.r133Raised)
        assertEquals(1f, colors.r133Card.alpha, 0.001f)
    }

    @Test
    fun dynamicPalette_doesNotForceVioletHex() {
        val colors = lightColorScheme(surface = Color.White, primaryContainer = Color(0xFFA8E3AC))
        assertNotEquals(Color(0xFFF1E8FF), colors.r133Card)
        assertNotEquals(colors.r133Page, colors.r133Card)
    }
}
