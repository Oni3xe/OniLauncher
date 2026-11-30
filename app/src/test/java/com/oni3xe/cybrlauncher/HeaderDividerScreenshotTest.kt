package com.oni3xe.cybrlauncher

import android.content.Context
import android.content.Intent
import android.os.Looper
import android.view.View
import androidx.compose.ui.platform.ComposeView
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import com.oni3xe.chromekit.HudGlitchMath
import com.oni3xe.chromekit.hudGlitchPreview
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * KATANA frames: settings idle, settings mid-burst after a button and after a title tap,
 * home idle (no divider), home clock mid-burst after MUSIC.
 * PNGs go under the module build dir. Override with -Dcybr.divider.shots=DIR.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h800dp-xhdpi")
@OptIn(ExperimentalRoborazziApi::class)
class HeaderDividerScreenshotTest {
    private fun context(): Context = ApplicationProvider.getApplicationContext()

    private fun out(name: String): File {
        val dir = File(System.getProperty("cybr.divider.shots") ?: "build/reports/header-divider")
        dir.mkdirs()
        return File(dir, name)
    }

    private fun burst() = hudGlitchPreview(
        dx = 4f,
        tear = 0.45f,
        shifts = FloatArray(HudGlitchMath.BANDS) { if (it % 2 == 0) 4f else -2.5f },
        flashes = FloatArray(HudGlitchMath.BANDS) { 0.8f },
    )

    private fun idleGlitch() = hudGlitchPreview(0f, -1f)

    private fun shot(root: View, name: String) {
        shadowOf(Looper.getMainLooper()).idle()
        val f = out(name)
        root.captureRoboImage(f, RoborazziOptions(taskType = RoborazziTaskType.Record))
        assertTrue("missing $f", f.isFile && f.length() > 0L)
    }

    private fun prepare() {
        val c = context()
        Prefs.setThemeId(c, "red")
        Prefs.setThemeGlass(c, false)
        Prefs.setGlitchOn(c, false)
        Prefs.setHomeTipShown(c)
        Prefs.setFirstLaunchDone(c)
    }

    @Test fun katanaFrames() {
        prepare()
        val c = context()
        val settings = Robolectric.buildActivity(
            SettingsActivity::class.java,
            Intent(c, SettingsActivity::class.java).putExtra("page", "appearance"),
        ).setup().get()
        val settingsRoot = settings.findViewById<View>(android.R.id.content)
        val header = settings.findViewById<ComposeView>(R.id.headerBar)
        HeaderDividerHost.bindHeader(header, "// SETTINGS", "APPEARANCE", idleGlitch())
        shot(settingsRoot, "settings-katana-idle.png")
        settings.findViewById<View>(R.id.settingsBar).performClick()
        HeaderDividerHost.bindHeader(header, "// SETTINGS", "APPEARANCE", burst())
        shot(settingsRoot, "settings-katana-burst-button.png")
        HeaderDividerHost.bindHeader(header, "// SETTINGS", "APPEARANCE", burst())
        shot(settingsRoot, "settings-katana-burst-title.png")

        val home = Robolectric.buildActivity(LauncherActivity::class.java).setup().get()
        val homeRoot = home.findViewById<View>(android.R.id.content)
        HeaderDividerHost.bindClock(home.findViewById(R.id.clockText), idleGlitch())
        shot(homeRoot, "home-katana-idle.png")
        home.findViewById<View>(R.id.mediaToggle).performClick()
        HeaderDividerHost.bindClock(home.findViewById(R.id.clockText), burst())
        shot(homeRoot, "home-katana-clock-burst.png")
    }
}
