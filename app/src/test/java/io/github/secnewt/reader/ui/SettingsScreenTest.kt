package io.github.secnewt.reader.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import io.github.secnewt.test.newtScreenshot
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = RobolectricDeviceQualifiers.Pixel7)
class SettingsScreenTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun offDark() {
        composeRule.newtScreenshot("settings-off-dark", dark = true) { SettingsScreen(false, 1.5f, {}, false, {}, {}) }
        composeRule.onNodeWithText("Reader is off", substring = true).assertIsDisplayed()
    }

    @Test fun onLight() {
        composeRule.newtScreenshot("settings-on-light", dark = false) { SettingsScreen(true, 1.5f, {}, true, {}, {}) }
        composeRule.onNodeWithText("Reader is on", substring = true).assertIsDisplayed()
    }

    @Test fun largeText() = composeRule.newtScreenshot("settings-200pct", dark = true, fontScale = 2f) {
        SettingsScreen(false, 2.0f, {}, false, {}, {})
    }

    @Test fun speechSettingsButtonOpensThem() {
        var opened = false
        composeRule.setContent { io.github.secnewt.ui.NewtTheme(darkTheme = true) { SettingsScreen(true, 1.5f, {}, false, {}, {}, { opened = true }) } }
        composeRule.onNodeWithText("Voice and speed").performScrollTo().performClick()
        org.junit.Assert.assertTrue(opened)
    }

    @Test fun theBigTurnOnButtonOnlyShowsWhileOff() {
        var opened = 0
        var on by androidx.compose.runtime.mutableStateOf(false)
        composeRule.setContent { io.github.secnewt.ui.NewtTheme(darkTheme = true) { SettingsScreen(on, 1.5f, {}, false, {}, { opened++ }) } }
        composeRule.onNodeWithText("Open accessibility settings").performClick()
        on = true
        composeRule.onNodeWithText("Open accessibility settings").assertDoesNotExist()
        composeRule.onNodeWithText("Accessibility settings").performScrollTo().performClick()
        org.junit.Assert.assertEquals(2, opened)
    }
}
