package com.oni3xe.cybrlauncher

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Tapping the settings title (the kit's app-name button) pulses the header glitch. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class HeaderTitleTapTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<SettingsActivity>()

    @Test fun titleTapPulsesTheHeader() {
        composeRule.waitForIdle()
        val glitch = HeaderDividerHost.headerGlitch
        assertTrue(glitch != null)
        val before = glitch!!.pulses
        composeRule.onNodeWithText("// SETTINGS").performClick()
        composeRule.waitForIdle()
        assertTrue("title tap should pulse the header", glitch.pulses > before)
    }
}
