package com.oni3xe.cybrlauncher

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class PanelCutTest {
    private fun corners(rtl: Boolean = false, c: Float = 10f, offset: Float = 0f) =
        PanelCut.corners(0f, 0f, 100f, 50f, c, rtl, offset)

    @Test fun cutsTopStartAndBottomEnd() {
        assertArrayEquals(floatArrayOf(10f, 0f, 100f, 0f, 100f, 40f, 90f, 50f, 0f, 50f, 0f, 10f), corners(), 0f)
    }

    @Test fun mirrorsInRtl() {
        // Top-start is the top-right corner and bottom-end the bottom-left in RTL
        assertArrayEquals(floatArrayOf(0f, 0f, 90f, 0f, 100f, 10f, 100f, 50f, 10f, 50f, 0f, 40f), corners(rtl = true), 0f)
    }

    @Test fun sixDpItemsGetBothCutsToo() {
        assertArrayEquals(floatArrayOf(6f, 0f, 100f, 0f, 100f, 44f, 94f, 50f, 0f, 50f, 0f, 6f), corners(c = 6f), 0f)
    }

    @Test fun matchesTheKitOutline() {
        // chromekit opposingChamferOutline(100, 50, 10, 0, ltr), the same points in the same order
        assertArrayEquals(floatArrayOf(10f, 0f, 100f, 0f, 100f, 40f, 90f, 50f, 0f, 50f, 0f, 10f), corners(c = 10f), 0f)
    }

    @Test fun cutNeverExceedsHalfTheShortSide() {
        val p = corners(c = 500f)
        assertEquals(25f, p[0], 0f)
        assertEquals(25f, p[11], 0f)
    }

    @Test fun zeroCutIsARectangle() {
        val p = corners(c = 0f)
        assertEquals(0f, p[0], 0f)
        assertEquals(0f, p[11], 0f)
    }

    @Test fun outlineOffsetKeepsTheDiagonalParallel() {
        // An outline [offset] outside the frame: the cut grows by (2 - sqrt 2) x offset so both lines stay 45°
        val p = corners(offset = 4f)
        assertEquals(-4f, p[1], 0f)
        assertEquals(10f + 0.5858f * 4f - 4f, p[0], 0.01f)
        assertEquals(p[4] - p[6], p[7] - p[5], 0.001f)
    }
}
