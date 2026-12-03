package com.ams.megascu.utils

import java.io.ByteArrayInputStream
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test

class ReleaseHardeningTest {
    private val repo = "mikel-ams/MegasCU"
    private fun installed(name: String = "0.10.0", code: Int = 266) =
        MegasReleaseContract.Identity(requireNotNull(MegasReleaseContract.version(name)).version, code)
    private fun release(name: String, build: Int, draft: Boolean = false, pre: Boolean = '-' in name): ReleaseInput {
        val tag = "v$name"
        val file = "MegasCU_${name}_${build}.apk"
        return ReleaseInput(tag, "MegasCU $name — Build $build", "", "https://github.com/$repo/releases/tag/$tag",
            if (draft) "" else "2026-12-03T12:00:00Z", draft, pre,
            listOf(MegasReleaseContract.Asset(file, "https://github.com/$repo/releases/download/$tag/$file", 3_200_000)))
    }
    @Test fun rejectMalformedAndContradictoryTitles() {
        val apk = "MegasCU_0.11.0_267.apk"
        listOf("MegasCU 0.12.0 Build 267", "MegasCU 0.11.0 — Build 267.5", "MegasCU 0.11.0 — Build 267 junk",
            "MegasCU 0.11.0 — Build 0267", "MegasCU 0.11.0 — Build 267 Build 268").forEach {
            assertNull(it, MegasReleaseContract.build("v0.11.0", it, apk))
        }
        assertEquals(267, MegasReleaseContract.build("v0.11.0", "MegasCU 0.11.0 — Build 267", apk))
        assertEquals(267, MegasReleaseContract.build("v0.11.0", "MegasCU 0.11.0 Build 267", apk))
        assertEquals(243, MegasReleaseContract.build("v0.8.0-beta_(243)", "MegasCU v0.8.0-beta_(243) — Primera Beta Pública",
            "megascu_0.8.0-beta_243.apk"))
        assertNull(MegasReleaseContract.build("v1.0.0-beta.1", "v1.0.0-beta.1"))
    }
    @Test fun productionSelectorRejectsBadMetadataAndChannels() {
        val current = release("0.10.0",266)
        val bridge = release("0.11.0",267)
        val beta = release("0.12.0-beta.1",268)
        val future = release("0.12.0",269)
        fun choose(vararg rows: ReleaseInput) = ReleaseSelector.select(rows.toList(),repo,installed())
        assertEquals(267,choose(current,bridge,beta,future.copy(draft=true)).chosen?.identity?.code)
        assertEquals(269,choose(current,bridge,beta,future).chosen?.identity?.code)
        assertEquals(ReleaseOutcome.CURRENT,choose(current,bridge.copy(draft=true),beta).outcome)
        assertEquals(ReleaseOutcome.EMPTY,choose(bridge.copy(draft=true)).outcome)
        assertEquals(ReleaseOutcome.INCOMPATIBLE,choose(beta).outcome)
        assertEquals(ReleaseOutcome.INVALID,choose(current,bridge.copy(prerelease=true)).outcome)
        assertEquals(ReleaseOutcome.INVALID,choose(current,bridge.copy(assets=emptyList())).outcome)
        assertEquals(ReleaseOutcome.INVALID,choose(current,bridge.copy(draft=null)).outcome)
        assertEquals(ReleaseOutcome.INVALID,choose(current,bridge.copy(publishedAt="")).outcome)
        assertEquals(ReleaseOutcome.INVALID,choose(current,bridge.copy(title="MegasCU 0.11.0 — Build 268")).outcome)
        assertEquals(ReleaseOutcome.INVALID,choose(current,bridge.copy(assets=bridge.assets.map { it.copy(url="https://github.com/other/project/a.apk") })).outcome)
        assertEquals(ReleaseOutcome.INVALID,choose(current,bridge,release("0.12.0",267)).outcome)
        assertEquals(ReleaseOutcome.CURRENT,choose(current,release("0.9.0",250).copy(assets=emptyList())).outcome)
        assertEquals(ReleaseOutcome.CURRENT,ReleaseSelector.select(listOf(bridge),repo,installed("0.11.0",267)).outcome)
        assertEquals(268,ReleaseSelector.select(listOf(bridge,beta),repo,installed("0.11.0-beta.1",265)).chosen?.identity?.code)
        assertEquals(ReleaseOutcome.INCOMPATIBLE,ReleaseSelector.select(listOf(release("0.10.0",269)),repo,installed("0.11.0",267)).outcome)
    }
    @Test fun sessionRemainsAuthorizedUntilRevoked() {
        val bridge = release("0.11.0",267)
        val future = release("0.12.0",269)
        val first = ReleaseSelector.select(listOf(bridge),repo,installed())
        val second = ReleaseSelector.select(listOf(bridge,future),repo,installed())
        val auth = ReleaseAuthorization()
        val identity = requireNotNull(first.chosen).identity
        assertTrue(auth.allows(identity,true))
        assertFalse(auth.allows(identity,false))
        auth.publish(first.eligible)
        assertTrue(auth.allows(identity,false))
        auth.publish(second.eligible)
        assertTrue(auth.allows(identity,false))
        assertFalse(auth.allows(identity.copy(url="https://github.com/other"),true))
        val replaced = bridge.copy(assets=bridge.assets.map { it.copy(revision="new-asset-id") })
        auth.publish(ReleaseSelector.select(listOf(replaced,future),repo,installed()).eligible)
        assertFalse(auth.allows(identity,true))
        auth.publish(ReleaseSelector.select(listOf(future),repo,installed()).eligible)
        assertFalse(auth.allows(identity,true))
    }
    @Test fun paginationAndReadBounds() = runBlocking {
        val pages = mutableListOf<Int>()
        val all = collectReleasePages(2,4) { n -> pages += n; if (n==1) listOf(1,2) else listOf(3) }
        assertEquals(listOf(1,2,3),all); assertEquals(listOf(1,2),pages)
        assertTrue(runCatching { collectReleasePages(2,2) { listOf(1,2) } }.isFailure)
        assertTrue(runCatching { collectReleasePages(2,2) { listOf(1,2,3) } }.isFailure)
        assertEquals("abc",readBoundedUtf8(ByteArrayInputStream("abc".toByteArray()),3))
        assertTrue(runCatching { readBoundedUtf8(ByteArrayInputStream(ByteArray(8193)),8192) }.isFailure)
        assertTrue(runCatching { collectReleasePages(2,3) { n -> if(n==1) listOf(1,2) else error("offline") } }.isFailure)
    }
    @Test fun concurrentChecksAreSerializedAndCancellationReleasesGate() = runBlocking {
        val gate = ReleaseCheckGate()
        val entered = CompletableDeferred<Unit>()
        val finish = CompletableDeferred<Unit>()
        val order = mutableListOf<String>()
        val first = launch { gate.run { order += "first"; entered.complete(Unit); finish.await(); order += "publish first" } }
        entered.await()
        val second = launch { gate.run { order += "second" } }
        yield()
        assertEquals(listOf("first"),order)
        finish.complete(Unit); first.join(); second.join()
        assertEquals(listOf("first","publish first","second"),order)
        val holding = CompletableDeferred<Unit>()
        val cancelled = launch { gate.run { holding.complete(Unit); awaitCancellation() } }
        holding.await(); cancelled.cancelAndJoin()
        assertEquals(7,gate.run { 7 })
    }
}
