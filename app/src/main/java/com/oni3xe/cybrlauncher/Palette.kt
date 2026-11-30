package com.oni3xe.cybrlauncher

import android.app.Activity
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import androidx.core.view.WindowCompat
import androidx.recyclerview.widget.RecyclerView
import com.oni3xe.cybrlauncher.chromekit.HudPress
import com.oni3xe.cybrlauncher.chromekit.Tokens
import com.oni3xe.cybrlauncher.chromekit.theme.ActiveTheme
import com.oni3xe.cybrlauncher.chromekit.theme.ThemeColor

/**
 * One runtime palette for the whole UI, from the active chromekit theme ([ActiveTheme]: one of the
 * 11 themes, plus glass). There are no user colour slots any more (chromekit 1.2); the old
 * `color_<slot>` prefs are cleared once by [Prefs.migrateToChromekit12].
 *
 * Views painted from XML are recognised by role: the old palette sentinels (res/values/colors.xml)
 * and the chromekit token colours (@color/cybr_*, which are KATANA), and repainted in the active
 * theme's colour for that role.
 */
object Palette {

    data class Colors(
        val background: Int,
        val foreground: Int,
        val muted: Int,
        val accent: Int,
        val border: Int,
        val text: Int,
        val textSoft: Int,
        val mid: Int,
        val dim: Int,
        val dialogBorder: Int,
        val searchBg: Int,
        val press: Int,
        val highlight: Int,
        val ripple: Int,
        val edge: Int,
        val important: Int,
        val option: Int,
        val clock: Int,
        val task: Int,
        val taskDone: Int,
    ) {
        val faint: Int get() = muted
    }

    // Role sentinels baked into the XML layouts (res/values/colors.xml), used only to recognise which
    // role a view had; they never render. Views that used white now carry an explicit role tag
    // (<tag android:id="@id/tag_color_text" android:value="fg" />) and a token colour instead.
    private val XML_BG = 0xFF000000.toInt()
    private val XML_FG = 0xFFFFFFFF.toInt()
    private val XML_MUTED = 0xFF808080.toInt()
    private val XML_ACCENT = 0xFF4488FF.toInt()
    private val XML_BORDER = 0xFF222222.toInt()
    private val XML_TEXT = 0xFFCCCCCC.toInt()
    private val XML_SOFT = 0xFFBBBBBB.toInt()
    private val XML_MID = 0xFF666666.toInt()
    private val XML_DIM = 0xFF888888.toInt()
    private val XML_DIALOG_BORDER = 0xFF444444.toInt()
    private val XML_SEARCH = 0xFF0D0D0D.toInt()
    private val XML_OPTION = 0xFFDDDDDD.toInt()
    private const val IMPORTANT = 0xFFFF4444.toInt()

    /** Role names for explicit <tag> roles in XML layouts. */
    private val ROLE_NAMES = mapOf(
        "bg" to 0, "fg" to 1, "muted" to 2, "accent" to 3, "border" to 4, "text" to 5, "soft" to 6,
        "mid" to 7, "dim" to 8, "dialog_border" to 9, "search" to 10, "option" to 11, "important" to 12,
        "clock" to 14,
    )

    private var cached: Colors? = null
    private var cachedKey: Int = -1

    fun of(ctx: Context): Colors {
        ensureLoaded(ctx)
        val key = ActiveTheme.version
        cached?.let { if (cachedKey == key) return it }
        val colors = derive()
        cached = colors
        cachedKey = key
        return colors
    }

    fun clearCache() { cached = null; cachedKey = -1 }

    @Volatile private var loaded = false

    /** Runs the one-time chromekit 1.2 migration and loads the theme, once per process. */
    fun ensureLoaded(ctx: Context) {
        if (loaded) return
        Prefs.applyFreshInstallDefaults(ctx)
        Prefs.migrateToChromekit12(ctx)
        ActiveTheme.load(ctx)
        loaded = true
    }

    /**
     * The roles the old colour slots had, now from the theme: the app list, accent, clock and
     * nav options in the primary, muted and completed tasks in the secondary, frames in red.dim.
     */
    private fun derive(): Colors = Colors(
        background = ThemeColor.BG,
        foreground = ThemeColor.RED,
        muted = ThemeColor.CYAN,
        accent = ThemeColor.RED,
        border = ThemeColor.RED_DIM,
        text = ThemeColor.TEXT,
        textSoft = ThemeColor.TEXT_MUTED,
        mid = ThemeColor.CYAN_DIM,
        dim = ThemeColor.CYAN,
        dialogBorder = ThemeColor.RED,
        searchBg = ThemeColor.SURFACE_1,
        // Pressed: solid primary (bg label, latched); selected: secondary on its deep; decay: primary deep
        press = ThemeColor.RED,
        highlight = ThemeColor.CYAN_DEEP,
        ripple = ThemeColor.RED_DEEP,
        edge = ThemeColor.RED_DEEP,
        // Important todos are warnings: the primary with a "! " prefix, not a colour of their own
        important = ThemeColor.RED,
        option = ThemeColor.CYAN,
        clock = ThemeColor.RED,
        task = ThemeColor.TEXT,
        taskDone = ThemeColor.CYAN,
    )

    // --- Hex ---

    /** Accepts #RGB, #RRGGBB, #AARRGGBB, with or without '#'. */
    fun parseHex(raw: String): Int? {
        val t = raw.trim().removePrefix("#")
        val hex = when (t.length) {
            3 -> buildString { t.forEach { c -> append(c); append(c) } }.let { "FF$it" }
            6 -> "FF$t"
            8 -> t
            else -> return null
        }
        if (hex.any { it !in "0123456789abcdefABCDEF" }) return null
        return hex.toLong(16).toInt()
    }

    /** Opaque colours as #RRGGBB, otherwise #AARRGGBB. */
    fun formatHex(color: Int): String {
        val body = color and 0xFFFFFF
        return if (Color.alpha(color) == 0xFF) "#%06X".format(body) else "#%08X".format(color)
    }

    // --- Apply ---

    fun applyWindow(activity: Activity) {
        ActiveTheme.load(activity)
        val c = of(activity)
        val w = activity.window
        val base = Wallpaper.baseColor(activity)
        w.navigationBarColor = base
        w.setBackgroundDrawable(WallpaperDrawable(activity))
        Wallpaper.prepare(activity)
        val light = ColorUtils.calculateLuminance(base) > 0.5
        WindowCompat.getInsetsController(w, w.decorView).isAppearanceLightStatusBars = light
        WindowCompat.getInsetsController(w, w.decorView).isAppearanceLightNavigationBars = light
    }

    fun applyToActivity(activity: Activity) {
        applyWindow(activity)
        // Clock is white in XML (same as body text) but has its own colour slot
        activity.findViewById<View>(R.id.clockText)?.setTag(R.id.tag_color_text, ROLE_CLOCK)
        applyTo(activity.findViewById(android.R.id.content), of(activity))
    }

    /**
     * Recolours a view tree from XML defaults (or a role stored on the first pass).
     * RecyclerView children and [AlphabetScrubber] are skipped - they paint themselves (adapters
     * paint rows, including the press state, in onBindViewHolder).
     */
    fun applyTo(root: View, c: Colors = of(root.context)) {
        if (root is RecyclerView || root is AlphabetScrubber) return
        if (root.getTag(R.id.tag_color_skip) != null) return
        paint(root, c)
        if (root is ViewGroup) for (i in 0 until root.childCount) applyTo(root.getChildAt(i), c)
    }

    /**
     * Tokens-only screens (Settings, Gestures): repaints only the chromekit token colours their
     * layouts use (@color/cybr_*) in the active theme. No sentinels, presses or wallpaper rules.
     */
    fun applyTokens(root: View) {
        if (root is RecyclerView) return
        if (root.getTag(R.id.tag_color_skip) != null) return
        if (root is TextView) {
            val role = (root.getTag(R.id.tag_color_text) as? Int) ?: TOKEN_ROLES[root.currentTextColor]?.also { root.setTag(R.id.tag_color_text, it) }
            if (role != null) root.setTextColor(colorOf(of(root.context), role))
        }
        if (root is ImageView) {
            val tint = root.imageTintList?.defaultColor
            val role = (root.getTag(R.id.tag_color_tint) as? Int) ?: tint?.let { TOKEN_ROLES[it] }?.also { root.setTag(R.id.tag_color_tint, it) }
            if (role != null) root.imageTintList = ColorStateList.valueOf(colorOf(of(root.context), role))
        }
        val bg = root.background
        if (bg is ColorDrawable) {
            val role = (root.getTag(R.id.tag_color_bg) as? Int) ?: TOKEN_ROLES[bg.color]?.also { root.setTag(R.id.tag_color_bg, it) }
            if (role != null) (bg.mutate() as ColorDrawable).color = colorOf(of(root.context), role)
        }
        if (root is ViewGroup) for (i in 0 until root.childCount) applyTokens(root.getChildAt(i))
    }

    private const val ROLE_BG = 0
    private const val ROLE_FG = 1
    private const val ROLE_MUTED = 2
    private const val ROLE_ACCENT = 3
    private const val ROLE_BORDER = 4
    private const val ROLE_TEXT = 5
    private const val ROLE_SOFT = 6
    private const val ROLE_MID = 7
    private const val ROLE_DIM = 8
    private const val ROLE_DIALOG_BORDER = 9
    private const val ROLE_SEARCH = 10
    private const val ROLE_OPTION = 11
    private const val ROLE_IMPORTANT = 12
    private const val ROLE_TRANSPARENT = 13
    private const val ROLE_CLOCK = 14
    // chromekit token colours (@color/cybr_*, the KATANA values), repainted from the theme
    private const val ROLE_T_SURFACE_1 = 20
    private const val ROLE_T_SURFACE_2 = 21
    private const val ROLE_T_RED_BRIGHT = 22
    private const val ROLE_T_RED = 23
    private const val ROLE_T_RED_DIM = 24
    private const val ROLE_T_RED_DEEP = 25
    private const val ROLE_T_CYAN_BRIGHT = 26
    private const val ROLE_T_CYAN = 27
    private const val ROLE_T_CYAN_DIM = 28
    private const val ROLE_T_CYAN_DEEP = 29
    private const val ROLE_T_TEXT = 30
    private const val ROLE_T_TEXT_MUTED = 31
    private const val ROLE_T_DISABLED = 32
    private const val ROLE_T_ERROR = 33
    private const val ROLE_T_SCRIM = 34

    private val TOKEN_ROLES = mapOf(
        Tokens.Color.SURFACE_1 to ROLE_T_SURFACE_1, Tokens.Color.SURFACE_2 to ROLE_T_SURFACE_2,
        Tokens.Color.RED_BRIGHT to ROLE_T_RED_BRIGHT, Tokens.Color.RED to ROLE_T_RED,
        Tokens.Color.RED_DIM to ROLE_T_RED_DIM, Tokens.Color.RED_DEEP to ROLE_T_RED_DEEP,
        Tokens.Color.CYAN_BRIGHT to ROLE_T_CYAN_BRIGHT, Tokens.Color.CYAN to ROLE_T_CYAN,
        Tokens.Color.CYAN_DIM to ROLE_T_CYAN_DIM, Tokens.Color.CYAN_DEEP to ROLE_T_CYAN_DEEP,
        Tokens.Color.TEXT to ROLE_T_TEXT, Tokens.Color.TEXT_MUTED to ROLE_T_TEXT_MUTED,
        Tokens.Color.DISABLED to ROLE_T_DISABLED, Tokens.Color.ERROR to ROLE_T_ERROR,
        Tokens.Color.SCRIM to ROLE_T_SCRIM,
    )

    private fun colorOf(c: Colors, role: Int, ctx: Context? = null): Int {
        if (role == ROLE_BG && ctx != null && Wallpaper.isVisible(ctx)) return Color.TRANSPARENT
        return when (role) {
        ROLE_BG -> c.background
        ROLE_FG -> c.foreground
        ROLE_MUTED -> c.muted
        ROLE_ACCENT -> c.accent
        ROLE_BORDER -> c.border
        ROLE_TEXT -> c.text
        ROLE_SOFT -> c.textSoft
        ROLE_MID -> c.mid
        ROLE_DIM -> c.dim
        ROLE_DIALOG_BORDER -> c.dialogBorder
        ROLE_SEARCH -> c.searchBg
        ROLE_OPTION -> c.option
        ROLE_IMPORTANT -> c.important
        ROLE_CLOCK -> c.clock
        ROLE_T_SURFACE_1 -> ThemeColor.SURFACE_1
        ROLE_T_SURFACE_2 -> ThemeColor.SURFACE_2
        ROLE_T_RED_BRIGHT -> ThemeColor.RED_BRIGHT
        ROLE_T_RED -> ThemeColor.RED
        ROLE_T_RED_DIM -> ThemeColor.RED_DIM
        ROLE_T_RED_DEEP -> ThemeColor.RED_DEEP
        ROLE_T_CYAN_BRIGHT -> ThemeColor.CYAN_BRIGHT
        ROLE_T_CYAN -> ThemeColor.CYAN
        ROLE_T_CYAN_DIM -> ThemeColor.CYAN_DIM
        ROLE_T_CYAN_DEEP -> ThemeColor.CYAN_DEEP
        ROLE_T_TEXT -> ThemeColor.TEXT
        ROLE_T_TEXT_MUTED -> ThemeColor.TEXT_MUTED
        ROLE_T_DISABLED -> ThemeColor.DISABLED
        ROLE_T_ERROR -> ThemeColor.ERROR
        ROLE_T_SCRIM -> ThemeColor.SCRIM
        else -> Color.TRANSPARENT
        }
    }

    private fun roleOf(color: Int): Int? {
        // Compare RGB, ignoring the fact that some XML colours are written without alpha
        val n = if (color ushr 24 == 0 && color != 0) color or 0xFF000000.toInt() else color
        return when (n) {
            Color.TRANSPARENT, 0 -> ROLE_TRANSPARENT
            XML_BG, Color.BLACK -> ROLE_BG
            XML_FG, Color.WHITE -> ROLE_FG
            XML_MUTED -> ROLE_MUTED
            XML_ACCENT -> ROLE_ACCENT
            XML_BORDER -> ROLE_BORDER
            XML_TEXT -> ROLE_TEXT
            XML_SOFT -> ROLE_SOFT
            XML_MID -> ROLE_MID
            XML_DIM -> ROLE_DIM
            XML_DIALOG_BORDER -> ROLE_DIALOG_BORDER
            XML_SEARCH -> ROLE_SEARCH
            XML_OPTION -> ROLE_OPTION
            IMPORTANT -> ROLE_IMPORTANT
            else -> TOKEN_ROLES[color] ?: TOKEN_ROLES[n]
        }
    }

    private fun paint(v: View, c: Colors) {
        if (v.getTag(R.id.tag_color_skip) != null) return
        paintBackground(v, c)
        resolveNamedRoles(v)
        if (v is TextView) {
            if (v.getTag(R.id.tag_color_text) == null) roleOf(v.currentTextColor)?.let { v.setTag(R.id.tag_color_text, it) }
            (v.getTag(R.id.tag_color_text) as? Int)?.let { v.setTextColor(colorOf(c, it, v.context)) }
            if (v is EditText) {
                if (v.getTag(R.id.tag_color_hint) == null) roleOf(v.currentHintTextColor)?.let { v.setTag(R.id.tag_color_hint, it) }
                (v.getTag(R.id.tag_color_hint) as? Int)?.let { v.setHintTextColor(colorOf(c, it, v.context)) }
                // chromekit: cyan block cursor
                if (Build.VERSION.SDK_INT >= 29) v.setTextCursorDrawable(R.drawable.cursor)
            }
        }
        if (v is ImageView) {
            val tint = v.imageTintList?.defaultColor
            if (tint != null) {
                val role = (v.getTag(R.id.tag_color_tint) as? Int) ?: roleOf(tint)?.also { v.setTag(R.id.tag_color_tint, it) }
                if (role != null) v.imageTintList = ColorStateList.valueOf(colorOf(c, role, v.context))
            }
        }
    }

    /** Turns string role tags from XML (<tag android:id="@id/tag_color_text" android:value="fg" />) into role ids. */
    private fun resolveNamedRoles(v: View) {
        for (key in intArrayOf(R.id.tag_color_text, R.id.tag_color_hint, R.id.tag_color_bg, R.id.tag_color_tint)) {
            val name = v.getTag(key) as? String ?: continue
            ROLE_NAMES[name]?.let { v.setTag(key, it) }
        }
    }

    private fun paintBackground(v: View, c: Colors) {
        val bg = v.background ?: return
        when (val d = bg.mutate()) {
            is ColorDrawable -> {
                val role = (v.getTag(R.id.tag_color_bg) as? Int) ?: roleOf(d.color)?.also { v.setTag(R.id.tag_color_bg, it) }
                if (role != null && role != ROLE_TRANSPARENT) d.color = colorOf(c, role, v.context)
            }
            is GradientDrawable -> {
                // Shape drawables used as fills (search bar, todo input, badges)
                val stored = v.getTag(R.id.tag_color_bg) as? Int
                val fillRole = stored ?: guessGradientFill(d)?.also { v.setTag(R.id.tag_color_bg, it) }
                if (fillRole != null) {
                    d.setColor(colorOf(c, fillRole, v.context))
                    if (fillRole == ROLE_SEARCH) {
                        val stroke = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 1f, v.resources.displayMetrics).toInt()
                        d.setStroke(stroke, c.border)
                    }
                }
            }
            // ripple_item / ripple_borderless: replaced by the chromekit press (solid red, black label,
            // 140ms latch, phosphor step-off, KEYBOARD_TAP haptic)
            is RippleDrawable -> HudPress.row(v)
        }
    }

    private fun guessGradientFill(d: GradientDrawable): Int? {
        return try {
            if (Build.VERSION.SDK_INT >= 24) roleOf(d.color?.defaultColor ?: return null) else null
        } catch (_: Exception) { null }
    }
}
