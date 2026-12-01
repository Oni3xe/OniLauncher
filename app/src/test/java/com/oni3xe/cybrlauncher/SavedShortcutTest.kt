package com.oni3xe.cybrlauncher

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException

/** Saved shortcuts: JSON storage, the one-time migration from "pkg|id|label", and odd labels. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class SavedShortcutTest {

    private lateinit var ctx: Context
    private val prefs get() = ctx.getSharedPreferences("launcher_prefs", Context.MODE_PRIVATE)

    @Before fun setUp() {
        ctx = ApplicationProvider.getApplicationContext()
        prefs.edit().clear().commit()
    }

    @Test fun legacyLinesMigrateToJsonOnce() {
        prefs.edit().putString("pinned_shortcuts", "com.a|id1|open chat\ncom.b|id2|scan | pay\n\n").commit()
        val list = Prefs.pinnedShortcuts(ctx)
        assertEquals(listOf(SavedShortcut("com.a", "id1", "open chat"), SavedShortcut("com.b", "id2", "scan | pay")), list)
        val raw = prefs.getString("pinned_shortcuts", "")!!
        assertTrue("rewritten as JSON: $raw", raw.startsWith("["))
        assertEquals(list, Prefs.pinnedShortcuts(ctx))
    }

    @Test fun pipesNewlinesAndQuotesRoundTrip() {
        val s = SavedShortcut("com.example", "id|with|pipes", "line one\nline \"two\" | three", userSerial = 10L)
        Prefs.addPinnedShortcut(ctx, s)
        Prefs.addPinnedShortcut(ctx, SavedShortcut("com.other", "x", "plain"))
        assertEquals(listOf(s, SavedShortcut("com.other", "x", "plain")), Prefs.pinnedShortcuts(ctx))
        assertEquals(s, SavedShortcut.fromGestureCode(SavedShortcut.gestureCode(s)))
    }

    @Test fun addReplacesTheSameShortcutAndRemoveDropsIt() {
        Prefs.addPinnedShortcut(ctx, SavedShortcut("com.a", "id1", "old"))
        Prefs.addPinnedShortcut(ctx, SavedShortcut("com.a", "id1", "new"))
        Prefs.addPinnedShortcut(ctx, SavedShortcut("com.a", "id1", "work", userSerial = 11L))
        assertEquals(listOf(SavedShortcut("com.a", "id1", "new"), SavedShortcut("com.a", "id1", "work", 11L)), Prefs.pinnedShortcuts(ctx))
        Prefs.removePinnedShortcut(ctx, SavedShortcut("com.a", "id1", "new"))
        assertEquals(listOf(SavedShortcut("com.a", "id1", "work", 11L)), Prefs.pinnedShortcuts(ctx))
    }

    @Test fun oldGestureCodesStillRead() {
        assertEquals(SavedShortcut("com.a", "id1", "pay | scan"), SavedShortcut.fromGestureCode("shortcut:com.a|id1|pay | scan"))
        assertEquals(SavedShortcut("com.a", "id1", "shortcut"), SavedShortcut.fromGestureCode("shortcut:com.a|id1"))
        assertNull(SavedShortcut.fromGestureCode("shortcut:"))
        assertNull(SavedShortcut.fromGestureCode("shortcut:{broken"))
        assertNull(SavedShortcut.fromGestureCode("app:com.a"))
    }

    @Test fun gestureLabelAndPersonalProfile() {
        val code = GestureActions.shortcut(SavedShortcut("com.nope", "id", "a | b"))
        assertTrue(GestureActions.label(ctx, code).endsWith(" · a | b"))
        assertEquals(android.os.Process.myUserHandle(), SavedShortcut("com.a", "id", "x").user(ctx))
        assertNull(SavedShortcut.serialOf(ctx, android.os.Process.myUserHandle()))
    }

    @Test fun corruptJsonListReadsEmpty() {
        prefs.edit().putString("pinned_shortcuts", "[{\"pkg\":").commit()
        assertEquals(emptyList<SavedShortcut>(), Prefs.pinnedShortcuts(ctx))
    }

    @Test fun wallpaperCopyIsCapped() {
        val out = ByteArrayOutputStream()
        Wallpaper.copyCapped(ByteArrayInputStream(ByteArray(1000)), out, 1000)
        assertEquals(1000, out.size())
        val failed = try { Wallpaper.copyCapped(ByteArrayInputStream(ByteArray(1001)), ByteArrayOutputStream(), 1000); false }
            catch (_: IOException) { true }
        assertTrue(failed)
        assertEquals(50L * 1024 * 1024, Wallpaper.MAX_IMPORT_BYTES)
    }
}
