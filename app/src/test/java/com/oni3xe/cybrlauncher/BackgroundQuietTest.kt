package com.oni3xe.cybrlauncher

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Recents with a 3rd-party home (system fallback recents) snaps back to its hidden home tile on any
 * task-stack change. The launcher must stay still while stopped: these guards keep the home
 * activity from recreating, restarting itself or doing view/keyboard work in the background.
 */
class BackgroundQuietTest {
    private fun src(name: String): String =
        listOf(File("src/main/java/com/oni3xe/cybrlauncher/$name"), File("app/src/main/java/com/oni3xe/cybrlauncher/$name"))
            .first { it.exists() }.readText()

    /** The body of `override fun <name>(...)` up to the next top-level member. */
    private fun body(source: String, name: String): String {
        val start = source.indexOf("override fun $name(")
        assertTrue("$name not found", start >= 0)
        val end = source.indexOf("\n    override fun ", start + 1).let { if (it < 0) source.length else it }
        return source.substring(start, end)
    }

    @Test fun homeNeverRecreatesOrRestartsItself() {
        val s = src("LauncherActivity.kt")
        assertFalse(s.contains("recreate()"))
        assertFalse(s.contains("LauncherActivity::class"))
        assertFalse(Regex("""startActivity\([^)]*CATEGORY_HOME""").containsMatchIn(s))
        assertFalse(s.contains("moveTaskToFront"))
    }

    @Test fun prefsAndSyncChangesOnlyMarkDirty() {
        val s = src("LauncherActivity.kt")
        // The listener only marks the UI dirty (and skips the home screen's own state keys)
        val listener = s.substringAfter("OnSharedPreferenceChangeListener { _, key ->").substringBefore("\n    }")
        assertTrue(listener.contains("if (key == null || key !in Prefs.HOME_STATE_KEYS) uiDirty = true"))
        assertFalse(listener.contains("apply"))
        // App list changes while stopped are deferred to onStart
        assertTrue(s.contains("if (started) onAppsChanged() else appsDirty = true"))
        // The launcher never observes its own theme provider (no notifyChange loop)
        assertFalse(s.contains("registerContentObserver"))
        assertFalse(src("ThemeProvider.kt").contains("registerContentObserver"))
    }

    @Test fun onStopOnlyStopsWork() {
        val stop = body(src("LauncherActivity.kt"), "onStop")
        for (call in listOf("removeCallbacks(clockRunnable)", "removeCallbacks(ramRunnable)", "cancelAutoLaunch()", "pauseGlitch()", "stopSoundBar()", "stopMusic()")) {
            assertTrue("onStop must call $call", stop.contains(call))
        }
        for (bad in listOf("resetHomeState", "startActivity", "showKeyboard", "hideKeyboard", "requestFocus", "recreate", "show(")) {
            assertFalse("onStop must not call $bad", stop.contains(bad))
        }
    }

    @Test fun onStartResumesWork() {
        val start = body(src("LauncherActivity.kt"), "onStart")
        for (call in listOf("startMusic()", "applyGlitch()", "Wallpaper.prepare(this)")) assertTrue(start.contains(call))
    }
}
