
package com.ams.megascu

import com.ams.megascu.utils.GitHubUpdateChecker
import com.ams.megascu.utils.MegasReleaseContract
import com.ams.megascu.utils.ReleaseSelector
import com.ams.megascu.utils.ReleaseOutcome
import com.ams.megascu.utils.UpdateCheckResult
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import org.json.JSONArray
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseBridgeFixtureTest {
    private fun fixture(name: String): JSONArray = JSONArray(requireNotNull(javaClass.getResourceAsStream("/releases/$name.json")).bufferedReader().use { it.readText() })

    // Source of the following extractor: GitHubUpdateChecker.kt at 8b3f2dd (public 0.10.0).
    private fun originalExtractBuildCode(tagName: String, releaseName: String): Int {
        val canonical = Regex(
            """^v?(\d+)\.(\d+)\.(\d+)-(?:alpha|beta|rc)[._]\(?([0-9]{1,6})\)?$""",
            RegexOption.IGNORE_CASE
        )
        val legacy = Regex(
            """^v?(\d+)\.(\d+)\.(\d+)-beta_\(([0-9]{1,6})\)$""",
            RegexOption.IGNORE_CASE
        )
        for (value in listOf(tagName.trim(), releaseName.trim())) {
            canonical.matchEntire(value)?.groupValues?.getOrNull(4)?.toIntOrNull()?.let { return it }
            legacy.matchEntire(value)?.groupValues?.getOrNull(4)?.toIntOrNull()?.let { return it }
        }
        Regex("""\b(?:build|version\s*code|vc)\s*[#:=-]?\s*([0-9]{2,6})\b""", RegexOption.IGNORE_CASE)
            .find(releaseName)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
        return 0
    }
    // Source: extractBuildCode from R17 commit 0e6668a.
    private fun r17ExtractBuildCode(tagName: String, releaseName: String, apkUrl: String? = null): Int {
        val taggedBuild = Regex(
            """^v?\d+\.\d+\.\d+(?:-(?:alpha|beta|rc))?[._]\(?([0-9]{1,6})\)?$""",
            RegexOption.IGNORE_CASE
        )
        for (value in listOf(tagName.trim(), releaseName.trim())) {
            taggedBuild.matchEntire(value)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
        }
        Regex("""\b(?:build|version\s*code|vc)\s*[#:=-]?\s*([0-9]{2,6})\b""", RegexOption.IGNORE_CASE)
            .find(releaseName)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
        Regex("""(?:build[_ .-]*|[_ .-])([0-9]{2,6})\.apk$""", RegexOption.IGNORE_CASE)
            .find(apkUrl.orEmpty())?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
        return 0
    }
    @Test fun releaseBridgeThroughThreeExtractors() {
        val published = fixture("historical")
        val stable = published.getJSONObject(0)
        assertEquals(266,originalExtractBuildCode(stable.getString("tag_name"),stable.getString("name")))
        val releases = fixture("bridge-synthetic")
        val next = releases.getJSONObject(0)
        val tag = next.getString("tag_name"); val title = next.getString("name")
        val asset = next.getJSONArray("assets").getJSONObject(0)
        assertEquals(267,originalExtractBuildCode(tag,title))
        assertEquals(267,r17ExtractBuildCode(tag,title,asset.getString("browser_download_url")))
        assertEquals(267,GitHubUpdateChecker.extractBuildCode(tag,title,asset.getString("name")))
        assertTrue(GitHubUpdateChecker.isVersionNewer(tag,title,267,266,"0.10.0"))
        assertFalse(GitHubUpdateChecker.isVersionNewer(tag,title,267,267,"0.11.0"))
        assertTrue(GitHubUpdateChecker.isVersionNewer(tag,title,267,265,"0.9.7-beta_(265)"))
    }
    @Test fun stableTitleIsCriticalForOldClients() {
        assertEquals(0,originalExtractBuildCode("v0.11.0","MegasCU 0.11.0"))
        assertEquals(1,r17ExtractBuildCode("v1.0.0-beta.1","MegasCU 1.0.0-beta.1 — Build 270"))
        assertEquals(270,GitHubUpdateChecker.extractBuildCode("v1.0.0-beta.1","MegasCU 1.0.0-beta.1 — Build 270"))
    }
    @Test fun fixtureFlagsAndSelection() {
        val draft = fixture("draft-synthetic").getJSONObject(0)
        assertTrue(draft.getBoolean("draft")); assertTrue(draft.isNull("published_at"))
        val row = fixture("historical").getJSONObject(1)
        val asset = row.getJSONArray("assets").getJSONObject(0)
        val selected = requireNotNull(MegasReleaseContract.select(row.getString("tag_name"),row.getString("name"),listOf(
            MegasReleaseContract.Asset(asset.getString("name"),asset.getString("browser_download_url"),asset.getLong("size")))))
        assertEquals(265,selected.identity.build)
        assertTrue(selected.identity.version.pre.isNotEmpty())
    }
    @Test fun productionSelectorUsesRealFixtureAdapter() {
        fun select(name: String, currentName: String, code: Int) = ReleaseSelector.select(
            GitHubUpdateChecker.parseReleaseInputs(fixture(name).toString()), GitHubUpdateChecker.DEFAULT_REPO,
            MegasReleaseContract.Identity(requireNotNull(MegasReleaseContract.version(currentName)).version, code))
        assertEquals(ReleaseOutcome.CURRENT,select("historical","0.10.0",266).outcome)
        assertEquals(267,select("bridge-synthetic","0.10.0",266).chosen?.identity?.code)
        assertEquals(ReleaseOutcome.CURRENT,select("bridge-synthetic","0.11.0",267).outcome)
        assertEquals(ReleaseOutcome.CURRENT,select("draft-synthetic","0.10.0",266).outcome)
        assertEquals(267,select("bridge-synthetic","0.9.7-beta_(265)",265).chosen?.identity?.code)
    }
    @Test fun historicalPreferenceMigrationAndDismissedHighWaterMark() {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val prefs = ctx.getSharedPreferences("r181_fixture_preferences", Context.MODE_PRIVATE)
        prefs.edit().clear().putString("unrelated","preserved")
            .putString(GitHubUpdateChecker.PREF_UPDATE_VERSION_NAME,"MegasCU 0.11.0 — Build 267")
            .putInt(GitHubUpdateChecker.PREF_UPDATE_VERSION_CODE,267)
            .putBoolean(GitHubUpdateChecker.PREF_UPDATE_AVAILABLE,true)
            .putString(GitHubUpdateChecker.PREF_UPDATE_DISMISSED_VERSION,"MegasCU 0.11.0 — Build 267").commit()
        GitHubUpdateChecker.migrateUpdatePreferences(prefs)
        GitHubUpdateChecker.migrateUpdatePreferences(prefs)
        assertFalse(prefs.getBoolean(GitHubUpdateChecker.PREF_UPDATE_AVAILABLE,true))
        assertEquals("preserved",prefs.getString("unrelated",null))
        fun result(code: Int) = UpdateCheckResult(isSuccess=true,latestVersionCode=code,latestVersionName="0.11.0")
        assertTrue(GitHubUpdateChecker.isDismissed(prefs,result(267)))
        assertTrue(GitHubUpdateChecker.isDismissed(prefs,result(266)))
        assertFalse(GitHubUpdateChecker.isDismissed(prefs,result(268)))
        GitHubUpdateChecker.dismiss(prefs,result(269)); GitHubUpdateChecker.dismiss(prefs,result(268))
        assertTrue(GitHubUpdateChecker.isDismissed(prefs,result(269)))
        assertFalse(GitHubUpdateChecker.isDismissed(prefs,result(270)))
    }

}
