package com.oni3xe.cybrlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** All Apps opens and closes with the settings slide (the system activity transition). */
class AllAppsSlideTest {
    private fun src(path: String) = java.io.File(listOf(path, "app/$path").first { java.io.File(it).exists() }).readText()

    @Test fun usesTheSettingsActivityTransitionResources() {
        assertEquals(android.R.attr.activityOpenEnterAnimation, SlideTransition.Kind.OPEN.attr)
        assertEquals(android.R.attr.activityCloseEnterAnimation, SlideTransition.Kind.CLOSE.attr)
        // Settings uses the theme's window animation style (no override), so the source is the same
        val themes = src("src/main/res/values/themes.xml")
        val launcherTheme = themes.substring(themes.indexOf("name=\"LauncherTheme\""), themes.indexOf("</style>"))
        assertFalse(launcherTheme.contains("windowAnimationStyle"))
        assertFalse(src("src/main/java/com/oni3xe/cybrlauncher/SettingsActivity.kt").contains("overridePendingTransition"))
    }

    @Test fun reducedMotionLikeTheSystemTransition() {
        assertFalse(SlideTransition.enabled(0f))
        assertTrue(SlideTransition.enabled(0.5f))
        assertTrue(SlideTransition.enabled(1f))
        assertEquals(0L, SlideTransition.scaledMs(400, 0f))
        assertEquals(200L, SlideTransition.scaledMs(400, 0.5f))
        assertEquals(400L, SlideTransition.scaledMs(400, 1f))
        assertEquals(800L, SlideTransition.scaledMs(400, 2f))
        assertTrue(src("src/main/java/com/oni3xe/cybrlauncher/SlideTransition.kt").contains("Settings.Global.TRANSITION_ANIMATION_SCALE"))
    }

    @Test fun openAndCloseBothSlide() {
        val s = src("src/main/java/com/oni3xe/cybrlauncher/LauncherActivity.kt")
        val open = s.substring(s.indexOf("override fun openAllApps()"), s.indexOf("private fun setAppListShown("))
        assertTrue(open.contains("SlideTransition.play(it, SlideTransition.Kind.OPEN)"))
        val close = s.substring(s.indexOf("private fun closeAllApps()"), s.indexOf("private fun setAllAppsMode("))
        assertTrue(close.contains("SlideTransition.play(it, SlideTransition.Kind.CLOSE)"))
        // Never while stopped (the reset in onRestart happens off screen)
        assertTrue(open.contains("started") && close.contains("if (started)"))
    }
}
