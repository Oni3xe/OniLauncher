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

/**
 * One runtime palette for the whole UI. User-facing colours (background, text, muted, accent,
 * border, options, clock, task, completed task) are stored in [Prefs] and default to the chromekit
 * 1.1 tokens ([Tokens]); body text, secondary text, readouts, fields, dividers and press states are
 * fixed chromekit tokens.
 */
object Palette {

    const val BACKGROUND = "background"
    const val FOREGROUND = "foreground"
    const val MUTED = "muted"
    const val ACCENT = "accent"
    const val BORDER = "border"
    const val OPTIONS = "options"
    const val CLOCK = "clock"
    const val TASK = "task"
    const val TASK_DONE = "completed_task"

    val SLOTS = listOf(BACKGROUND, FOREGROUND, MUTED, ACCENT, BORDER, OPTIONS, CLOCK, TASK, TASK_DONE)

    fun slotLabel(slot: String) = when (slot) {
        FOREGROUND -> "text"
        TASK_DONE -> "completed task"
        else -> slot
    }

    // chromekit 1.1 defaults. The app list (foreground) stays red: every row is a command.
    const val HEX_BACKGROUND = Tokens.Hex.BG
    const val HEX_FOREGROUND = Tokens.Hex.RED
    const val HEX_MUTED = Tokens.Hex.CYAN
    const val HEX_ACCENT = Tokens.Hex.RED
    const val HEX_BORDER = Tokens.Hex.RED_DIM
    const val HEX_OPTIONS = Tokens.Hex.CYAN
    const val HEX_CLOCK = Tokens.Hex.RED
    const val HEX_TASK = Tokens.Hex.TEXT
    const val HEX_TASK_DONE = Tokens.Hex.CYAN

    fun defaultHex(slot: String) = when (slot) {
        BACKGROUND -> HEX_BACKGROUND
        FOREGROUND -> HEX_FOREGROUND
        MUTED -> HEX_MUTED
        ACCENT -> HEX_ACCENT
        BORDER -> HEX_BORDER
        OPTIONS -> HEX_OPTIONS
        CLOCK -> HEX_CLOCK
        TASK -> HEX_TASK
        TASK_DONE -> HEX_TASK_DONE
        else -> HEX_FOREGROUND
    }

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
        fun forSlot(slot: String) = when (slot) {
            BACKGROUND -> background
            FOREGROUND -> foreground
            MUTED -> muted
            ACCENT -> accent
            BORDER -> border
            OPTIONS -> option
            CLOCK -> clock
            TASK -> task
            TASK_DONE -> taskDone
            else -> foreground
        }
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
    private var cachedKey: String = ""

    fun of(ctx: Context): Colors {
        val key = SLOTS.joinToString("|") { Prefs.colorHex(ctx, it) }
        cached?.let { if (cachedKey == key) return it }
        val bg = Prefs.color(ctx, BACKGROUND)
        val fg = Prefs.color(ctx, FOREGROUND)
        val muted = Prefs.color(ctx, MUTED)
        val accent = Prefs.color(ctx, ACCENT)
        val border = Prefs.color(ctx, BORDER)
        val options = Prefs.color(ctx, OPTIONS)
        val clock = Prefs.color(ctx, CLOCK)
        val task = Prefs.color(ctx, TASK)
        val taskDone = Prefs.color(ctx, TASK_DONE)
        val colors = derive(bg, fg, muted, accent, border, options, clock, task, taskDone)
        cached = colors
        cachedKey = key
        return colors
    }

    fun clearCache() { cached = null; cachedKey = "" }

    /**
     * Derive the secondary colours from the shared slots so a custom palette stays internally consistent.
     * Clock, task and options colours are user-picked and passed through unchanged.
     */
    private fun derive(bg: Int, fg: Int, muted: Int, accent: Int, border: Int,
                       options: Int, clock: Int, task: Int, taskDone: Int): Colors {
        return Colors(
            background = bg,
            foreground = fg,
            muted = muted,
            accent = accent,
            border = border,
            // chromekit 1.1: fixed tokens instead of lerps of the user colours
            text = Tokens.Color.TEXT,
            textSoft = Tokens.Color.TEXT_MUTED,
            mid = Tokens.Color.CYAN_DIM,
            dim = Tokens.Color.CYAN,
            dialogBorder = Tokens.Color.RED,
            searchBg = Tokens.Color.SURFACE_1,
            // Pressed: solid red (black label, latched); selected: cyan on cyan.deep; decay: red.deep
            press = Tokens.Color.RED,
            highlight = Tokens.Color.CYAN_DEEP,
            ripple = Tokens.Color.RED_DEEP,
            edge = Tokens.Color.RED_DEEP,
            // Important todos are warnings: red with a "! " prefix, not a colour of their own
            important = Tokens.Color.RED,
            option = options,
            clock = clock,
            task = task,
            taskDone = taskDone,
        )
    }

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
        val c = of(activity)
        val w = activity.window
        w.navigationBarColor = c.background
        w.setBackgroundDrawable(WallpaperDrawable(activity))
        Wallpaper.prepare(activity)
        val light = ColorUtils.calculateLuminance(c.background) > 0.5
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
        paint(root, c)
        if (root is ViewGroup) for (i in 0 until root.childCount) applyTo(root.getChildAt(i), c)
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
            else -> null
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
