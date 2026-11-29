package com.oni3xe.cybrlauncher

import com.oni3xe.chromekit.views.BlurStyle
import com.oni3xe.chromekit.views.ThemeSyncWire
import com.oni3xe.cybrlauncher.chromekit.theme.LauncherThemes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassBlurStyleTest {
    @Test fun glassIsTheDefaultAndTheFallback() {
        assertEquals(BlurStyle.GLASS, LauncherThemes.BLUR_STYLE_DEFAULT)
        for (v in listOf(null, "", "Glass", "frosted")) assertEquals(BlurStyle.GLASS, BlurStyle.parse(v))
        assertEquals(BlurStyle.PLAIN, BlurStyle.parse("plain"))
    }

    @Test fun glassSpecIsSubtle() {
        val s = LauncherThemes.GLASS_BLUR
        assertTrue(s.saturation > 1f && s.tone >= 1f && s.grainAlpha > 0f && s.edgeAlpha > 0f && s.bloomStrength > 0f)
    }

    @Test fun providerRowMatchesTheKitWire() {
        val row = ThemeSyncWire.row("red", true, false, "custom_1", "import", BlurStyle.PLAIN)
        assertEquals(ThemeSyncWire.COLUMNS.size, row.size)
        val m = ThemeSyncWire.COLUMNS.zip(row.toList()).toMap()
        assertEquals("red", m["theme_id"]); assertEquals(1, m["shared"]); assertEquals(1, m["glass"]); assertEquals(0, m["shadow"])
        assertEquals("content://com.oni3xe.cybrlauncher.chromekit.theme/wallpaper/custom_1", m["wallpaper"])
        assertEquals("import", m["background"]); assertEquals("plain", m["blur_style"])
        assertEquals(ThemeProvider.AUTHORITY, ThemeSyncWire.AUTHORITY)
        val off = ThemeSyncWire.COLUMNS.zip(ThemeSyncWire.unsharedRow().toList()).toMap()
        assertEquals(0, off["shared"]); assertNull(off["theme_id"])
    }

    @Test fun shareIsOnForUntouchedInstalls() {
        assertTrue(Prefs.THEME_SHARE_DEFAULT)
    }
}
