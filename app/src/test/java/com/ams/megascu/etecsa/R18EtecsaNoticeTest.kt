package com.ams.megascu.etecsa

import org.junit.Assert.*
import org.junit.Test

class R18EtecsaNoticeTest {
    private val now = 2_000_000L
    private val transfer = EtecsaCatalog.transfer
    private val services = EtecsaCatalog.services
    private fun row(app: EtecsaApp = transfer, installed: String? = "1.1", success: Long = now,
        error: String? = null, known: Boolean = true, present: Boolean = true, alerts: Boolean = true): EtecsaRow =
        EtecsaRow(app, EtecsaCache(app.seed, success = success, error = error),
            EtecsaInstalled(known, installed, present = present), alerts)

    @Test fun chipRequiresConfirmedInstalledOlderVersion() {
        assertTrue(row().r18HasUpdate)
        assertFalse(row(installed = transfer.seed.version).r18HasUpdate)
        assertFalse(row(installed = "99.1").r18HasUpdate)
        assertFalse(row(installed = "unknown").r18HasUpdate)
        assertFalse(row(known = false).r18HasUpdate)
        assertFalse(row(present = false).r18HasUpdate)
        assertFalse(row(success = 0).r18HasUpdate)
        assertFalse(row(error = "offline").r18HasUpdate)
    }

    @Test fun modalHonorsOptInFreshnessAndReceipt() {
        assertTrue(r18ShouldPresent(row(), null, now))
        assertTrue(r18ShouldPresent(row(success = now - R18_ETECSA_NOTICE_FRESH_MS), null, now))
        assertFalse(r18ShouldPresent(row(success = now - R18_ETECSA_NOTICE_FRESH_MS - 1), null, now))
        assertFalse(r18ShouldPresent(row(success = now + 1), null, now))
        assertFalse(r18ShouldPresent(row(alerts = false), null, now))
        assertTrue(row(alerts = false).r18HasUpdate)
        assertFalse(r18ShouldPresent(row(), transfer.seed.version, now))
        assertFalse(r18ShouldPresent(row(), "v${transfer.seed.version}", now))
        assertFalse(r18ShouldPresent(row(), "99.1", now))
        assertTrue(r18ShouldPresent(row(), "1.1", now))
    }

    @Test fun twoUpdatesAreOfferedSequentiallyAndIndependently() {
        val rows = listOf(row(), row(app = services))
        val seen = mutableMapOf<String, String>()
        assertEquals(transfer.id, r18NextEtecsaNotice(rows, seen::get, now)?.app?.id)
        seen[transfer.id] = transfer.seed.version
        assertEquals(services.id, r18NextEtecsaNotice(rows, seen::get, now)?.app?.id)
        seen[services.id] = services.seed.version
        assertNull(r18NextEtecsaNotice(rows, seen::get, now))
    }
    @Test fun chipAndModalShareFreshnessAndInterruptedNoticeRemainsPending() {
        val seen = mutableMapOf<String,String>()
        val r = row()
        assertTrue(r.r18FreshUpdate(now))
        assertFalse(r.r18FreshUpdate(now + R18_ETECSA_NOTICE_FRESH_MS + 1))
        assertEquals(transfer.id,r18NextEtecsaNotice(listOf(r),seen::get,now)?.app?.id)
        assertEquals(transfer.id,r18NextEtecsaNotice(listOf(r),seen::get,now)?.app?.id)
        seen[transfer.id] = r.cache.release.version
        assertNull(r18NextEtecsaNotice(listOf(r),seen::get,now))
    }

}
