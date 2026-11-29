package com.oni3xe.cybrlauncher

import com.oni3xe.chromekit.views.GlitchMath
import com.oni3xe.chromekit.views.ThemeSyncWire
import com.oni3xe.cybrlauncher.chromekit.theme.LauncherThemes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Round 13/13b: glitch frequency 1-3 and "tint with theme colour" (launcher-only). */
class GlitchOptionsTest {
    @Test fun defaultsAndMigration() {
        assertEquals(1, Prefs.GLITCH_DEFAULT_FREQUENCY)
        assertFalse(Prefs.GLITCH_DEFAULT_TINT)
        // A missing key reads as the default; stored junk is clamped
        assertEquals(1, Prefs.glitchFrequencyOf(Prefs.GLITCH_DEFAULT_FREQUENCY))
        assertEquals(1, Prefs.glitchFrequencyOf(0))
        assertEquals(1, Prefs.glitchFrequencyOf(-5))
        assertEquals(2, Prefs.glitchFrequencyOf(2))
        assertEquals(3, Prefs.glitchFrequencyOf(9))
    }

    @Test fun cadencePerFrequency() {
        // Level 1 is today's cadence exactly, at every strength
        assertEquals(7_000L..12_000L, GlitchMath.gapRangeMs(1, 1))
        assertEquals(5_000L..9_000L, GlitchMath.gapRangeMs(2, 1))
        assertEquals(3_000L..6_000L, GlitchMath.gapRangeMs(3, 1))
        for (s in 1..3) {
            assertTrue(GlitchMath.gapRangeMs(s, 2).last < GlitchMath.gapRangeMs(s, 1).last)
            assertTrue(GlitchMath.gapRangeMs(s, 3).last < GlitchMath.gapRangeMs(s, 2).last)
            for (f in 1..3) assertTrue(GlitchMath.maxDutyCycle(s, f) <= GlitchMath.dutyCap(f))
        }
    }

    @Test fun tintPrefReachesTheOverlaySpec() {
        val t = com.oni3xe.chromekit.views.GlitchType.RGB_SPLIT
        assertEquals(true, Prefs.glitchSpecOf(true, t, 2, 3, tint = true)?.tinted)
        assertEquals(false, Prefs.glitchSpecOf(true, t, 2, 3, tint = false)?.tinted)
        assertEquals(com.oni3xe.chromekit.views.GlitchSpec(t, 2, 3, false), Prefs.glitchSpecOf(true, t, 2, 3, false))
        assertEquals(null, Prefs.glitchSpecOf(false, t, 2, 3, true))
        // Home and the Appearance preview both build the spec from Prefs.glitch (which carries the tint)
        fun src(name: String) = java.io.File(listOf("src/main/java/com/oni3xe/cybrlauncher/$name", "app/src/main/java/com/oni3xe/cybrlauncher/$name").first { java.io.File(it).exists() }).readText()
        val prefs = src("Prefs.kt")
        assertTrue(prefs.contains("glitchSpecOf(glitchOn(c), glitchType(c), glitchStrength(c), glitchFrequency(c), glitchTint(c))"))
        val home = src("LauncherActivity.kt").let { it.substring(it.indexOf("private fun applyGlitch()"), it.indexOf("private fun applyUi()")) }
        assertTrue(home.contains("Prefs.glitch(this)"))
        val settings = src("SettingsActivity.kt")
        val preview = settings.substring(settings.indexOf("private fun applyGlitchPreview("), settings.indexOf("override fun onResume()"))
        assertTrue(preview.contains("Prefs.glitch(this)"))
        assertTrue(settings.contains("Prefs.setGlitchTint(this, it); applyGlitchPreview(burst = true)"))
    }

    @Test fun tintOnDrawsOnlyTheMainColourAboveTheOffAlphaForEveryTheme() {
        assertEquals(11, LauncherThemes.all.size)
        for (t in LauncherThemes.all) for (st in 1..3) {
            val on = GlitchMath.ink(t.red, t.cyan, st, tinted = true)
            val off = GlitchMath.ink(t.red, t.cyan, st, tinted = false)
            assertEquals(t.label, setOf(t.red), on.colors)
            assertTrue(t.label, on.alpha > off.alpha)
            // OFF unchanged: main + accent, black flicker, original alpha
            assertEquals(t.label, t.red, off.primary)
            assertEquals(t.label, t.cyan, off.secondary)
            assertEquals(t.label, GlitchMath.alpha(st), off.alpha)
        }
    }

    @Test fun chopperUsesItsRed() {
        val chopper = LauncherThemes.all.first { it.label == "CHOPPER" }
        assertEquals(0xFFC8383C.toInt(), chopper.red)
        assertEquals(setOf(0xFFC8383C.toInt()), GlitchMath.ink(chopper.red, chopper.cyan, 1, true).colors)
    }

    @Test fun staysLauncherOnly() {
        assertTrue(ThemeSyncWire.COLUMNS.none { it.startsWith("glitch") })
    }
}
