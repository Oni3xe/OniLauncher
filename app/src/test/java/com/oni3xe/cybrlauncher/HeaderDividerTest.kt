package com.oni3xe.cybrlauncher

import android.content.Intent
import android.os.Looper
import android.view.View
import androidx.compose.ui.platform.ComposeView
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** Header glitch lives on sub-screens. Home and all apps have none, except the clock on MUSIC. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class HeaderDividerTest {
    private fun idle() = shadowOf(Looper.getMainLooper()).idle()

    @Test fun homeAndAllAppsHaveNoHeaderDivider() {
        val home = Robolectric.buildActivity(LauncherActivity::class.java).setup().get()
        idle()
        assertNull(home.findViewById<View>(R.id.headerBar))
        assertEquals(0, HeaderDividerHost.clockGlitch?.pulses ?: 0)
        home.findViewById<View>(R.id.allAppsBtn).performClick()
        idle()
        assertNull(home.findViewById<View>(R.id.headerBar))
    }

    @Test fun musicPressPulsesTheClockGlitchOnly() {
        val home = Robolectric.buildActivity(LauncherActivity::class.java).setup().get()
        idle()
        val clock = HeaderDividerHost.clockGlitch
        assertTrue(clock != null)
        assertEquals(0, clock!!.pulses)
        assertNull(HeaderDividerHost.headerGlitch)
        home.findViewById<View>(R.id.mediaToggle).performClick()
        assertEquals(1, clock.pulses)
        assertNull(HeaderDividerHost.headerGlitch)
    }

    @Test fun settingsButtonPressAndTitleTapPulseTheHeader() {
        val ctx = ApplicationProvider.getApplicationContext<android.content.Context>()
        val intent = Intent(ctx, SettingsActivity::class.java)
        val activity = Robolectric.buildActivity(SettingsActivity::class.java, intent).setup().get()
        idle()
        val glitch = HeaderDividerHost.headerGlitch
        assertTrue(glitch != null)
        assertEquals(0, glitch!!.pulses)
        assertTrue(activity.findViewById<View>(R.id.headerBar) is ComposeView)
        activity.findViewById<View>(R.id.settingsBar).let { bar ->
            clickFirst(bar)
        }
        assertEquals(1, glitch.pulses)
    }

    @Test fun clockSkipsTheBandFlashAndHeadersKeepIt() {
        fun text(vararg paths: String) = paths.firstNotNullOf { p -> java.io.File(p).takeIf { it.isFile } }.readText()
        val host = text(
            "src/main/java/com/oni3xe/cybrlauncher/HeaderDividerHost.kt",
            "app/src/main/java/com/oni3xe/cybrlauncher/HeaderDividerHost.kt",
        )
        val clock = host.substringAfter("private fun ClockLine")
        assertTrue(clock.contains("bands = true"))
        assertTrue(clock.contains("flash = false"))
        val beforeClock = host.substringBefore("private fun ClockLine")
        assertTrue(beforeClock.contains("HudGlitchHeader("))
        assertTrue(!beforeClock.contains("flash = false"))
        val kit = text(
            "chromekit/android/src/main/java/com/oni3xe/chromekit/HudHeaderDivider.kt",
            "../chromekit/android/src/main/java/com/oni3xe/chromekit/HudHeaderDivider.kt",
        )
        val header = kit.substringAfter("fun HudGlitchHeader(").substringBefore("\n}")
        assertTrue(header.contains(".hudGlitchBands(live)"))
        assertTrue(!header.contains("flash = false"))
        assertTrue(!header.contains("hudGlitchBands(live, false)"))
    }

    @Test fun gesturesRowPressPulsesTheHeader() {
        val activity = Robolectric.buildActivity(GesturesActivity::class.java).setup().get()
        idle()
        val glitch = HeaderDividerHost.headerGlitch
        assertTrue(glitch != null)
        assertEquals(0, glitch!!.pulses)
        clickFirst(activity.findViewById(R.id.gestureRows))
        assertEquals(1, glitch.pulses)
    }

    private fun clickFirst(root: View) {
        if (root.isClickable && root !is android.view.ViewGroup) {
            root.performClick()
            return
        }
        if (root is android.view.ViewGroup) {
            for (i in 0 until root.childCount) {
                val child = root.getChildAt(i)
                if (child.isClickable || child is com.oni3xe.cybrlauncher.chromekit.HudButton) {
                    child.performClick()
                    return
                }
                if (child is android.view.ViewGroup && child.childCount > 0) {
                    clickFirst(child)
                    return
                }
            }
        }
        root.performClick()
    }
}
