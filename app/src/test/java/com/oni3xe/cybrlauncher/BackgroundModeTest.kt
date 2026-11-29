package com.oni3xe.cybrlauncher

import org.junit.Assert.assertEquals
import org.junit.Test

class BackgroundModeTest {
    @Test fun migrationKeepsAnImportedPhotoAndMovesEverythingElseToTheDefaultWallpaper() {
        assertEquals(WallpaperModes.CUSTOM, WallpaperModes.migrated(WallpaperModes.CUSTOM, customExists = true))
        assertEquals(WallpaperModes.DEFAULT, WallpaperModes.migrated(WallpaperModes.CUSTOM, customExists = false))
        assertEquals(WallpaperModes.DEFAULT, WallpaperModes.migrated(WallpaperModes.NONE, customExists = true))
        assertEquals(WallpaperModes.DEFAULT, WallpaperModes.migrated(WallpaperModes.DEFAULT, customExists = false))
        assertEquals(WallpaperModes.DEFAULT, WallpaperModes.migrated(null, customExists = false))
    }

    @Test fun sharedModeUsesTheKitContractValues() {
        assertEquals("none", WallpaperModes.share(WallpaperModes.NONE, false))
        assertEquals("theme", WallpaperModes.share(WallpaperModes.THEME, false))
        assertEquals("default", WallpaperModes.share(WallpaperModes.DEFAULT, true))
        assertEquals("import", WallpaperModes.share(WallpaperModes.CUSTOM, true))
        // An imported photo that's gone shows the default wallpaper, so that's what is shared
        assertEquals("default", WallpaperModes.share(WallpaperModes.CUSTOM, false))
        assertEquals("default", WallpaperModes.share("bogus", false))
    }

    @Test fun fourModes() {
        assertEquals(listOf("none", "theme", "default", "custom"), WallpaperModes.ALL)
    }
}
