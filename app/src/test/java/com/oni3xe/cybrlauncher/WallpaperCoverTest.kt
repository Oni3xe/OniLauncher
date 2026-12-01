package com.oni3xe.cybrlauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wallpaper sizing: decodes and imports cover the real screen instead of a 1080px cap. */
class WallpaperCoverTest {

    @Test fun sampleKeepsBothSidesAtLeastTheScreen() {
        // 4000x3000 landscape photo on a 1080x2400 portrait screen: half size would be 1500 tall < 2400
        assertEquals(1, WallpaperSize.coverSample(4000, 3000, 1080, 2400))
        // 4320x9600 (4x the screen): sample 4 gives exactly 1080x2400
        assertEquals(4, WallpaperSize.coverSample(4320, 9600, 1080, 2400))
        // Already smaller than the screen: never sampled down further
        assertEquals(1, WallpaperSize.coverSample(720, 1280, 1080, 2400))
        for ((w, h) in listOf(3000 to 4000, 6000 to 8000, 12000 to 9000, 2400 to 2400)) {
            val s = WallpaperSize.coverSample(w, h, 1080, 2400)
            assertTrue("$w x $h / $s", w / s >= 1080 && h / s >= 2400 || s == 1)
        }
    }

    @Test fun coverSizeIsExactNotPowerOfTwo() {
        // Portrait 3000x4000 photo, cover 1080x2400: height drives it, 1800x2400
        assertEquals(1800 to 2400, WallpaperSize.coverSize(3000, 4000, 1080, 2400, 4096))
        // Import (both orientations, 2400x2400): a landscape 4000x3000 becomes 3200x2400
        assertEquals(3200 to 2400, WallpaperSize.coverSize(4000, 3000, 2400, 2400, 4096))
        // Smaller than the screen: kept as it is, never upscaled
        assertEquals(800 to 600, WallpaperSize.coverSize(800, 600, 2400, 2400, 4096))
        // A panorama is capped at the 4096 longest side
        val (w, h) = WallpaperSize.coverSize(20000, 4000, 2400, 2400, WallpaperSize.IMPORT_MAX_SIDE)
        assertEquals(4096, w)
        assertEquals(819, h)
    }

    @Test fun noOldCaps() {
        val src = listOf("src/main/java/com/oni3xe/cybrlauncher/Wallpaper.kt", "app/src/main/java/com/oni3xe/cybrlauncher/Wallpaper.kt")
            .map { java.io.File(it) }.first { it.exists() }.readText()
        assertTrue(!src.contains("coerceIn(720, 1080)") && !src.contains("coerceIn(720, 1920)"))
    }
}
