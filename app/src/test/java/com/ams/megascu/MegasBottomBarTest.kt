package com.ams.megascu

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsEnabled
import com.ams.megascu.ui.components.MegasBottomBar
import com.ams.megascu.ui.theme.MegasTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MegasBottomBarTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun megasBottomBar_rendersWithoutException() {
        composeTestRule.setContent {
            MegasTheme {
                MegasBottomBar(
                    onOpenPlanes = {},
                    onOpenGuide = {},
                    onShowAbout = {},
                    onOpenSettings = {},
                    onRefresh = {},
                    isRefreshing = false
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().assertExists()
    }

    @Test
    fun megasBottomBar_refreshingState_rendersWithoutException() {
        composeTestRule.setContent {
            MegasTheme {
                MegasBottomBar(
                    onOpenPlanes = {},
                    isRefreshing = true,
                    useWavyProgress = true
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().assertExists()
    }

    @Test
    fun refreshLoaderDisablesDuplicateClickAndKeepsPurchaseBadge() {
        val loading = androidx.compose.runtime.mutableStateOf(true)
        composeTestRule.setContent {
            MegasTheme {
                MegasBottomBar(onOpenPlanes = {}, isRefreshing = loading.value,
                    useWavyProgress = false, hasPurchaseAlert = true)
            }
        }
        composeTestRule.onNodeWithTag("bottom_nav_refresh_button").assertIsNotEnabled()
        composeTestRule.onNodeWithTag("purchase_alert_badge_dot", useUnmergedTree = true).assertExists()
        composeTestRule.runOnIdle { loading.value = false }
        composeTestRule.onNodeWithTag("bottom_nav_refresh_button").assertIsEnabled()
    }
}
