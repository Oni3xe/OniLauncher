package com.oni3xe.cybrlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** One bundled wallpaper per theme, the same with or without glass. */
class ThemeWallpaperTest {
    private fun file(path: String) = listOf(File(path), File("app/$path")).first { it.exists() }

    private val themes = listOf("katana", "phantom", "ember", "icebreaker", "sakura", "matrix", "neon", "sodium", "ghost", "nomad", "chopper")

    @Test fun everyThemeHasItsOwnWallpaper() {
        val dir = file("src/main/res/drawable-nodpi")
        val names = dir.listFiles()!!.map { it.name }.filter { it.startsWith("wp_") }.sorted()
        assertEquals(themes.map { "wp_$it.webp" }.sorted(), names)
        val src = file("src/main/java/com/oni3xe/cybrlauncher/Wallpaper.kt").readText()
        for (t in themes) assertTrue(t, src.contains("R.drawable.wp_$t"))
    }

    @Test fun glassNoLongerPicksADifferentFile() {
        val src = file("src/main/java/com/oni3xe/cybrlauncher/Wallpaper.kt").readText() +
            file("src/main/java/com/oni3xe/cybrlauncher/ThemeProvider.kt").readText()
        assertTrue(src.contains("fun defaultRes(theme: LauncherThemeInfo): Int"))
        assertFalse(src.contains("_tower") || src.contains("_glow"))
    }
}
