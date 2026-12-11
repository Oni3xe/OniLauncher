package com.oni3xe.cybrlauncher

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.UriMatcher
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Binder
import android.os.ParcelFileDescriptor
import android.os.Process
import com.oni3xe.cybrlauncher.chromekit.theme.ActiveTheme
import com.oni3xe.chromekit.views.ThemeSyncWire
import java.io.File
import java.io.FileNotFoundException

/**
 * The launcher's read-only theme provider for the other Oni apps, per chromekit's
 * `LauncherThemeContract` (authority `com.oni3xe.cybrlauncher.chromekit.theme`):
 *
 * - `content://<authority>/theme`: one row: `theme_id` (String), `shared` (1/0), `glass` (1/0),
 *   `shadow` (1/0), `wallpaper` (`content://<authority>/wallpaper/<id>` or null), `background` (none / theme / default / import), `blur_style` (plain / glass),
 *   `button_style` (`classic` / `terminal` / `segmented`) and `button_size` (`regular` / `compact`).
 *   The glitch effect is launcher-only and never shared. While "apply this
 *   theme to other Oni apps" is off the row is `shared` = 0 with nothing else filled in.
 *   With sharing on, the button columns are the resolved choice (Segmented / Regular when nothing is stored).
 * - `content://<authority>/wallpaper/<id>`: the current wallpaper, read-only, only while shared and
 *   only for the id the theme row names. A bundled theme wallpaper is served to anyone; the user's
 *   own photo only to apps signed with the launcher's key or on the Oni app (package, cert)
 *   allowlist in [ThemeCallerTrust], since it is personal.
 *
 * Exported with no permission (the client pins this package and its signing cert instead). No
 * insert, update, delete or write-mode open: every write fails.
 */
class ThemeProvider : ContentProvider() {

    override fun onCreate(): Boolean = true

    private fun ctx(): Context = context ?: throw IllegalStateException("no context")

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? {
        if (MATCHER.match(uri) != THEME) return null
        val c = ctx()
        // Columns and row layout from chromekit's ThemeSyncWire, the same definition the apps parse
        val cursor = MatrixCursor(ThemeSyncWire.COLUMNS, 1)
        cursor.addRow(publishedRow(c))
        cursor.setNotificationUri(c.contentResolver, uri)
        return cursor
    }

    override fun getType(uri: Uri): String? = when (MATCHER.match(uri)) {
        THEME -> "vnd.android.cursor.item/vnd.$AUTHORITY.theme"
        WALLPAPER -> "image/webp"
        else -> null
    }

    override fun openAssetFile(uri: Uri, mode: String): AssetFileDescriptor? {
        if (mode != "r") throw SecurityException("read-only")
        if (MATCHER.match(uri) != WALLPAPER) throw FileNotFoundException(uri.toString())
        val c = ctx()
        Palette.ensureLoaded(c)
        ActiveTheme.load(c)
        val id = uri.lastPathSegment ?: throw FileNotFoundException(uri.toString())
        if (!Prefs.themeShare(c) || !ID.matches(id) || id != Wallpaper.shareId(c)) throw FileNotFoundException(uri.toString())
        if (id.startsWith("custom_")) {
            if (!callerMayReadPhoto(c)) throw FileNotFoundException(uri.toString())
            val f: File = Wallpaper.customFile(c)
            val pfd = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
            return AssetFileDescriptor(pfd, 0, AssetFileDescriptor.UNKNOWN_LENGTH)
        }
        val res = Wallpaper.defaultRes(ActiveTheme.theme)
        return c.resources.openRawResourceFd(res) ?: throw FileNotFoundException(uri.toString())
    }

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor? =
        openAssetFile(uri, mode)?.parcelFileDescriptor

    /**
     * The user's own photo goes only to the launcher's own key (checked by the system) or to an Oni
     * app on the (package, cert) allowlist; see [ThemeCallerTrust]. The caller is the binder uid.
     */
    private fun callerMayReadPhoto(c: Context): Boolean {
        val uid = Binder.getCallingUid()
        return uid == Process.myUid() || ThemeCallerTrust.callerSharesKey(c, uid) || ThemeCallerTrust.callerAllowed(c, uid)
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException("read-only")
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("read-only")
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("read-only")

    companion object {
        // chromekit ThemeSyncWire (what LauncherThemeContract aliases)
        const val AUTHORITY = ThemeSyncWire.AUTHORITY
        const val PATH = ThemeSyncWire.PATH
        const val WALLPAPER_PATH = ThemeSyncWire.WALLPAPER_PATH
        private val ID = ThemeSyncWire.WALLPAPER_ID

        private const val THEME = 1
        private const val WALLPAPER = 2
        private val MATCHER = UriMatcher(UriMatcher.NO_MATCH).apply {
            addURI(AUTHORITY, PATH, THEME)
            addURI(AUTHORITY, "$WALLPAPER_PATH/*", WALLPAPER)
        }

        val THEME_URI: Uri get() = Uri.parse("content://$AUTHORITY/$PATH")

        /**
         * The one theme row. Sharing off is [ThemeSyncWire.unsharedRow]. Sharing on passes the
         * resolved button style and size, so an untouched install publishes `segmented` / `regular`.
         */
        fun publishedRow(c: Context): Array<Any?> {
            Palette.ensureLoaded(c)
            ActiveTheme.load(c)
            if (!Prefs.themeShare(c)) return ThemeSyncWire.unsharedRow()
            return ThemeSyncWire.row(
                ActiveTheme.theme.id, ActiveTheme.glass, ActiveTheme.shadow, Wallpaper.shareId(c),
                Wallpaper.shareMode(c), ActiveTheme.blurStyle,
                ActiveTheme.buttonStyle, ActiveTheme.buttonSize,
            )
        }

        /** Tells readers (the other Oni apps' observers) that the shared look changed. */
        fun notifyChanged(c: Context) {
            runCatching { c.contentResolver.notifyChange(THEME_URI, null) }
        }
    }
}
