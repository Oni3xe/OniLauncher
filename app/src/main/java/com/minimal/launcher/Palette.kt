package com.minimal.launcher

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
import kotlin.math.roundToInt

/**
 * One runtime palette for the whole UI. Five user-facing colours (background, text, muted, accent,
 * border) are stored in [Prefs]; everything else is derived from them. When the five are left at
 * their defaults, the derived colours are the exact values the app used before this setting existed.
 */
object Palette {

    const val BACKGROUND = "background"
    const val FOREGROUND = "foreground"
    const val MUTED = "muted"
    const val ACCENT = "accent"
    const val BORDER = "border"

    val SLOTS = listOf(BACKGROUND, FOREGROUND, MUTED, ACCENT, BORDER)

    fun slotLabel(slot: String) = if (slot == FOREGROUND) "text" else slot

    const val HEX_BACKGROUND = "#000000"
    const val HEX_FOREGROUND = "#FFFFFF"
    const val HEX_MUTED = "#808080"
    const val HEX_ACCENT = "#4488FF"
    const val HEX_BORDER = "#222222"

    fun defaultHex(slot: String) = when (slot) {
        BACKGROUND -> HEX_BACKGROUND
        FOREGROUND -> HEX_FOREGROUND
        MUTED -> HEX_MUTED
        ACCENT -> HEX_ACCENT
        BORDER -> HEX_BORDER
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
    ) {
        val faint: Int get() = muted
        fun forSlot(slot: String) = when (slot) {
            BACKGROUND -> background
            FOREGROUND -> foreground
            MUTED -> muted
            ACCENT -> accent
            BORDER -> border
            else -> foreground
        }
    }

    // Exact pre-palette values, used whenever the five slots are at their defaults
    private val DEFAULT = Colors(
        background = 0xFF000000.toInt(),
        foreground = 0xFFFFFFFF.toInt(),
        muted = 0xFF808080.toInt(),
        accent = 0xFF4488FF.toInt(),
        border = 0xFF222222.toInt(),
        text = 0xFFCCCCCC.toInt(),
        textSoft = 0xFFBBBBBB.toInt(),
        mid = 0xFF666666.toInt(),
        dim = 0xFF888888.toInt(),
        dialogBorder = 0xFF444444.toInt(),
        searchBg = 0xFF0D0D0D.toInt(),
        press = 0x33FFFFFF,
        highlight = 0x55FFFFFF,
        ripple = 0x22FFFFFF,
        edge = 0xFF333333.toInt(),
        important = 0xFFFF4444.toInt(),
        option = 0xFFDDDDDD.toInt(),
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
        val colors = if (bg == DEFAULT.background && fg == DEFAULT.foreground &&
            muted == DEFAULT.muted && accent == DEFAULT.accent && border == DEFAULT.border
        ) DEFAULT else derive(bg, fg, muted, accent, border)
        cached = colors
        cachedKey = key
        return colors
    }

    fun clearCache() { cached = null; cachedKey = "" }

    /**
     * Derive the secondary colours from the five slots so a custom palette stays internally consistent.
     * The blend amounts are chosen so that, at the default five, the results match [DEFAULT] exactly.
     */
    private fun derive(bg: Int, fg: Int, muted: Int, accent: Int, border: Int): Colors {
        fun ch(from: Int, to: Int, delta: Int, span: Int) = lerp(from, to, delta.toFloat() / span)
        val fr = Color.red(fg); val fgC = Color.green(fg); val fb = Color.blue(fg)
        return Colors(
            background = bg,
            foreground = fg,
            muted = muted,
            accent = accent,
            border = border,
            text = ch(fg, muted, 0x33, 0x7F),
            textSoft = ch(fg, muted, 0x44, 0x7F),
            mid = ch(muted, bg, 0x1A, 0x80),
            dim = ch(muted, fg, 0x08, 0x7F),
            dialogBorder = ch(border, fg, 0x22, 0xDD),
            searchBg = ch(bg, fg, 0x0D, 0xFF),
            press = Color.argb(0x33, fr, fgC, fb),
            highlight = Color.argb(0x55, fr, fgC, fb),
            ripple = Color.argb(0x22, fr, fgC, fb),
            edge = ch(border, fg, 0x11, 0xDD),
            important = DEFAULT.important,
            option = ch(fg, muted, 0x22, 0x7F),
        )
    }

    private fun lerp(a: Int, b: Int, t: Float): Int {
        fun ch(ca: (Int) -> Int) = (ca(a) + (ca(b) - ca(a)) * t).roundToInt().coerceIn(0, 255)
        return Color.argb(ch(Color::alpha), ch(Color::red), ch(Color::green), ch(Color::blue))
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
        w.setBackgroundDrawable(ColorDrawable(c.background))
        val light = ColorUtils.calculateLuminance(c.background) > 0.5
        WindowCompat.getInsetsController(w, w.decorView).isAppearanceLightStatusBars = light
        WindowCompat.getInsetsController(w, w.decorView).isAppearanceLightNavigationBars = light
    }

    fun applyToActivity(activity: Activity) {
        applyWindow(activity)
        applyTo(activity.findViewById(android.R.id.content), of(activity))
    }

    /**
     * Recolours a view tree from XML defaults (or a role stored on the first pass).
     * RecyclerView children and [AlphabetScrubber] are skipped - they paint themselves.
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

    private fun colorOf(c: Colors, role: Int) = when (role) {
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
        else -> Color.TRANSPARENT
    }

    private fun roleOf(color: Int): Int? {
        // Compare RGB, ignoring the fact that some XML colours are written without alpha
        val n = if (color ushr 24 == 0 && color != 0) color or 0xFF000000.toInt() else color
        return when (n) {
            Color.TRANSPARENT, 0 -> ROLE_TRANSPARENT
            DEFAULT.background, Color.BLACK -> ROLE_BG
            DEFAULT.foreground, Color.WHITE -> ROLE_FG
            DEFAULT.muted -> ROLE_MUTED
            DEFAULT.accent -> ROLE_ACCENT
            DEFAULT.border -> ROLE_BORDER
            DEFAULT.text -> ROLE_TEXT
            DEFAULT.textSoft -> ROLE_SOFT
            DEFAULT.mid -> ROLE_MID
            DEFAULT.dim -> ROLE_DIM
            DEFAULT.dialogBorder -> ROLE_DIALOG_BORDER
            DEFAULT.searchBg -> ROLE_SEARCH
            DEFAULT.option -> ROLE_OPTION
            DEFAULT.important -> ROLE_IMPORTANT
            else -> null
        }
    }

    private fun paint(v: View, c: Colors) {
        if (v.getTag(R.id.tag_color_skip) != null) return
        paintBackground(v, c)
        if (v is TextView) {
            if (v.getTag(R.id.tag_color_text) == null) roleOf(v.currentTextColor)?.let { v.setTag(R.id.tag_color_text, it) }
            (v.getTag(R.id.tag_color_text) as? Int)?.let { v.setTextColor(colorOf(c, it)) }
            if (v is EditText) {
                if (v.getTag(R.id.tag_color_hint) == null) roleOf(v.currentHintTextColor)?.let { v.setTag(R.id.tag_color_hint, it) }
                (v.getTag(R.id.tag_color_hint) as? Int)?.let { v.setHintTextColor(colorOf(c, it)) }
                if (Build.VERSION.SDK_INT >= 29) v.textCursorDrawable = ColorDrawable(c.foreground)
            }
        }
        if (v is ImageView) {
            val tint = v.imageTintList?.defaultColor
            if (tint != null) {
                val role = (v.getTag(R.id.tag_color_tint) as? Int) ?: roleOf(tint)?.also { v.setTag(R.id.tag_color_tint, it) }
                if (role != null) v.imageTintList = ColorStateList.valueOf(colorOf(c, role))
            }
        }
    }

    private fun paintBackground(v: View, c: Colors) {
        val bg = v.background ?: return
        when (val d = bg.mutate()) {
            is ColorDrawable -> {
                val role = (v.getTag(R.id.tag_color_bg) as? Int) ?: roleOf(d.color)?.also { v.setTag(R.id.tag_color_bg, it) }
                if (role != null && role != ROLE_TRANSPARENT) d.color = colorOf(c, role)
            }
            is GradientDrawable -> {
                // Shape drawables used as fills (search bar, todo input, badges)
                val stored = v.getTag(R.id.tag_color_bg) as? Int
                val fillRole = stored ?: guessGradientFill(d)?.also { v.setTag(R.id.tag_color_bg, it) }
                if (fillRole != null) {
                    d.setColor(colorOf(c, fillRole))
                    if (fillRole == ROLE_SEARCH) {
                        val stroke = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 1f, v.resources.displayMetrics).toInt()
                        d.setStroke(stroke, c.border)
                    }
                }
            }
            is RippleDrawable -> {
                val press = if (d.constantState != null && v.background is RippleDrawable) {
                    // ripple_item is 0x22, ripple_borderless is 0x33; keep the same strength
                    val role = v.getTag(R.id.tag_color_bg) as? Int
                    val usePress = role == 1 || (role == null && looksBorderless(d))
                    if (v.getTag(R.id.tag_color_bg) == null) v.setTag(R.id.tag_color_bg, if (usePress) 1 else 0)
                    if ((v.getTag(R.id.tag_color_bg) as Int) == 1) c.press else c.ripple
                } else c.ripple
                d.setColor(ColorStateList.valueOf(press))
            }
        }
    }

    /** ripple_borderless has no content/mask layers; ripple_item has a transparent content. */
    private fun looksBorderless(d: RippleDrawable) = d.numberOfLayers == 0

    private fun guessGradientFill(d: GradientDrawable): Int? {
        return try {
            if (Build.VERSION.SDK_INT >= 24) roleOf(d.color?.defaultColor ?: return null) else null
        } catch (_: Exception) { null }
    }
}
