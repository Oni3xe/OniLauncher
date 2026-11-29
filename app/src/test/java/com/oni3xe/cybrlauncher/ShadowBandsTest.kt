package com.oni3xe.cybrlauncher

import com.oni3xe.cybrlauncher.chromekit.theme.LauncherThemes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShadowBandsTest {
    @Test fun shadowOffDrawsNothingInEveryTheme() {
        // Glass doesn't enter into it: with Shadow off a frame draws no glow at all
        for (t in LauncherThemes.all) for (allow in listOf(true, false)) {
            assertEquals(t.id, 0, ShadowBands.forFrame(t, shadowOn = false, allowShadow = allow, density = 3f).size)
        }
    }

    @Test fun framesWithoutRoomNeverGlow() {
        for (t in LauncherThemes.all) assertEquals(t.id, 0, ShadowBands.forFrame(t, shadowOn = true, allowShadow = false, density = 3f).size)
    }

    @Test fun shadowOnGlowsInEveryTheme() {
        for (t in LauncherThemes.all) assertTrue(t.id, ShadowBands.forFrame(t, shadowOn = true, allowShadow = true, density = 3f).isNotEmpty())
    }

    @Test fun bandsAreAtMostOnePixelAndTouch() {
        for (density in listOf(1f, 2f, 2.75f, 3.5f)) {
            val b = ShadowBands.forFrame(LauncherThemes.default, true, true, density)
            for (i in b.indices step 3) assertTrue(b[i + 1] <= 1f + 1e-4f)
            for (i in 3 until b.size step 3) assertEquals(b[i - 3] + b[i - 2] / 2f + b[i + 1] / 2f, b[i], 1e-3f)
        }
    }

    @Test fun alphaFadesSmoothlyToZero() {
        // No edge band: the fade starts at alpha right at the frame and eases to 0
        for (theme in LauncherThemes.all) {
            val b = ShadowBands.forFrame(theme, true, true, 3f)
            assertTrue(theme.id, b[2] > 0.4f)
            for (i in 5 until b.size step 3) {
                assertTrue(b[i] <= b[i - 3] + 1e-6f)
                assertTrue(b[i - 3] - b[i] < 0.04f)
            }
            assertTrue(b[b.size - 1] < 0.02f)
        }
    }

    @Test fun glowRoomIsTheSameInEveryTheme() {
        // Panels sit at the same distance from the edges whatever the theme, glass or Shadow
        val room = ChamferedFrame.SHADOW_ROOM_DP
        assertEquals(8f, room, 0f)
        // Past the room only the faint tail of the fade is left (it may be clipped)
        for (t in LauncherThemes.all) {
            val b = ShadowBands.forFrame(t, true, true, 1f)
            for (i in b.indices step 3) if (b[i] > room) assertTrue(t.id, b[i + 2] < 0.03f)
        }
    }

    @Test fun screenFrameGlowMirrorsTheKitInward() {
        // chromekit screenFrameShadowBands(): the panel fade moved inside the frame line
        for (t in LauncherThemes.all) {
            val out = ShadowBands.forFrame(t, true, true, 3f)
            val inward = ShadowBands.inward(out, 1.5f)
            assertEquals(out.size, inward.size)
            for (i in out.indices step 3) {
                assertEquals(-(1.5f + out[i]), inward[i], 1e-4f)
                assertTrue(inward[i] < 0f)
                assertEquals(out[i + 2], inward[i + 2], 0f)
            }
            assertEquals(0, ShadowBands.inward(ShadowBands.forFrame(t, false, true, 3f), 1.5f).size)
        }
    }
}
