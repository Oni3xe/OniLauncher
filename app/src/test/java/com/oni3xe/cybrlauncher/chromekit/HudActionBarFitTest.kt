package com.oni3xe.cybrlauncher.chromekit

import org.junit.Assert.assertEquals
import org.junit.Test

/** The standard's capacity table, in dp (slots 104, menu 72, gaps 8, gutters 12 each side). */
class HudActionBarFitTest {
    private fun fit(n: Int, screenDp: Int, forceMenu: Boolean = false) =
        HudActionBar.fit(List(n) { 104 }, 72, 8, screenDp - 24, forceMenu)

    @Test fun noOverflowCapacity() {
        assertEquals(3, fit(3, 360)); assertEquals(3, fit(3, 411))
        assertEquals(4, fit(4, 480)); assertEquals(5, fit(5, 600))
    }

    @Test fun overflowCapacity() {
        assertEquals(2, fit(9, 360)); assertEquals(2, fit(9, 411))
        assertEquals(3, fit(9, 480)); assertEquals(4, fit(9, 600))
    }

    @Test fun settingsBarIsBackPlusMenu() = assertEquals(1, fit(1, 320, forceMenu = true))

    @Test fun wideLabelTakesMoreRoomButNeverWraps() =
        assertEquals(1, HudActionBar.fit(listOf(200, 104, 104), 72, 8, 336, false))
}
