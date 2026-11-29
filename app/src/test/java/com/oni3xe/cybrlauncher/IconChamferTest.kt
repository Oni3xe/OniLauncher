package com.oni3xe.cybrlauncher

import com.oni3xe.cybrlauncher.chromekit.Tokens
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.sqrt

class IconChamferTest {
    @Test fun chamferIsTheTokenSize() = assertEquals(6f, Tokens.Shape.CHAMFER_DP)

    @Test fun ltrCutsTopLeftAndBottomRightAt45Degrees() {
        val p = IconChamfer.corners(0f, 0f, 48f, 48f, 6f, rtl = false)
        assertArrayEquals(floatArrayOf(6f, 0f, 48f, 0f, 48f, 42f, 42f, 48f, 0f, 48f, 0f, 6f), p, 0f)
    }

    @Test fun rtlCutsTopRightAndBottomLeft() {
        val p = IconChamfer.corners(10f, 20f, 58f, 68f, 6f, rtl = true)
        assertArrayEquals(floatArrayOf(10f, 20f, 52f, 20f, 58f, 26f, 58f, 68f, 16f, 68f, 10f, 62f), p, 0f)
    }

    @Test fun cutNeverExceedsHalfTheIcon() {
        val p = IconChamfer.corners(0f, 0f, 8f, 8f, 6f, rtl = false)
        assertEquals(4f, p[0]); assertEquals(4f, p[11])
    }

    @Test fun insetCutKeepsTheCutLineParallelAtTheSameDistance() {
        // Cut line x + y = 2i + c(i); its distance from the outer line must equal the inset i.
        val c = 12f
        for (i in listOf(0f, 1f, 2.5f)) {
            val ci = IconChamfer.insetCut(c, i)
            assertEquals(i, (2 * i + ci - c) / sqrt(2f), 1e-4f)
        }
        assertEquals(0f, IconChamfer.insetCut(1f, 10f))
    }
}
