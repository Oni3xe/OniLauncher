package com.oni3xe.cybrlauncher

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.oni3xe.chromekit.theme.ButtonSize
import com.oni3xe.chromekit.theme.ButtonStyle
import com.oni3xe.chromekit.views.ThemeSyncWire
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The choice is stored, the unstored default is Segmented, and the provider row carries the ids. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class ButtonStylePrefsTest {
    private fun context(): Context = ApplicationProvider.getApplicationContext()

    private fun prefs() = context().getSharedPreferences("launcher_prefs", Context.MODE_PRIVATE)

    private fun columns(row: Array<Any?>) = ThemeSyncWire.COLUMNS.zip(row.toList()).toMap()

    @Test fun unstoredDefaultIsSegmentedAndAStoredChoiceIsWhatGetsPublished() {
        val c = context()
        assertFalse(prefs().contains("button_style"))
        assertFalse(prefs().contains("button_size"))
        assertEquals(ButtonStyle.Segmented, Prefs.buttonStyle(c))
        assertEquals(ButtonSize.Regular, Prefs.buttonSize(c))
        val fresh = columns(ThemeProvider.publishedRow(c))
        assertEquals(1, fresh["shared"])
        assertEquals("segmented", fresh["button_style"])
        assertEquals("regular", fresh["button_size"])

        Prefs.setButtonStyle(c, ButtonStyle.Terminal)
        Prefs.setButtonSize(c, ButtonSize.Compact)
        assertEquals("terminal", prefs().getString("button_style", null))
        assertEquals("compact", prefs().getString("button_size", null))
        assertEquals(ButtonStyle.Terminal, Prefs.buttonStyle(c))
        assertEquals(ButtonSize.Compact, Prefs.buttonSize(c))
        val stored = columns(ThemeProvider.publishedRow(c))
        assertEquals("terminal", stored["button_style"])
        assertEquals("compact", stored["button_size"])

        prefs().edit().putString("button_style", "neon").putString("button_size", "huge").commit()
        val unknown = columns(ThemeProvider.publishedRow(c))
        assertEquals(ButtonStyle.Classic, Prefs.buttonStyle(c))
        assertEquals(ButtonSize.Regular, Prefs.buttonSize(c))
        assertEquals("classic", unknown["button_style"])
        assertEquals("regular", unknown["button_size"])
    }

    @Test fun eachStyleAndSizeRoundTripsOntoTheRow() {
        val c = context()
        for (style in ButtonStyle.entries) for (size in ButtonSize.entries) {
            Prefs.setButtonStyle(c, style)
            Prefs.setButtonSize(c, size)
            val row = columns(ThemeProvider.publishedRow(c))
            assertEquals(style.id, row[ThemeSyncWire.COLUMN_BUTTON_STYLE])
            assertEquals(size.id, row[ThemeSyncWire.COLUMN_BUTTON_SIZE])
        }
    }
}
