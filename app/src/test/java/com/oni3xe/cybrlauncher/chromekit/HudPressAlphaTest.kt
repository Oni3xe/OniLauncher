package com.oni3xe.cybrlauncher.chromekit

import org.junit.Assert.assertEquals
import org.junit.Test

class HudPressAlphaTest {
    private val red = Tokens.Color.RED // opaque

    @Test fun fullAlphaKeepsColour() = assertEquals(red, HudPressDrawable.withAlpha(red, 255))

    @Test fun zeroAlphaIsTransparentWithSameRgb() =
        assertEquals(red and 0xFFFFFF, HudPressDrawable.withAlpha(red, 0))

    @Test fun halfAlphaHalvesOpaqueColour() =
        assertEquals(128, HudPressDrawable.withAlpha(red, 128) ushr 24)

    @Test fun alphaMultipliesIntoTranslucentColour() {
        val glow = (0x73 shl 24) or (red and 0xFFFFFF) // 45% red, like the press glow
        assertEquals(0x73 * 128 / 255, HudPressDrawable.withAlpha(glow, 128) ushr 24)
        assertEquals(red and 0xFFFFFF, HudPressDrawable.withAlpha(glow, 128) and 0xFFFFFF)
    }

    @Test fun outOfRangeAlphaIsClamped() {
        assertEquals(red, HudPressDrawable.withAlpha(red, 999))
        assertEquals(0, HudPressDrawable.withAlpha(red, -5) ushr 24)
    }
}
