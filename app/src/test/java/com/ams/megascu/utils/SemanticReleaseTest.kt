package com.ams.megascu.utils

import org.junit.Assert.*
import org.junit.Test

class SemanticReleaseTest {
    private fun v(s: String) = requireNotNull(SemanticRelease.parse(s))
    private fun id(s: String, code: Int) = MegasReleaseContract.Identity(requireNotNull(MegasReleaseContract.version(s)).version, code)
    private fun b(tag: String, title: String = tag, apk: String? = null) = MegasReleaseContract.build(tag, title, apk)
    @Test fun strictParserAndPrecedence() {
        val sorted = listOf("1.0.0-alpha", "1.0.0-alpha.1", "1.0.0-beta", "1.0.0-beta.2", "1.0.0-beta.11", "1.0.0-rc.1", "1.0.0")
        sorted.zipWithNext().forEach { (a, b) -> assertTrue("$a < $b", v(a) < v(b)) }
        assertTrue(v("0.11.10") > v("0.11.2"))
        assertTrue(v("1.0.0") > v("0.99.99"))
        assertEquals(0, v("1.0.0+270").compareTo(v("1.0.0+271")))
        assertTrue(v("1.0.0-1") < v("1.0.0-a"))
        assertTrue(v("1.0.0-a.9999999999999999999999999") > v("1.0.0-a.2"))
        listOf("v1.0.0", "0.01.0", "1.0.0-01", "1.0.0-beta..1", "1.0.0+", "1.0.0_(267)", "2147483648.0.0", "1.0").forEach { assertNull(it, SemanticRelease.parse(it)) }
        assertNotNull(SemanticRelease.parse("1.0.0+001")) // metadata permits leading zeroes
    }
    @Test fun explicitBuilds() {
        assertEquals(267, b("v0.11.0", "MegasCU 0.11.0 — Build 267", "MegasCU_0.11.0_267.apk"))
        assertEquals(266, b("v0.10.0_(266)", "MegasCU 0.10.0 — Build 266", "MegasCU_0.10.0-Build_266.apk"))
        assertEquals(266, b("v0.10.0_(266)", apk = "MegasCU_0.10.0_(266).apk"))
        assertEquals(265, b("v0.9.7-beta_(265)", apk = "MegasCU_0.9.7-beta_265.apk"))
        assertEquals(267, b("0.11.0+267"))
        assertEquals(270, b("v1.0.0-beta.1", "MegasCU 1.0.0-beta.1 — Build 270", "MegasCU_1.0.0-beta.1_270.apk"))
        assertEquals(270, b("v1.0.0-rc.2", "MegasCU 1.0.0-rc.2 — VersionCode 270"))
        assertEquals(266, b("v0.10.0", "", "https://github.com/mikel-ams/MegasCU/releases/download/v0.10.0/MegasCU_0.10.0_%28266%29.apk"))
        listOf("v1.0.0-beta.1", "v1.0.0-rc.2", "v0.11.0").forEach { assertNull(b(it)) }
        assertNull(b("v0.11.0+267", "MegasCU 0.11.0 — Build 268", "MegasCU_0.11.0_267.apk"))
        assertNull(b("v0.11.0", "MegasCU 0.11.0 — Build 2147483648"))
        assertNull(b("v0.11.0", "MegasCU 0.11.0 — Build 0267"))
        assertNull(b("v0.11.0", "MegasCU 0.11.0 — Build 267", "MegasCU_0.10.0_267.apk"))
        assertNull(b("v0.11.0_(267", "Build 267"))
    }
    @Test fun channelAndInstallEligibility() {
        assertTrue(MegasReleaseContract.eligible(id("0.11.0",267),id("0.10.0",266)))
        assertFalse(MegasReleaseContract.eligible(id("0.11.0",267),id("0.11.0",267)))
        assertFalse(MegasReleaseContract.eligible(id("0.11.0",266),id("0.10.0",267)))
        assertFalse(MegasReleaseContract.eligible(id("0.10.0",268),id("0.11.0",267)))
        assertFalse(MegasReleaseContract.eligible(id("0.12.0-beta.1",268),id("0.11.0",267)))
        assertTrue(MegasReleaseContract.eligible(id("0.11.0",267),id("0.9.7-beta_(265)",265)))
        assertTrue(MegasReleaseContract.eligible(id("1.0.0-rc.1",270),id("1.0.0-beta.11",269)))
        assertTrue(MegasReleaseContract.apkMatches("0.11.0",267,"0.11.0",267,"0.10.0",266))
        assertFalse(MegasReleaseContract.apkMatches("0.11.0",268,"0.11.0",267,"0.10.0",266))
        assertFalse(MegasReleaseContract.apkMatches("0.10.0",267,"0.11.0",267,"0.10.0",266))
        assertFalse(MegasReleaseContract.apkMatches("0.11.0",267,"0.11.0",267,"0.11.0",267))
    }
    @Test fun officialAssetAndChecksum() {
        fun asset(n: String) = MegasReleaseContract.Asset(n, "https://github.com/example/$n", 3175297)
        val name = "MegasCU_0.11.0_267.apk"
        val list = listOf(asset("other.apk"),asset("MegasCU-debug.apk"),asset(name),asset("other.apk.sha256"),asset(name+".sha256"))
        val title = "MegasCU 0.11.0 — Build 267"
        val selected = requireNotNull(MegasReleaseContract.select("v0.11.0",title,list.reversed()))
        assertEquals(name, selected.apk.name)
        assertEquals(name+".sha256", selected.checksum?.name)
        assertNull(MegasReleaseContract.select("v0.11.0",title,list+asset("MegasCU_0.11.0-Build_267.apk")))
        assertNull(MegasReleaseContract.select("v0.11.0",title,list.filter { it.name != name }))
        assertNull(MegasReleaseContract.select("v0.11.0",title,list+asset(name+".sha256sum")))
        val hash = "a".repeat(64)
        assertEquals(hash,MegasReleaseContract.checksum("${"b".repeat(64)}  other.apk\n$hash  $name",name))
        assertNull(MegasReleaseContract.checksum("$hash  other.apk",name))
        assertNull(MegasReleaseContract.checksum("$hash  $name\n${"b".repeat(64)}  $name",name))
    }
}
