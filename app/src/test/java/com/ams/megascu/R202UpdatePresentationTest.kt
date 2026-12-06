package com.ams.megascu

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.ams.megascu.ui.components.R192InstalledVersionCard
import com.ams.megascu.ui.components.R20UpdateChannelSwitch
import com.ams.megascu.ui.theme.MegasTheme
import com.ams.megascu.utils.UpdateChannel
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class R202UpdatePresentationTest {
    @get:Rule val compose = createComposeRule()

    @Test fun betaRequiresConfirmationAndStableDoesNot() {
        val channel = mutableStateOf(UpdateChannel.STABLE)
        val selections = mutableListOf<UpdateChannel>()
        compose.setContent {
            MegasTheme {
                R20UpdateChannelSwitch(channel.value, true, {
                    selections.add(it)
                    channel.value = it
                })
            }
        }
        compose.onNodeWithText("Recibir versiones Beta").assertIsOff().performClick()
        compose.onNodeWithText("Recibir versiones preliminares").assertExists()
        compose.onNodeWithText("Cancelar").performClick()
        compose.onNodeWithText("Recibir versiones Beta").assertIsOff()
        compose.runOnIdle { assertEquals(emptyList<UpdateChannel>(), selections) }
        compose.onNodeWithText("Recibir versiones Beta").performClick()
        compose.onNodeWithText("Activar Beta").performClick()
        compose.onNodeWithText("Recibir versiones Beta").assertIsOn().performClick()
        compose.onNodeWithText("Recibir versiones Beta").assertIsOff()
        compose.runOnIdle { assertEquals(listOf(UpdateChannel.BETA, UpdateChannel.STABLE), selections) }
    }

    @Test fun busyChannelSwitchIsDisabled() {
        compose.setContent {
            MegasTheme {
                R20UpdateChannelSwitch(UpdateChannel.STABLE, false, { error("Busy switch changed channel") })
            }
        }
        compose.onNodeWithText("Recibir versiones Beta").assertIsOff().assertIsNotEnabled()
    }

    @Test fun versionCardPreservesTextInNarrowDarkLayout() {
        compose.setContent {
            MegasTheme(darkTheme = true) {
                Box(Modifier.width(240.dp)) { R192InstalledVersionCard() }
            }
        }
        compose.onNodeWithText("Versión instalada").assertExists()
        compose.onNodeWithText(BuildConfig.VERSION_NAME).assertExists()
        compose.onNodeWithText("Build ${BuildConfig.VERSION_CODE}").assertExists()
    }
}
