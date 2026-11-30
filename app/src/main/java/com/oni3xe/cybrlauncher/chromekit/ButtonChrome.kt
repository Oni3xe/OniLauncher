package com.oni3xe.cybrlauncher.chromekit

import android.content.Context
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.widget.TextView
import com.oni3xe.chromekit.theme.ButtonSize
import com.oni3xe.chromekit.theme.ButtonStyle
import com.oni3xe.cybrlauncher.PanelCut
import com.oni3xe.cybrlauncher.R
import com.oni3xe.cybrlauncher.chromekit.theme.ActiveTheme
import com.oni3xe.cybrlauncher.chromekit.theme.ThemeColor
import com.oni3xe.cybrlauncher.chromekit.theme.ThemeRole

/**
 * Button chrome shared by [HudButton] and the home nav, matching chromekit's
 * `buttonFace` / `buttonVisualHeight` / `buttonPaddingH` / `chromeCut`.
 * Classic + Regular is today's `[ LABEL ]` at 40dp. Terminal is `> LABEL` in JetBrains Mono
 * over a 1dp underline. Segmented is the label in the double-cut strip. Compact is 28dp chrome.
 * Every colour is a theme token.
 */
object ButtonChrome {
    fun face(style: ButtonStyle, label: String, destructive: Boolean = false): String {
        val caps = label.trim().removePrefix("[").removeSuffix("]").trim().uppercase()
        val body = if (destructive) "! $caps" else caps
        return when (style) {
            ButtonStyle.Classic -> "[ $body ]"
            ButtonStyle.Terminal -> "> $body"
            ButtonStyle.Segmented -> body
        }
    }

    /** Regular is [Tokens.Layout.BUTTON_VISUAL_HEIGHT_DP] (40). Compact is 24 + 4. */
    fun visualHeightDp(size: ButtonSize): Float = when (size) {
        ButtonSize.Regular -> Tokens.Layout.BUTTON_VISUAL_HEIGHT_DP.toFloat()
        ButtonSize.Compact -> (Tokens.Space.S24 + Tokens.Space.S4).toFloat()
    }

    /** Regular is [Tokens.Layout.BUTTON_PADDING_H_DP] (12). Compact is 8. */
    fun paddingHDp(size: ButtonSize): Int = when (size) {
        ButtonSize.Regular -> Tokens.Layout.BUTTON_PADDING_H_DP
        ButtonSize.Compact -> Tokens.Space.S8
    }

    /** Regular is the 6dp chamfer. Compact is 4dp so the cut fits the shorter chrome. */
    fun cutDp(size: ButtonSize): Float = when (size) {
        ButtonSize.Regular -> Tokens.Shape.CHAMFER_DP
        ButtonSize.Compact -> Tokens.Space.S4.toFloat()
    }

    /** Where a segment sits in a merged strip. Inner corners stay square. */
    enum class SegmentPlace { ONLY, FIRST, MIDDLE, LAST }

    fun segmentPlace(index: Int, count: Int): SegmentPlace = when {
        count <= 1 -> SegmentPlace.ONLY
        index <= 0 -> SegmentPlace.FIRST
        index >= count - 1 -> SegmentPlace.LAST
        else -> SegmentPlace.MIDDLE
    }

    /**
     * Outline of one segment in local coordinates (origin at the top-left), matching chromekit's
     * `segmentOutline`: [ONLY] is both cuts, [FIRST] keeps the top-start cut, [LAST] the bottom-end
     * cut, [MIDDLE] is a rectangle.
     */
    fun segmentCorners(w: Float, h: Float, cut: Float, place: SegmentPlace, rtl: Boolean): FloatArray {
        val c = if (place == SegmentPlace.MIDDLE) 0f else cut
        val p = PanelCut.corners(0f, 0f, w, h, c, rtl, 0f)
        if (place == SegmentPlace.ONLY || place == SegmentPlace.MIDDLE || p.size != 12) return p
        val keepTop = place == SegmentPlace.FIRST
        return if (!rtl) {
            if (keepTop) floatArrayOf(p[0], p[1], p[2], p[3], w, h, p[8], p[9], p[10], p[11])
            else floatArrayOf(0f, 0f, p[2], p[3], p[4], p[5], p[6], p[7], p[8], p[9])
        } else {
            if (keepTop) floatArrayOf(p[0], p[1], p[2], p[3], p[4], p[5], p[6], p[7], 0f, h)
            else floatArrayOf(p[0], p[1], w, 0f, p[6], p[7], p[8], p[9], p[10], p[11])
        }
    }

    /** Regular is the label size. Compact steps down to the caption size. */
    fun labelSp(size: ButtonSize): Float = when (size) {
        ButtonSize.Regular -> Tokens.Type.LABEL_SP
        ButtonSize.Compact -> Tokens.Type.CAPTION_SP
    }

    fun pressChrome(style: ButtonStyle): HudPressDrawable.Chrome = when (style) {
        ButtonStyle.Classic -> HudPressDrawable.Chrome.CLASSIC
        ButtonStyle.Terminal -> HudPressDrawable.Chrome.TERMINAL
        ButtonStyle.Segmented -> HudPressDrawable.Chrome.SEGMENTED
    }

    fun typeface(context: Context, style: ButtonStyle): Typeface? = try {
        val font = if (style == ButtonStyle.Terminal) R.font.jetbrains_mono_regular else R.font.rajdhani_semibold
        context.resources.getFont(font)
    } catch (_: Exception) { null }

    fun labelColor(press: HudPressDrawable, enabled: Boolean, selected: Boolean): Int = when {
        !enabled -> ThemeColor.DISABLED
        press.visual == HudPressDrawable.Visual.PRESSED -> ThemeRole.ON_FILL
        press.visual == HudPressDrawable.Visual.DECAY -> ThemeColor.RED
        selected -> ThemeRole.SELECTED
        else -> ThemeRole.COMMAND
    }

    /**
     * Paints [tv] as a kit button for the active style and size. [label] is the plain name
     * (no brackets). [showText] false keeps the icon-only nav mode.
     */
    fun bind(tv: TextView, label: String, showText: Boolean) {
        val style = ActiveTheme.buttonStyle
        val size = ActiveTheme.buttonSize
        tv.text = if (showText) face(style, label) else ""
        tv.contentDescription = label
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, labelSp(size))
        tv.letterSpacing = Tokens.Type.LABEL_TRACKING_SP / Tokens.Type.LABEL_SP
        tv.typeface = typeface(tv.context, style)
        tv.includeFontPadding = false
        tv.maxLines = 1
        tv.ellipsize = null
        tv.gravity = Gravity.CENTER_VERTICAL
        val pad = dp(tv, paddingHDp(size))
        tv.setPadding(pad, 0, pad, 0)
        tv.minHeight = dp(tv, Tokens.Layout.BUTTON_TOUCH_HEIGHT_DP)
        tv.minimumHeight = tv.minHeight
        val press = (tv.background as? HudPressDrawable)?.takeIf { it.isButton }
            ?: HudPressDrawable(tv.resources.displayMetrics, HudPressDrawable.Style.BUTTON).also { tv.background = it }
        press.chrome = pressChrome(style)
        press.visualHeightDp = visualHeightDp(size)
        press.cutDp = cutDp(size)
        press.enabledState = tv.isEnabled
        press.selected = tv.isSelected
        fun paint() {
            val c = labelColor(press, tv.isEnabled, tv.isSelected)
            tv.setTextColor(c)
            tv.compoundDrawablesRelative.forEach { it?.setTint(c) }
        }
        press.onVisual = { paint() }
        paint()
    }

    private fun dp(tv: TextView, v: Int) =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), tv.resources.displayMetrics).toInt()
}
