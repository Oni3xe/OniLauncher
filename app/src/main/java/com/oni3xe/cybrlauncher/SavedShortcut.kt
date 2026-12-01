package com.oni3xe.cybrlauncher

import android.content.Context
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * An app shortcut saved by the launcher: one pinned to us by another app ("add to home screen"),
 * or one picked for a gesture. Stored as JSON, so a label or id may contain any character
 * (`|`, newlines, quotes). [userSerial] is the profile it belongs to
 * ([UserManager.getSerialNumberForUser]); null means the personal profile.
 */
data class SavedShortcut(val pkg: String, val id: String, val label: String, val userSerial: Long? = null) {

    /** Same shortcut, whatever its label. */
    fun sameAs(other: SavedShortcut) = pkg == other.pkg && id == other.id && userSerial == other.userSerial

    fun toJson(): JSONObject = JSONObject().apply {
        put("pkg", pkg)
        put("id", id)
        put("label", label)
        if (userSerial != null) put("user", userSerial)
    }

    /** The profile to start it in: the saved one if it still exists, otherwise the personal profile. */
    fun user(ctx: Context): UserHandle = userSerial?.let {
        try { ctx.getSystemService(UserManager::class.java)?.getUserForSerialNumber(it) } catch (_: Exception) { null }
    } ?: Process.myUserHandle()

    companion object {
        private const val GESTURE_PREFIX = "shortcut:"

        fun fromJson(o: JSONObject): SavedShortcut? {
            val pkg = o.optString("pkg")
            if (pkg.isEmpty()) return null
            return SavedShortcut(pkg, o.optString("id"), o.optString("label", "shortcut"),
                if (o.has("user")) o.optLong("user") else null)
        }

        /**
         * The old "pkg|id|label" form. Package names and the ids apps use don't contain `|`,
         * so everything after the second `|` is the label (labels could).
         */
        fun fromLegacy(entry: String): SavedShortcut? {
            val p = entry.split('|', limit = 3)
            if (p[0].isBlank()) return null
            return SavedShortcut(p[0], p.getOrElse(1) { "" }, p.getOrElse(2) { "shortcut" })
        }

        fun serialOf(ctx: Context, user: UserHandle?): Long? {
            if (user == null || user == Process.myUserHandle()) return null
            return try { ctx.getSystemService(UserManager::class.java)?.getSerialNumberForUser(user) } catch (_: Exception) { null }
                ?.takeIf { it >= 0 }
        }

        // --- the saved list (Prefs "pinned_shortcuts") ---

        /** Reads either the JSON array or the old newline-separated "pkg|id|label" lines. */
        fun decodeList(raw: String?): List<SavedShortcut> {
            if (raw.isNullOrBlank()) return emptyList()
            if (isJsonList(raw)) {
                return try {
                    val a = JSONArray(raw)
                    (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let(::fromJson) }
                } catch (_: JSONException) { emptyList() }
            }
            return raw.split('\n').filter { it.isNotBlank() }.mapNotNull(::fromLegacy)
        }

        fun isJsonList(raw: String) = raw.trimStart().startsWith("[")

        fun encodeList(list: List<SavedShortcut>): String =
            JSONArray().apply { list.forEach { put(it.toJson()) } }.toString()

        // --- gesture codes ---

        fun gestureCode(s: SavedShortcut) = GESTURE_PREFIX + s.toJson().toString()

        /** "shortcut:{json}", or the old "shortcut:pkg|id|label" that gestures saved before. */
        fun fromGestureCode(code: String): SavedShortcut? {
            if (!code.startsWith(GESTURE_PREFIX)) return null
            val rest = code.removePrefix(GESTURE_PREFIX)
            if (rest.trimStart().startsWith("{")) {
                return try { fromJson(JSONObject(rest)) } catch (_: JSONException) { null }
            }
            return fromLegacy(rest)
        }
    }
}
