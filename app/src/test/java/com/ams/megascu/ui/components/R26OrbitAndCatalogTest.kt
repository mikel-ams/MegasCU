package com.ams.megascu.ui.components

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.hypot

class R26OrbitAndCatalogTest {
    @Test fun circleCoversAllCorners() {
        for (x in listOf(0f, 20f, 100f)) for (y in listOf(0f, 50f, 200f)) {
            val radius = r26MaxRadius(x, y, 100f, 200f)
            for (cx in listOf(0f, 100f)) for (cy in listOf(0f, 200f))
                assertTrue(radius + .001f >= hypot(cx - x, cy - y))
        }
    }
    @Test fun circleAndLogoEndpoints() {
        assertEquals(0f, r26OrbitAlpha(0f), .0001f)
        assertEquals(1f, r26OrbitAlpha(.3f), .0001f)
        assertEquals(1f, r26OrbitAlpha(1f), .0001f)
        assertEquals(.48f, r26LogoScale(0f), .0001f)
        assertEquals(1f, r26LogoScale(1f), .0001f)
    }
    @Test fun amsInstallationAndStableVersions() {
        assertEquals("Disponible · v1.2.0", amsInstalledLabel(AmsInstalled(false), "1.2.0", false, false))
        assertEquals("Instalada · v1.2.0", amsInstalledLabel(AmsInstalled(true, "1.2.0"), "1.2.0", false, false))
        assertEquals("Actualización disponible · v1.2.0", amsInstalledLabel(AmsInstalled(true, "1.1.9"), "1.2.0", false, false))
        assertEquals("Actualización disponible · v1.2.0", amsInstalledLabel(AmsInstalled(true, "1.2.0-beta.1"), "1.2.0", false, false))
        assertEquals("Instalación sin confirmar", amsInstalledLabel(AmsInstalled(null), "1.2.0", false, false))
    }
}
