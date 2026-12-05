package com.ams.megascu.utils

import org.junit.Assert.*
import org.junit.Test

class UpdateChannelAndResumeTest {
    private val repo = "mikel-ams/MegasCU"
    private fun id(name: String, code: Int) = MegasReleaseContract.Identity(requireNotNull(MegasReleaseContract.version(name)).version, code)
    private fun release(name: String, code: Int, draft: Boolean = false): ReleaseInput {
        val tag = "v$name"
        val apk = "MegasCU_${name}_${code}.apk"
        return ReleaseInput(tag, "MegasCU $name — Build $code", "", "https://github.com/$repo/releases/tag/$tag",
            "2026-12-04T00:00:00Z", draft, '-' in name,
            listOf(MegasReleaseContract.Asset(apk, "https://github.com/$repo/releases/download/$tag/$apk", 200_000, "asset-$code")))
    }

    @Test fun subscriptionsSurviveTransitionsAndRejectDowngrades() {
        val current = id("0.11.0", 267)
        val beta = id("0.12.0-beta.1", 268)
        val rc = id("0.12.0-rc.1", 269)
        val stable = id("0.12.0", 270)
        assertFalse(MegasReleaseContract.eligible(beta, current, UpdateChannel.STABLE))
        assertTrue(MegasReleaseContract.eligible(beta, current, UpdateChannel.BETA))
        assertTrue(MegasReleaseContract.eligible(rc, beta, UpdateChannel.BETA))
        assertTrue(MegasReleaseContract.eligible(stable, rc, UpdateChannel.STABLE))
        assertTrue(MegasReleaseContract.eligible(id("0.13.0-beta.1", 271), stable, UpdateChannel.BETA))
        assertFalse(MegasReleaseContract.eligible(id("0.11.1", 272), beta, UpdateChannel.STABLE))
        assertFalse(MegasReleaseContract.eligible(id("0.13.0", 270), stable, UpdateChannel.BETA))
        assertEquals(UpdateChannel.BETA, UpdateChannel.fromPreference("beta", "0.12.0"))
        assertEquals(UpdateChannel.STABLE, UpdateChannel.fromPreference("stable", "0.12.0-beta.1"))
        assertEquals(UpdateChannel.BETA, UpdateChannel.fromPreference(null, "0.9.7-beta_(265)"))
        assertEquals(UpdateChannel.STABLE, UpdateChannel.fromPreference(null, "0.11.0"))
        assertEquals("RC", UpdateChannel.versionLabel("0.12.0-rc.1"))
        assertEquals("Beta", UpdateChannel.versionLabel("0.9.7-beta_(265)"))
        assertEquals("Estable", UpdateChannel.versionLabel("0.12.0"))
    }

    @Test fun samePolicyAppliedToSelectionAndInstaller() {
        val rows = listOf(release("0.11.1", 268), release("0.12.0-beta.1", 269), release("0.12.0-rc.1", 270), release("0.12.0", 271, draft = true))
        val stable = ReleaseSelector.select(rows, repo, id("0.11.0", 267), UpdateChannel.STABLE)
        val beta = ReleaseSelector.select(rows, repo, id("0.11.0", 267), UpdateChannel.BETA)
        assertEquals("0.11.1", stable.chosen?.identity?.name)
        assertEquals("0.12.0-rc.1", beta.chosen?.identity?.name)
        assertEquals(1, stable.eligible.size)
        assertEquals(3, beta.eligible.size)
        assertEquals(3, beta.history.size)
        assertFalse(beta.history.any { it.release.draft == true })
        assertFalse(MegasReleaseContract.apkMatches("0.12.0-rc.1",270,"0.12.0-rc.1",270,"0.11.0",267,UpdateChannel.STABLE))
        assertTrue(MegasReleaseContract.apkMatches("0.12.0-rc.1",270,"0.12.0-rc.1",270,"0.11.0",267,UpdateChannel.BETA))
        assertFalse(MegasReleaseContract.apkMatches("0.12.0-rc.1",271,"0.12.0-rc.1",270,"0.11.0",267,UpdateChannel.BETA))
    }

    @Test fun rangeMustIdentifyExactRemainder() {
        assertEquals("\"strong\"", ResumableUpdateTransfer.strongEtag("\"strong\""))
        assertNull(ResumableUpdateTransfer.strongEtag("W/\"weak\""))
        assertNull(ResumableUpdateTransfer.strongEtag("unquoted"))
        assertTrue(ResumableUpdateTransfer.validRange("bytes 100-199/200",100,200,100))
        assertTrue(ResumableUpdateTransfer.validRange("bytes 100-199/200",100,200,-1))
        assertFalse(ResumableUpdateTransfer.validRange("bytes 0-199/200",100,200,200))
        assertFalse(ResumableUpdateTransfer.validRange("bytes 100-198/200",100,200,99))
        assertFalse(ResumableUpdateTransfer.validRange("bytes 100-199/201",100,200,100))
        assertFalse(ResumableUpdateTransfer.validRange("bytes 100-199/200",100,200,99))
        assertFalse(ResumableUpdateTransfer.validRange("bytes 100-199/*",100,200,100))
    }
}
