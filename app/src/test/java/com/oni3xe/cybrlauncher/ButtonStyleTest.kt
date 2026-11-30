package com.oni3xe.cybrlauncher

import com.oni3xe.chromekit.theme.ButtonSize
import com.oni3xe.chromekit.theme.ButtonStyle
import com.oni3xe.chromekit.views.BlurStyle
import com.oni3xe.chromekit.views.ThemeSyncWire
import com.oni3xe.cybrlauncher.chromekit.ButtonChrome
import com.oni3xe.cybrlauncher.chromekit.ButtonChrome.SegmentPlace
import org.junit.Assert.assertEquals
import org.junit.Test

/** Unstored launcher default, kit fallbacks, and the face each style draws. No device. */
class ButtonStyleTest {
    @Test fun launcherDefaultIsSegmentedRegular() {
        assertEquals(ButtonStyle.Segmented, Prefs.BUTTON_STYLE_DEFAULT)
        assertEquals(ButtonSize.Regular, Prefs.BUTTON_SIZE_DEFAULT)
        assertEquals(ButtonStyle.Segmented, Prefs.buttonStyleOf(null))
        assertEquals(ButtonSize.Regular, Prefs.buttonSizeOf(null))
    }

    @Test fun aStoredIdWinsAndAnUnknownIdIsTheKitFallback() {
        assertEquals(ButtonStyle.Classic, Prefs.buttonStyleOf("classic"))
        assertEquals(ButtonStyle.Terminal, Prefs.buttonStyleOf("terminal"))
        assertEquals(ButtonStyle.Segmented, Prefs.buttonStyleOf("segmented"))
        assertEquals(ButtonStyle.Classic, Prefs.buttonStyleOf("neon"))
        assertEquals(ButtonStyle.Classic, Prefs.buttonStyleOf(""))
        assertEquals(ButtonSize.Regular, Prefs.buttonSizeOf("regular"))
        assertEquals(ButtonSize.Compact, Prefs.buttonSizeOf("compact"))
        assertEquals(ButtonSize.Regular, Prefs.buttonSizeOf("huge"))
    }

    @Test fun facesMatchTheKit() {
        assertEquals("[ RUN ]", ButtonChrome.face(ButtonStyle.Classic, "run"))
        assertEquals("> RUN", ButtonChrome.face(ButtonStyle.Terminal, "run"))
        assertEquals("RUN", ButtonChrome.face(ButtonStyle.Segmented, "Run"))
        assertEquals("[ ! DELETE ]", ButtonChrome.face(ButtonStyle.Classic, "delete", destructive = true))
        assertEquals("> ! DELETE", ButtonChrome.face(ButtonStyle.Terminal, "delete", destructive = true))
        assertEquals("! DELETE", ButtonChrome.face(ButtonStyle.Segmented, "delete", destructive = true))
    }

    @Test fun chromeSizesMatchTheKitTokens() {
        assertEquals(40f, ButtonChrome.visualHeightDp(ButtonSize.Regular), 0f)
        assertEquals(28f, ButtonChrome.visualHeightDp(ButtonSize.Compact), 0f)
        assertEquals(12, ButtonChrome.paddingHDp(ButtonSize.Regular))
        assertEquals(8, ButtonChrome.paddingHDp(ButtonSize.Compact))
        assertEquals(6f, ButtonChrome.cutDp(ButtonSize.Regular), 0f)
        assertEquals(4f, ButtonChrome.cutDp(ButtonSize.Compact), 0f)
    }

    @Test fun aSegmentedRowKeepsCutsOnlyOnTheOuterEnds() {
        assertEquals(SegmentPlace.ONLY, ButtonChrome.segmentPlace(0, 1))
        assertEquals(SegmentPlace.FIRST, ButtonChrome.segmentPlace(0, 3))
        assertEquals(SegmentPlace.MIDDLE, ButtonChrome.segmentPlace(1, 3))
        assertEquals(SegmentPlace.LAST, ButtonChrome.segmentPlace(2, 3))
        val both = ButtonChrome.segmentCorners(100f, 40f, 6f, SegmentPlace.ONLY, rtl = false)
        assertEquals(6f, both[0], 0f)
        assertEquals(6f, both[11], 0f)
        val first = ButtonChrome.segmentCorners(100f, 40f, 6f, SegmentPlace.FIRST, rtl = false)
        assertEquals(6f, first[0], 0f) // top-start cut stays
        assertEquals(100f, first[4], 0f) // bottom-end corner is square
        assertEquals(40f, first[5], 0f)
        val last = ButtonChrome.segmentCorners(100f, 40f, 6f, SegmentPlace.LAST, rtl = false)
        assertEquals(0f, last[0], 0f) // top-start corner is square
        assertEquals(0f, last[1], 0f)
        assertEquals(94f, last[6], 0f) // bottom-end cut stays
        val mid = ButtonChrome.segmentCorners(100f, 40f, 6f, SegmentPlace.MIDDLE, rtl = false)
        assertEquals(0f, mid[0], 0f)
        assertEquals(0f, mid[11], 0f)
    }

    @Test fun publishedIdsSitOnTheExistingRow() {
        for (style in ButtonStyle.entries) for (size in ButtonSize.entries) {
            val row = ThemeSyncWire.row("red", true, false, "katana_glow", "default", BlurStyle.GLASS, style, size)
            val m = ThemeSyncWire.COLUMNS.zip(row.toList()).toMap()
            assertEquals(style.id, m[ThemeSyncWire.COLUMN_BUTTON_STYLE])
            assertEquals(size.id, m[ThemeSyncWire.COLUMN_BUTTON_SIZE])
            assertEquals("button_style", ThemeSyncWire.COLUMNS[7])
            assertEquals("button_size", ThemeSyncWire.COLUMNS[8])
        }
        val omitted = ThemeSyncWire.COLUMNS.zip(
            ThemeSyncWire.row("red", false, false, null, "default", BlurStyle.GLASS).toList(),
        ).toMap()
        assertEquals("classic", omitted["button_style"])
        assertEquals("regular", omitted["button_size"])
    }
}
