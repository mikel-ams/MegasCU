package com.ams.megascu

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.ams.megascu.ui.components.*
import com.ams.megascu.ui.theme.MegasTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GuidedSpotlightTest {
    @get:Rule val compose = createComposeRule()

    @Test fun normalAndSimpleTargetsAreOrderedAndBackwardsNavigationStartsAtPreviousIndex() {
        val normal = guidedTargets(simple = false)
        assertEquals(10, normal.size)
        assertEquals(listOf(GuidedTarget.Guide, GuidedTarget.Settings), normal.takeLast(2))
        val simple = guidedTargets(simple = true)
        assertEquals(listOf(GuidedTarget.Refresh, GuidedTarget.Resources, GuidedTarget.Expiry, GuidedTarget.Calendar, GuidedTarget.Settings), simple)
        assertEquals(listOf(3, 2, 1, 0), guidedCandidates(simple, 3, -1))
    }

    @Test fun tourSkipsMissingTargetsAndRestoresSelection() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            MegasTheme {
                val registry = remember { GuidedAnchors() }
                Box {
                    CompositionLocalProvider(LocalGuidedAnchors provides registry) {
                        Column {
                            Text("Refresh target", Modifier.guidedAnchor(GuidedTarget.Refresh, 26))
                            Text("Settings target", Modifier.guidedAnchor(GuidedTarget.Settings, 18))
                        }
                    }
                    GuidedTour(registry, simple = true, onDismiss = {})
                }
            }
        }
        compose.onNodeWithText("Actualiza tu información").assertExists()
        compose.onNodeWithText("Siguiente").performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(androidx.compose.ui.test.hasText("Personaliza MegasCU")).fetchSemanticsNodes().isNotEmpty() }
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Personaliza MegasCU").assertExists()
    }

    @Test fun outsideTapIsBlockedAndRealRefreshCanExecuteOnlyOnce() {
        var refreshes = 0
        var outsideClicks = 0
        compose.setContent {
            MegasTheme {
                val registry = remember { GuidedAnchors() }
                val once = remember { CoachRefreshOnce() }
                CompositionLocalProvider(LocalGuidedAnchors provides registry) {
                    Column(Modifier.guidedPointerGate({ registry.entries[GuidedTarget.Refresh]?.bounds }, false)) {
                        Button(
                            onClick = { once.run { refreshes++ } },
                            modifier = Modifier.size(88.dp, 52.dp).guidedAnchor(GuidedTarget.Refresh, 26)
                        ) { Text("Actualizar") }
                        Button(onClick = { outsideClicks++ }) { Text("Otro") }
                    }
                }
            }
        }
        compose.onNodeWithText("Otro").performTouchInput { click() }
        repeat(2) { compose.onNodeWithText("Actualizar").performTouchInput { click() } }
        compose.runOnIdle {
            assertEquals(0, outsideClicks)
            assertEquals(1, refreshes)
        }
    }
}
