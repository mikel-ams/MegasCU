package com.ams.megascu.ui.components

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.hypot

class R30WelcomeMotionTest {
    @Test fun revealBeginsAtCookieAndCoversEveryCorner() {
        val viewport = Size(360f, 780f)
        for (origin in listOf(Rect(142f, 120f, 218f, 196f), Rect(8f, 650f, 84f, 726f))) {
            assertEquals(76f, R30WelcomeMotion.revealDiameter(origin, viewport, 0f), .01f)
            val finish = R30WelcomeMotion.revealDiameter(origin, viewport, 1f)
            val far = hypot(maxOf(origin.center.x, viewport.width - origin.center.x),
                maxOf(origin.center.y, viewport.height - origin.center.y))
            assertTrue(finish / 2f > far)
            var previous = 0f
            for (i in -5..105) {
                val current = R30WelcomeMotion.revealDiameter(origin, viewport, i / 100f)
                assertTrue(current >= previous)
                previous = current
            }
            assertEquals(finish, previous, .01f)
        }
    }

    @Test fun historyIsChronologicalAndCorrectionsPreserveOriginalLines() {
        val lines = r30AntennaArchive("0.11.2")
        val years = lines.mapNotNull { Regex("""^\[[A-Z]+_(\d{4})]""").find(it)?.groupValues?.get(1)?.toInt() }
        assertTrue(years.size >= 17)
        assertEquals(years.sorted(), years)
        assertTrue(lines.any { it.startsWith("[NET_2000] GSM") })
        assertTrue(lines.any { it.startsWith("[SYS_2003] UNIFIED") })
        assertTrue(lines.any { it.startsWith("[SYS_2015] TRANSFER") })
        assertTrue(lines.last().startsWith("[SIM]"))
        val typos = lines.mapNotNull { line -> r30AntennaTypo(line)?.let { line to it } }
        assertEquals(3, typos.size)
        typos.forEach { (line, typo) ->
            val (prefix, mistake) = typo
            assertTrue(line.startsWith(prefix))
            assertTrue(mistake.isNotEmpty())
            assertEquals(line, prefix + line.drop(prefix.length))
        }
    }
}