package com.oni3xe.cybrlauncher.chromekit

import org.junit.Assert.assertEquals
import org.junit.Test

/** #21: a toggle row's value colour after the press latch must be the new value's, not the pre-tap one. */
class PressMemoTest {
    private val cyan = Tokens.Color.CYAN
    private val redDim = Tokens.Color.RED_DIM
    private val black = Tokens.Role.ON_FILL

    private class Label(var color: Int)

    @Test fun pressShowsBlackAndReleaseRestores() {
        val l = Label(cyan)
        val m = PressMemo<Int> { l.color = it }
        m.press(l.color, black)
        assertEquals(black, l.color)
        m.release()
        assertEquals(cyan, l.color)
    }

    @Test fun valueChangedDuringTheLatchSurvivesRelease() {
        // Tap [x] -> [ ]: the click (on release, still latched) repaints the value red.dim.
        val l = Label(cyan)
        val m = PressMemo<Int> { l.color = it }
        m.press(l.color, black)
        m.setResting(redDim)
        assertEquals("still black while latched", black, l.color)
        assertEquals(redDim, m.resting(l.color))
        m.release()
        assertEquals(redDim, l.color)
    }

    @Test fun setRestingWhenNotPressedAppliesNow() {
        val l = Label(cyan)
        val m = PressMemo<Int> { l.color = it }
        m.setResting(redDim)
        assertEquals(redDim, l.color)
        m.release() // no press: nothing to restore
        assertEquals(redDim, l.color)
    }

    @Test fun repeatedPressKeepsTheFirstSavedValue() {
        val l = Label(cyan)
        val m = PressMemo<Int> { l.color = it }
        m.press(l.color, black)
        m.press(l.color, black) // a second down while latched must not save black
        m.release()
        assertEquals(cyan, l.color)
    }
}
