package com.ams.megascu.etecsa

import org.junit.Assert.*
import org.junit.Test
import java.time.ZonedDateTime

class EtecsaCatalogTest {
    @Test fun exactPackageIdsAndNoUnverifiedPins() {
        assertEquals("cu.etecsa.cubacel.tr.tm", EtecsaCatalog.transfer.packageName)
        assertEquals("com.ServiciosEnLinea.beta", EtecsaCatalog.services.packageName)
        assertTrue(EtecsaCatalog.apps.all { it.trustedSigners.isEmpty() })
    }
    @Test fun comparesNumericSegments() {
        assertEquals(-1, compareEtecsaVersions("v1.260901", "1.261111"))
        assertEquals(0, compareEtecsaVersions("v2.26.1911", "2.26.1911"))
        assertEquals(1, compareEtecsaVersions("1.261201", "1.261111"))
        assertEquals(-1, compareEtecsaVersions("2.26.1809", "2.26.1911"))
        assertNull(compareEtecsaVersions("beta", "2.26.1911"))
    }
    @Test fun onlyOfficialHttpsPaths() {
        assertTrue(trustedEtecsaUrl(EtecsaCatalog.transfer.seed.apk, true))
        assertFalse(trustedEtecsaUrl("http://www.etecsa.cu/sites/default/files/aplicaciones/a.apk", true))
        assertFalse(trustedEtecsaUrl("https://www.etecsa.cu.evil.org/sites/default/files/aplicaciones/a.apk", true))
        assertFalse(trustedEtecsaUrl("https://user@www.etecsa.cu/sites/default/files/aplicaciones/a.apk", true))
        assertFalse(trustedEtecsaUrl("https://www.etecsa.cu:444/sites/default/files/aplicaciones/a.apk", true))
        assertFalse(trustedEtecsaUrl("https://www.etecsa.cu/sites/default/files/aplicaciones/%2e%2e/a.apk", true))
    }
    @Test fun redirectsKeepTheSameOfficialResource() {
        val transfer = EtecsaCatalog.transfer
        assertTrue(sameEtecsaResource(transfer.source, transfer.source.replace("www.", "") + "/", false))
        assertFalse(sameEtecsaResource(transfer.source, EtecsaCatalog.services.source, false))
        assertTrue(sameEtecsaResource(transfer.seed.apk, transfer.seed.apk.replace("www.", ""), true))
        assertFalse(sameEtecsaResource(transfer.seed.apk, EtecsaCatalog.services.seed.apk, true))
    }
    @Test fun parsesScopedMetadataAndRejectsAmbiguity() {
        for (app in EtecsaCatalog.apps) {
            val label = if (app.id == "transfer") "Transfermovil" else "Versión"
            val text = "AUTOR\nETECSA\nVERSIÓN\n$label v${app.seed.version}\nÚLTIMA ACTUALIZACIÓN\nNoviembre 25, 2026\nTAMAÑO:\n${app.seed.size}\nDESCARGAR\nDescripción\nActualización: Noviembre 27, 2026"
            val link = EtecsaLink(text.indexOf("DESCARGAR"), "DESCARGAR", app.seed.apk)
            assertEquals(app.seed, parseEtecsaRelease(text, listOf(link), app))
            assertNull(parseEtecsaRelease(text, emptyList(), app))
            assertNull(parseEtecsaRelease(text, listOf(link.copy(href = "https://example.com/a.apk")), app))
            assertNull(parseEtecsaRelease(text + text, listOf(link), app))
            assertNull(parseEtecsaRelease(text.substringBefore("Descripción"), listOf(link), app))
            assertNull(parseEtecsaRelease(text.replace("Noviembre 25", "Noviembre 31"), listOf(link), app))
        }
    }
    @Test fun dailyUsesLocalWallClock() {
        val now = ZonedDateTime.parse("2026-12-02T18:30:00-05:00[America/Havana]")
        assertEquals(19, nextEtecsaDaily(now, null).hour)
        assertEquals(now.toLocalDate(), nextEtecsaDaily(now, null).toLocalDate())
        assertEquals(now.toLocalDate().plusDays(1), nextEtecsaDaily(now, "2026-12-02").toLocalDate())
        assertEquals(now.toLocalDate(), nextEtecsaDaily(now.plusHours(3), null).toLocalDate())
    }
}
