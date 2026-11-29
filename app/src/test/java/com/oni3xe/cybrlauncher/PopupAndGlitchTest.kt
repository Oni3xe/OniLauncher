package com.oni3xe.cybrlauncher

import com.oni3xe.chromekit.views.BlurStyle
import com.oni3xe.chromekit.views.ThemeSyncWire
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PopupAndGlitchTest {
    @Test fun addTaskPopupIs120dpBelowItsOldCentre() {
        assertEquals(120, PopupPlacement.ADD_TASK_DROP_DP)
        // 2000px window, 100 status, 50 nav, keyboard 800, card 400: old top = 100 + (1200-100-400)/2 = 450
        val old = PopupPlacement.fixedCardTop(2000, 100, 50, 800, 400, 0)
        assertEquals(450, old)
        assertEquals(450 + 330, PopupPlacement.fixedCardTop(2000, 100, 50, 800, 400, 330))
    }

    @Test fun popupStaysOnScreen() {
        // Small window: clamped above the nav bar, never below it or above the status bar
        assertEquals(360, PopupPlacement.fixedCardTop(1000, 60, 50, 600, 400, 330))
        assertEquals(1000 - 50 - 400, PopupPlacement.fixedCardTop(1000, 60, 50, 600, 400, 900))
        assertEquals(60, PopupPlacement.fixedCardTop(300, 60, 50, 200, 400, 330))
    }

    @Test fun glitchIsOffByDefault() {
        assertFalse(Prefs.GLITCH_DEFAULT_ON)
        assertEquals(1, Prefs.GLITCH_DEFAULT_STRENGTH)
    }

    @Test fun glitchIsLauncherOnly() {
        assertTrue(ThemeSyncWire.COLUMNS.none { it.startsWith("glitch") })
        val row = ThemeSyncWire.row("red", false, false, null, "default", BlurStyle.GLASS)
        assertEquals(ThemeSyncWire.COLUMNS.size, row.size)
        val provider = java.io.File(listOf("src/main/java/com/oni3xe/cybrlauncher/ThemeProvider.kt", "app/src/main/java/com/oni3xe/cybrlauncher/ThemeProvider.kt").first { java.io.File(it).exists() }).readText()
        assertTrue(!provider.contains("Prefs.glitch"))
    }

    /** Round 12 bug guard: the overlay must be visible before its spec is set, or the timer never starts. */
    @Test fun overlayIsShownBeforeItsSpecIsSet() {
        val s = java.io.File(listOf("src/main/java/com/oni3xe/cybrlauncher/LauncherActivity.kt", "app/src/main/java/com/oni3xe/cybrlauncher/LauncherActivity.kt").first { java.io.File(it).exists() }).readText()
        val body = s.substring(s.indexOf("private fun applyGlitch()"), s.indexOf("private fun applyUi()"))
        assertTrue(body.indexOf("glitchOverlay.visibility =") in 0 until body.indexOf("glitchOverlay.spec ="))
    }
}
