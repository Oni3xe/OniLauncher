package com.oni3xe.cybrlauncher.chromekit.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Test

class LauncherThemesTest {
    @Test fun elevenThemesByCodeName() {
        assertEquals(
            listOf("KATANA", "PHANTOM", "EMBER", "ICEBREAKER", "SAKURA", "MATRIX", "NEON", "SODIUM", "GHOST", "NOMAD", "CHOPPER"),
            LauncherThemes.all.map { it.label },
        )
    }

    @Test fun defaultIsKatana() {
        assertEquals("red", LauncherThemes.DEFAULT_ID)
        assertEquals("KATANA", LauncherThemes.default.label)
    }

    @Test fun unknownIdsFallBackToTheDefault() {
        assertSame(LauncherThemes.default, LauncherThemes.byId(null))
        assertSame(LauncherThemes.default, LauncherThemes.byId("no-such-theme"))
        assertEquals("NEON", LauncherThemes.byId("cyan").label)
    }

    @Test fun idsAreUniqueAndCodeNamesNameTheWallpapers() {
        assertEquals(11, LauncherThemes.all.map { it.id }.toSet().size)
        LauncherThemes.all.forEach { assertEquals(it.label.lowercase(), it.codename) }
    }

    @Test fun glassAndShadowDefaultOff() {
        assertFalse(LauncherThemes.GLASS_DEFAULT)
        assertFalse(LauncherThemes.SHADOW_DEFAULT)
    }

    @Test fun panelCutIsTenDp() {
        assertEquals(10f, LauncherThemes.PANEL_CHAMFER_DP, 0f)
    }
}
