package com.oni3xe.cybrlauncher

import com.oni3xe.chromekit.views.GlitchType
import com.oni3xe.cybrlauncher.chromekit.theme.LauncherThemes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Round14Test {
    private fun src(path: String) = java.io.File(listOf(path, "app/$path", "../$path").first { java.io.File(it).exists() }).readText()

    /** #34: the cached glass RenderNode is reused only while it still has its recording. */
    @Test fun glassBackdropIsReRecordedAfterTheWindowStops() {
        assertTrue(WallpaperModes.reuseGlassNode(sameInputs = true, hasDisplayList = true))
        assertFalse(WallpaperModes.reuseGlassNode(sameInputs = true, hasDisplayList = false)) // freed on stop
        assertFalse(WallpaperModes.reuseGlassNode(sameInputs = false, hasDisplayList = true))
        val w = src("src/main/java/com/oni3xe/cybrlauncher/Wallpaper.kt")
        assertTrue(w.contains("WallpaperModes.reuseGlassNode(key == nodeKey, it.hasDisplayList())"))
    }

    @Test fun freshInstallGetsTheNewDefaults() {
        val d = Prefs.freshDefaultsToWrite(alreadyChecked = false, prefsEmpty = true, firstInstallTime = 1000L, lastUpdateTime = 1000L)
        assertEquals("red", LauncherThemes.byId(d["theme_id"] as String).id)
        assertEquals("KATANA", LauncherThemes.byId(d["theme_id"] as String).label)
        assertEquals(true, d["theme_glass"])
        assertEquals(true, d["glitch_on"])
        assertEquals(GlitchType.BLOCKS, GlitchType.parse(d["glitch_type"] as String))
        assertEquals(2, d["glitch_strength"])
        assertEquals(1, d["glitch_frequency"])
        // The spec it produces (reduced motion is still checked by the overlay at run time)
        assertEquals(com.oni3xe.chromekit.views.GlitchSpec(GlitchType.BLOCKS, 2, 1, false),
            Prefs.glitchSpecOf(true, GlitchType.BLOCKS, 2, 1, false))
    }

    @Test fun existingInstallIsUnchanged() {
        // Upgraded (updated after install), prefs present, or already checked: nothing written
        assertTrue(Prefs.freshDefaultsToWrite(false, prefsEmpty = true, firstInstallTime = 1000L, lastUpdateTime = 2000L).isEmpty())
        assertTrue(Prefs.freshDefaultsToWrite(false, prefsEmpty = false, firstInstallTime = 1000L, lastUpdateTime = 1000L).isEmpty())
        assertTrue(Prefs.freshDefaultsToWrite(true, prefsEmpty = true, firstInstallTime = 1000L, lastUpdateTime = 1000L).isEmpty())
        // ...so never-set values keep the old effective defaults
        assertFalse(LauncherThemes.GLASS_DEFAULT)
        assertFalse(Prefs.GLITCH_DEFAULT_ON)
        assertEquals(1, Prefs.GLITCH_DEFAULT_STRENGTH)
        assertEquals(1, Prefs.GLITCH_DEFAULT_FREQUENCY)
    }

    @Test fun freshDefaultsRunFirst() {
        val m = src("src/main/AndroidManifest.xml")
        assertTrue(m.contains("android:name=\".CybrApp\""))
        assertTrue(src("src/main/java/com/oni3xe/cybrlauncher/CybrApp.kt").contains("Prefs.applyFreshInstallDefaults(this)"))
        val p = src("src/main/java/com/oni3xe/cybrlauncher/Palette.kt")
        assertTrue(p.indexOf("Prefs.applyFreshInstallDefaults(ctx)") in 0 until p.indexOf("Prefs.migrateToChromekit12(ctx)"))
    }

    /** #28 / #29: the build checkout drops its credentials; every action is pinned to a full SHA. */
    @Test fun ciIsHardened() {
        val ci = src(".github/workflows/ci.yml")
        assertTrue(ci.contains("persist-credentials: false"))
        val uses = Regex("""uses:\s*(\S+)""").findAll(ci).map { it.groupValues[1] }.toList()
        assertTrue(uses.isNotEmpty())
        for (u in uses) assertTrue(u, Regex("""@[0-9a-f]{40}$""").containsMatchIn(u))
        assertTrue(ci.contains("permissions:\n  contents: read"))
    }
}
