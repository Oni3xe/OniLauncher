package com.oni3xe.cybrlauncher

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RoborazziOptions
import com.github.takahirom.roborazzi.RoborazziTaskType
import com.github.takahirom.roborazzi.captureRoboImage
import com.oni3xe.chromekit.theme.ButtonSize
import com.oni3xe.chromekit.theme.ButtonStyle
import java.io.File
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Settings (the pickers) and the home screen in each button style.
 * PNGs go under the module build dir. Override with -Dcybr.shots=DIR.
 * Nothing here points at a machine path.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h800dp-xhdpi")
@OptIn(ExperimentalRoborazziApi::class)
class ButtonStyleScreenshotTest {
    private fun context(): Context = ApplicationProvider.getApplicationContext()

    private fun out(name: String): File {
        val dir = File(System.getProperty("cybr.shots") ?: "build/reports/button-style")
        dir.mkdirs()
        return File(dir, name)
    }

    private fun shot(activity: Activity, name: String) {
        shadowOf(Looper.getMainLooper()).idle()
        val f = out(name)
        activity.findViewById<View>(android.R.id.content).captureRoboImage(
            f, RoborazziOptions(taskType = RoborazziTaskType.Record),
        )
        assertTrue("missing $f", f.isFile && f.length() > 0L)
    }

    /** Glass blur uses a RuntimeShader Robolectric's native canvas cannot compile. The pickers and button chrome don't need it. */
    private fun quiet(c: Context) {
        Prefs.setGlitchOn(c, false)
        Prefs.setThemeGlass(c, false)
    }

    @Test fun settingsShowsThePickers() {
        val c = context()
        quiet(c)
        val intent = Intent(c, SettingsActivity::class.java).putExtra("page", "appearance")
        val activity = Robolectric.buildActivity(SettingsActivity::class.java, intent).setup().get()
        val root = activity.findViewById<View>(android.R.id.content)
        assertNotNull(findText(root, "button style"))
        assertNotNull(findText(root, "button size"))
        assertNotNull(findText(root, "[segmented]"))
        assertNotNull(findText(root, "[regular]"))
        scrollTo(activity, "button style")
        shot(activity, "settings-button-style.png")
    }

    @Test fun homeClassic() = home(ButtonStyle.Classic, "[ ALL APPS ]", "home-classic.png")

    @Test fun homeTerminal() = home(ButtonStyle.Terminal, "> ALL APPS", "home-terminal.png")

    @Test fun homeSegmented() = home(ButtonStyle.Segmented, "ALL APPS", "home-segmented.png")

    private fun home(style: ButtonStyle, face: String, name: String) {
        val c = context()
        quiet(c)
        Prefs.setButtonStyle(c, style)
        Prefs.setButtonSize(c, ButtonSize.Regular)
        Prefs.setHomeTipShown(c)
        Prefs.setFirstLaunchDone(c)
        val activity = Robolectric.buildActivity(LauncherActivity::class.java).setup().get()
        assertNotNull(findText(activity.findViewById(android.R.id.content), face))
        shot(activity, name)
    }

    private fun scrollTo(activity: Activity, text: String) {
        val scroll = activity.findViewById<ScrollView>(R.id.settingsScroll)
        val target = findText(scroll, text) ?: return
        var y = 0
        var v: View = target
        while (v !== scroll) {
            y += v.top
            val parent = v.parent
            if (parent !is View) break
            v = parent
        }
        scroll.scrollTo(0, (y - scroll.height / 5).coerceAtLeast(0))
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun findText(root: View, text: String): TextView? {
        if (root is TextView && root.text?.toString() == text) return root
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) {
                findText(root.getChildAt(i), text)?.let { return it }
            }
        }
        return null
    }
}
