package com.ams.megascu.etecsa

import org.junit.Assert.*
import org.junit.Test

class R193EtecsaPresentationTest {
    private val now = 2_000_000L
    private val app = EtecsaCatalog.services
    private fun row(version: String? = app.seed.version, success: Long = now,
        error: String? = null, known: Boolean = true, present: Boolean = true): EtecsaRow =
        EtecsaRow(app, EtecsaCache(app.seed, success = success, error = error),
            EtecsaInstalled(known, version, present = present), alerts = true)

    @Test fun neutralLabelsDoNotClaimFreshness() {
        assertEquals("Versión de referencia", r193ServicesStatus(null, now))
        assertEquals("Versión de referencia", r193ServicesStatus(row(success = 0), now))
        assertEquals("Versión de referencia", r193ServicesStatus(row(success = 0, error = "offline"), now))
        assertEquals("Última versión guardada", r193ServicesStatus(row(error = "offline"), now))
        assertEquals("Última versión guardada", r193ServicesStatus(row(success = now - R18_ETECSA_NOTICE_FRESH_MS - 1), now))
        assertEquals("Última versión guardada", r193ServicesStatus(row(success = now + 1), now))
        assertEquals("Estado de instalación desconocido", r193ServicesStatus(row(known = false), now))
        assertEquals("No instalada", r193ServicesStatus(row(version = null, present = false), now))
    }

    @Test fun confirmedResultsKeepTheirMeaningAndUpdateGate() {
        assertEquals("Actualizada", r193ServicesStatus(row(), now))
        assertEquals("Actualizada", r193ServicesStatus(row(success = now - R18_ETECSA_NOTICE_FRESH_MS), now))
        assertEquals("Instalada más reciente", r193ServicesStatus(row(version = "99.1"), now))
        assertEquals("Versión no comparable", r193ServicesStatus(row(version = "unknown"), now))
        val older = row(version = "1.1")
        assertEquals("Actualización disponible", r193ServicesStatus(older, now))
        assertTrue(older.r18FreshUpdate(now))
        assertFalse(older.copy(cache = older.cache.copy(error = "offline")).r18FreshUpdate(now))
        assertFalse(older.copy(cache = older.cache.copy(success = 0)).r18FreshUpdate(now))
        assertFalse(older.r18FreshUpdate(now + R18_ETECSA_NOTICE_FRESH_MS + 1))
    }
}
