package com.ams.megascu

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import com.ams.megascu.ui.components.LocalMotionPolicy
import com.ams.megascu.ui.components.MotionPolicy
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.ams.megascu.ui.components.OnboardingScreen
import com.ams.megascu.ui.theme.MegasTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OnboardingScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun onboardingScreen_rendersWithoutException() {
        composeTestRule.setContent {
            MegasTheme {
                OnboardingScreen(
                    hasPhonePermission = true,
                    hasNotificationPermission = true,
                    onFinish = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().assertExists()
    }

    @Test
    fun onboardingScreen_inDarkTheme_rendersWithoutException() {
        composeTestRule.setContent {
            MegasTheme(darkTheme = true) {
                OnboardingScreen(
                    hasPhonePermission = false,
                    hasNotificationPermission = false,
                    onFinish = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onRoot().assertExists()
    }
    @Test
    fun journeyAdvancesPastDeniedPermissionsWithoutRequestingThem() {
        var permissionRequests = 0
        composeTestRule.setContent {
            MegasTheme {
                OnboardingScreen(
                    hasPhonePermission = false,
                    hasNotificationPermission = false,
                    onRequestPhonePermission = { permissionRequests++ },
                    onRequestNotificationPermission = { permissionRequests++ },
                    onRequestUsageStatsPermission = { permissionRequests++ },
                    onFinish = { error("Journey finished before the final step") }
                )
            }
        }
        repeat(3) {
            composeTestRule.onNodeWithTag("onboarding_journey_action").performClick()
            composeTestRule.waitForIdle()
        }
        composeTestRule.onNodeWithText("Paso 4 de 6").assertExists()
        org.junit.Assert.assertEquals(0, permissionRequests)
    }
    @Test
    fun reducedMotionCompletesAllSixStepsExactlyOnceWithoutReveal() {
        var finished = 0
        var measured = 0
        composeTestRule.setContent {
            MegasTheme {
                CompositionLocalProvider(LocalMotionPolicy provides MotionPolicy(reduceMotion = true)) {
                    OnboardingScreen(
                        hasPhonePermission = false,
                        hasNotificationPermission = false,
                        onFinishOrigin = { origin ->
                            org.junit.Assert.assertNull(origin)
                            measured++
                        },
                        onFinish = { finished++ }
                    )
                }
            }
        }
        repeat(6) {
            composeTestRule.onNodeWithTag("onboarding_journey_action").performClick()
            composeTestRule.waitForIdle()
        }
        composeTestRule.runOnIdle {
            org.junit.Assert.assertEquals(1, finished)
            org.junit.Assert.assertEquals(1, measured)
        }
    }
}
