package com.ams.megascu.ui.components

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.ams.megascu.R
import com.ams.megascu.ui.theme.MegasTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class R25AmsAndCatalogTest {
    @get:Rule val compose = createComposeRule()

    private fun testPrefs(name: String = "r25_test_prefs") =
        ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences(name, Context.MODE_PRIVATE)
            .also { it.edit().clear().commit() }

    @Test
    fun amsPublicVersionAcceptsOnlyConfirmedPublicSemVer() {
        val stable = JSONObject("""{"tag_name":"v1.2.3","draft":false,"prerelease":false}""")
        assertEquals("1.2.3", amsPublicVersion(stable))

        val withoutPrefix = JSONObject("""{"tag_name":"2.0.10","draft":false,"prerelease":false}""")
        assertEquals("2.0.10", amsPublicVersion(withoutPrefix))

        val withBuildMeta = JSONObject("""{"tag_name":"V1.4.0+272","draft":false,"prerelease":false}""")
        assertEquals("1.4.0", amsPublicVersion(withBuildMeta))

        val draft = JSONObject("""{"tag_name":"v1.2.3","draft":true,"prerelease":false}""")
        assertNull(amsPublicVersion(draft))

        val prerelease = JSONObject("""{"tag_name":"v1.2.3","draft":false,"prerelease":true}""")
        assertNull(amsPublicVersion(prerelease))

        val missingFlags = JSONObject("""{"tag_name":"v1.2.3"}""")
        assertNull(amsPublicVersion(missingFlags))

        val betaSuffix = JSONObject("""{"tag_name":"v1.2.3-beta.1","draft":false,"prerelease":false}""")
        assertNull(amsPublicVersion(betaSuffix))

        val rcSuffix = JSONObject("""{"tag_name":"v1.2.3-rc.2","draft":false,"prerelease":false}""")
        assertNull(amsPublicVersion(rcSuffix))

        val devSuffix = JSONObject("""{"tag_name":"v1.2.3-dev.5","draft":false,"prerelease":false}""")
        assertNull(amsPublicVersion(devSuffix))

        val invalidTag = JSONObject("""{"tag_name":"release-2026","draft":false,"prerelease":false}""")
        assertNull(amsPublicVersion(invalidTag))
    }

    @Test
    fun amsHttpClassificationHandles404RateLimitAndErrors() {
        assertEquals("1.0.0" to AmsReleaseStatus.Fresh, amsClassifyHttpResponse(AmsHttpResult(200, "1.0.0")))
        assertEquals(null to AmsReleaseStatus.Error, amsClassifyHttpResponse(AmsHttpResult(200, null)))
        assertEquals(null to AmsReleaseStatus.Unavailable, amsClassifyHttpResponse(AmsHttpResult(404)))
        assertEquals(null to AmsReleaseStatus.RateLimited, amsClassifyHttpResponse(AmsHttpResult(429)))
        assertEquals(null to AmsReleaseStatus.RateLimited, amsClassifyHttpResponse(AmsHttpResult(403, rateLimitRemaining = "0")))
        assertEquals(null to AmsReleaseStatus.Error, amsClassifyHttpResponse(AmsHttpResult(403, rateLimitRemaining = "50")))
        assertEquals(null to AmsReleaseStatus.Error, amsClassifyHttpResponse(AmsHttpResult(500)))
        assertEquals(null to AmsReleaseStatus.Error, amsClassifyHttpResponse(AmsHttpResult(302)))
    }

    @Test
    fun amsEndpointValidationAllowsOnlyOfficialHttpsRepos() {
        assertEquals(
            "https://api.github.com/repos/mikel-ams/NautaGo/releases/latest",
            amsLatestReleaseUrl("NautaGo")
        )
        assertEquals(
            "https://api.github.com/repos/mikel-ams/TasasCUP/releases/latest",
            amsLatestReleaseUrl("TasasCUP")
        )
        assertNull(amsLatestReleaseUrl("OtherRepo"))
        assertNull(amsLatestReleaseUrl("../evil"))
    }

    @Test
    fun amsRefreshPersistsValidReleasesAndPreservesCacheAcrossFailures() = runBlocking {
        val prefs = testPrefs("r25_cache_test")
        var now = 1_000_000L
        var versions = emptyMap<String, String>()
        var unavailable = emptySet<String>()
        var statuses = emptyMap<String, AmsReleaseStatus>()

        // Initial fetch: NautaGo succeeds, TasasCUP returns 404 (private or no release).
        AmsReleaseClient.refreshRepos(
            prefs = prefs,
            manual = true,
            nowMs = { now },
            fetcher = { repo ->
                if (repo == "NautaGo") AmsHttpResult(200, "1.3.0") else AmsHttpResult(404)
            }
        ) { v, u, s ->
            versions = v; unavailable = u; statuses = s
        }
        assertEquals("1.3.0", versions["NautaGo"])
        assertEquals("1.3.0", prefs.getString("${AMS_RELEASE_PREF_PREFIX}NautaGo", null))
        assertTrue("TasasCUP" in unavailable)
        assertEquals(AmsReleaseStatus.Unavailable, statuses["TasasCUP"])

        // Automatic fetch within TTL does not re-hit network.
        var calls = 0
        now += 60_000L
        AmsReleaseClient.refreshRepos(
            prefs = prefs,
            manual = false,
            nowMs = { now },
            fetcher = { calls++; AmsHttpResult(200, "9.9.9") },
            initialVersions = versions,
            initialUnavailable = unavailable,
            initialStatuses = statuses
        ) { v, u, s ->
            versions = v; unavailable = u; statuses = s
        }
        assertEquals(0, calls)

        // Manual refresh encounters 404 for NautaGo and 429 for TasasCUP: preserves NautaGo cache.
        now += 60_000L
        AmsReleaseClient.refreshRepos(
            prefs = prefs,
            manual = true,
            nowMs = { now },
            fetcher = { repo ->
                if (repo == "NautaGo") AmsHttpResult(404) else AmsHttpResult(429)
            },
            initialVersions = versions,
            initialUnavailable = unavailable,
            initialStatuses = statuses
        ) { v, u, s ->
            versions = v; unavailable = u; statuses = s
        }
        assertEquals("1.3.0", versions["NautaGo"])
        assertFalse("NautaGo" in unavailable)
        assertEquals(AmsReleaseStatus.RateLimited, statuses["TasasCUP"])

        // Once TasasCUP publishes a public release, MegasCU adopts it automatically.
        now += 60_000L
        AmsReleaseClient.refreshRepos(
            prefs = prefs,
            manual = true,
            nowMs = { now },
            fetcher = { repo ->
                if (repo == "TasasCUP") AmsHttpResult(200, "1.0.0") else AmsHttpResult(500)
            },
            initialVersions = versions,
            initialUnavailable = unavailable,
            initialStatuses = statuses
        ) { v, u, s ->
            versions = v; unavailable = u; statuses = s
        }
        assertEquals("1.0.0", versions["TasasCUP"])
        assertFalse("TasasCUP" in unavailable)
        assertEquals("1.3.0", versions["NautaGo"])
    }

    @Test(expected = CancellationException::class)
    fun amsRefreshPropagatesCancellationException() = runBlocking {
        val prefs = testPrefs("r25_cancel_test")
        AmsReleaseClient.refreshRepos(
            prefs = prefs,
            manual = true,
            fetcher = { throw CancellationException("cancelled") }
        ) { _, _, _ -> }
    }

    @Test
    fun amsStatusLabelIsSimplifiedAndUnambiguous() {
        assertEquals("Disponible · v1.2.0", amsStatusLabel("1.2.0", loading = false, unavailable = false))
        assertEquals("Disponible · v1.2.0", amsStatusLabel("1.2.0", loading = true, unavailable = true))
        assertEquals("Comprobando…", amsStatusLabel(null, loading = true, unavailable = false))
        assertEquals("Sin versión confirmada", amsStatusLabel(null, loading = false, unavailable = true))
        assertEquals("Sin versión confirmada", amsStatusLabel(null, loading = false, unavailable = false))
    }

    @Test
    fun elCambioDrawableResourcesArePresentAndValid() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertNotEquals(0, R.drawable.elcambio_color)
        assertNotEquals(0, R.drawable.ic_elcambio)
        assertTrue(context.getDrawable(R.drawable.elcambio_color) != null)
        assertTrue(context.getDrawable(R.drawable.ic_elcambio) != null)

        val pngFile = File("src/main/res/drawable-nodpi/elcambio_color.png")
            .takeIf { it.exists() }
            ?: File("app/src/main/res/drawable-nodpi/elcambio_color.png")
        if (pngFile.exists()) {
            val bytes = pngFile.readBytes()
            assertEquals(23564, bytes.size)
            assertEquals(
                listOf(0x89.toByte(), 0x50.toByte(), 0x4E.toByte(), 0x47.toByte(), 0x0D.toByte(), 0x0A.toByte(), 0x1A.toByte(), 0x0A.toByte()),
                bytes.take(8)
            )
        }
    }

    @Test
    fun fourAppCatalogueGeometrySupportsElCambio() {
        val geometry = r194SegmentGeometry(72, 3, listOf(68, 72, 70, 74))
        assertEquals(4, geometry.count)
        assertEquals(74, geometry.height)
        assertEquals(4 * 74 + 3 * 3, geometry.totalHeight)
        assertEquals(3 * (74 + 3), geometry.top(3))
    }

    @Test
    fun changelogAssetParses0112AsLatestCandidate() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val entries = ChangelogRepository.loadFromAssets(context)
        assertTrue(entries.isNotEmpty())
        val latest = entries.first()
        assertEquals("0.11.2", latest.version)
        assertTrue(latest.isLatest)
        assertEquals(
            setOf(ChangeCategory.ADDED, ChangeCategory.CHANGED, ChangeCategory.FIXED),
            latest.sections.map { it.category }.toSet()
        )
        assertFalse(entries[1].isLatest)
    }

    @Test
    fun connectedExpressiveIconSelectorPersistsSelectionAndMeetsTouchTarget() {
        val prefs = testPrefs("r25_selector_ui")
        compose.setContent {
            MegasTheme {
                CompositionLocalProvider(LocalMotionPolicy provides MotionPolicy(reduceMotion = true, powerSaver = false)) {
                    R17EtecsaOptions(prefs)
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("A color")
            .assertIsSelected()
            .assertHeightIsAtLeast(48.dp)
        compose.onNodeWithText("Nativo")
            .assertIsNotSelected()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Nativo").assertIsSelected()
        compose.onNodeWithText("A color").assertIsNotSelected()
        assertEquals("xml", prefs.getString(R17EtecsaIconPreference, null))
    }
}
