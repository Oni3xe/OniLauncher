package com.oni3xe.cybrlauncher.chromekit

import com.oni3xe.cybrlauncher.chromekit.theme.ThemeColor
import com.oni3xe.cybrlauncher.chromekit.theme.ThemeRole
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import com.oni3xe.cybrlauncher.PanelCut
import android.os.SystemClock
import android.util.TypedValue
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.graphics.ColorUtils

/**
 * The chromekit press state for Views, as one background drawable.
 *
 * Press-down snaps to a solid red fill with a `red.bright` frame (buttons) and fires a
 * KEYBOARD_TAP haptic through [View.performHapticFeedback] (no VIBRATE permission). The pressed
 * look is latched for at least [Tokens.Motion.PRESS_LATCH_MS] even for a quick tap, then steps
 * off over [Tokens.Motion.PRESS_STEP_OFF_MS]: half on `red.deep` with a red label (phosphor
 * decay), then back to normal. The latch is driven by the drawable's own clock, so quick taps in
 * scrolling lists (where the framework only flashes the pressed state) still show it.
 *
 * Under reduce motion (system animator scale 0) the step-off is skipped; latch and haptic stay.
 */
class HudPressDrawable(
    private val dm: android.util.DisplayMetrics,
    /** Buttons draw a frame and glow inside a 48dp touch target; rows fill edge to edge with no frame. */
    private val style: Style,
) : Drawable() {

    enum class Style { BUTTON, ROW }
    enum class Visual { NORMAL, PRESSED, DECAY }

    /** How a button draws. Rows ignore this. Classic is today's square frame. */
    enum class Chrome { CLASSIC, TERMINAL, SEGMENTED }

    val isButton: Boolean get() = style == Style.BUTTON

    var chrome: Chrome = Chrome.CLASSIC
        set(value) { field = value; invalidateSelf() }

    /** Visual height inside the touch target. Regular is the 40dp token. */
    var visualHeightDp: Float = Tokens.Layout.BUTTON_VISUAL_HEIGHT_DP.toFloat()
        set(value) { field = value; invalidateSelf() }

    /** Segmented cut. Regular is the 6dp chamfer. */
    var cutDp: Float = Tokens.Shape.CHAMFER_DP
        set(value) { field = value; invalidateSelf() }

    /**
     * True when this button is one segment of a merged [HudButtonRow]. The row draws the shared
     * outline and the dividers; the segment only fills its place (outer cuts, square inner corners).
     */
    var stripMember: Boolean = false
        set(value) { field = value; invalidateSelf() }

    var segmentPlace: ButtonChrome.SegmentPlace = ButtonChrome.SegmentPlace.ONLY
        set(value) { field = value; invalidateSelf() }

    /** Called when the visible state changes, so the owner can swap its label colour. */
    var onVisual: ((Visual) -> Unit)? = null

    /** Selected state (cyan on cyan.deep). Pressed still wins. */
    var selected: Boolean = false
        set(value) { field = value; invalidateSelf() }

    var enabledState: Boolean = true
        set(value) { field = value; invalidateSelf() }

    /** Fill when idle. Rows over the wallpaper stay transparent. */
    var normalFill: Int = android.graphics.Color.TRANSPARENT
        set(value) { field = value; invalidateSelf() }

    var visual: Visual = Visual.NORMAL
        private set

    private var down = false
    private var downAt = 0L
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.MITER }
    private val rect = RectF()
    private val cutPath = Path()

    private fun px(dp: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, dm)

    private val toDecay = Runnable { setVisual(if (reduceMotion()) Visual.NORMAL else Visual.DECAY); if (visual == Visual.DECAY) scheduleSelf(toNormal, SystemClock.uptimeMillis() + Tokens.Motion.PRESS_STEP_OFF_MS / 2) }
    private val toNormal = Runnable { setVisual(Visual.NORMAL) }

    override fun isStateful() = true

    override fun onStateChange(state: IntArray): Boolean {
        val pressed = state.contains(android.R.attr.state_pressed) && enabledState
        if (pressed == down) return false
        down = pressed
        if (pressed) {
            unscheduleSelf(toDecay); unscheduleSelf(toNormal)
            downAt = SystemClock.uptimeMillis()
            (callback as? View)?.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            setVisual(Visual.PRESSED)
        } else {
            val held = SystemClock.uptimeMillis() - downAt
            val wait = (Tokens.Motion.PRESS_LATCH_MS - held).coerceAtLeast(0)
            scheduleSelf(toDecay, SystemClock.uptimeMillis() + wait)
        }
        return true
    }

    private fun setVisual(v: Visual) {
        if (visual == v) return
        visual = v
        onVisual?.invoke(v)
        invalidateSelf()
    }

    private fun reduceMotion(): Boolean {
        val view = callback as? View ?: return false
        return try {
            android.provider.Settings.Global.getFloat(view.context.contentResolver,
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        } catch (_: Exception) { false }
    }

    override fun draw(canvas: Canvas) {
        val b: Rect = bounds
        if (b.isEmpty) return
        val border = px(Tokens.Shape.BORDER_DP)
        when (style) {
            Style.ROW -> rect.set(b)
            Style.BUTTON -> {
                // Visual chrome centred in the 48dp touch target; the margin holds the glow.
                // A strip segment uses the full width so adjacent fills meet; the row strokes the outline.
                val inset = ((b.height() - px(visualHeightDp)) / 2f).coerceAtLeast(0f)
                val side = if (stripMember) 0f else border / 2
                rect.set(b.left + side, b.top + inset, b.right - side, b.bottom - inset)
            }
        }
        val liveTerminal = style == Style.BUTTON && chrome == Chrome.TERMINAL
        val fillColor: Int
        val frameColor: Int?
        when {
            !enabledState -> { fillColor = android.graphics.Color.TRANSPARENT; frameColor = ThemeColor.DISABLED }
            visual == Visual.PRESSED -> { fillColor = ThemeColor.RED; frameColor = ThemeColor.RED_BRIGHT }
            visual == Visual.DECAY -> { fillColor = ThemeColor.RED_DEEP; frameColor = ThemeColor.RED_DIM }
            selected -> { fillColor = ThemeColor.CYAN_DEEP; frameColor = ThemeColor.CYAN }
            else -> {
                fillColor = normalFill
                // Terminal's live underline is the accent. Classic and Segmented keep red.dim.
                frameColor = if (liveTerminal) ThemeColor.RED else ThemeColor.RED_DIM
            }
        }
        if (style == Style.ROW) {
            if (fillColor != android.graphics.Color.TRANSPARENT) {
                fill.color = withAlpha(fillColor, drawAlpha)
                canvas.drawRect(rect, fill)
            }
            return
        }
        val dashed = !enabledState
        when (chrome) {
            Chrome.CLASSIC -> drawClassic(canvas, border, fillColor, frameColor, dashed)
            Chrome.TERMINAL -> drawTerminal(canvas, border, fillColor, frameColor, dashed)
            Chrome.SEGMENTED -> drawSegmented(canvas, border, fillColor, frameColor, dashed)
        }
    }

    private fun drawClassic(canvas: Canvas, border: Float, fillColor: Int, frameColor: Int?, dashed: Boolean) {
        if (visual == Visual.PRESSED && enabledState) {
            // Layered glow behind the frame (drawn strokes, never shadow())
            for (i in Tokens.Glow.STROKES_DP.indices) {
                val w = px(Tokens.Glow.STROKES_DP[i])
                stroke.pathEffect = null
                stroke.strokeWidth = w
                stroke.color = withAlpha(ColorUtils.setAlphaComponent(ThemeColor.RED, (Tokens.Glow.ALPHA[i] * 255).toInt()), drawAlpha)
                canvas.drawRect(rect.left - w / 2, rect.top - w / 2, rect.right + w / 2, rect.bottom + w / 2, stroke)
            }
        }
        if (fillColor != android.graphics.Color.TRANSPARENT) {
            fill.color = withAlpha(fillColor, drawAlpha)
            canvas.drawRect(rect, fill)
        }
        if (frameColor != null) {
            stroke.strokeWidth = border
            stroke.color = withAlpha(frameColor, drawAlpha)
            stroke.pathEffect = if (dashed) dash() else null
            canvas.drawRect(rect, stroke)
        }
    }

    /** `> LABEL` over a 1dp underline. Pressed and selected fill the visual box; no glow. */
    private fun drawTerminal(canvas: Canvas, border: Float, fillColor: Int, frameColor: Int?, dashed: Boolean) {
        if (fillColor != android.graphics.Color.TRANSPARENT) {
            fill.color = withAlpha(fillColor, drawAlpha)
            canvas.drawRect(rect, fill)
        }
        if (frameColor != null) {
            stroke.strokeWidth = border
            stroke.color = withAlpha(frameColor, drawAlpha)
            stroke.pathEffect = if (dashed) dash() else null
            val y = rect.bottom - border / 2f
            canvas.drawLine(rect.left, y, rect.right, y, stroke)
        }
    }

    /** One segment of the chamfered strip. A lone button draws both cuts and its own frame. */
    private fun drawSegmented(canvas: Canvas, border: Float, fillColor: Int, frameColor: Int?, dashed: Boolean) {
        val rtl = (callback as? View)?.layoutDirection == View.LAYOUT_DIRECTION_RTL
        val place = if (stripMember) segmentPlace else ButtonChrome.SegmentPlace.ONLY
        val cut = px(cutDp)
        if (!stripMember && visual == Visual.PRESSED && enabledState) {
            for (i in Tokens.Glow.STROKES_DP.indices) {
                val w = px(Tokens.Glow.STROKES_DP[i])
                PanelCut.path(cutPath, rect, cut, rtl, w / 2f)
                stroke.pathEffect = null
                stroke.strokeWidth = border * 2
                stroke.color = withAlpha(ColorUtils.setAlphaComponent(ThemeColor.RED, (Tokens.Glow.ALPHA[i] * 255).toInt()), drawAlpha)
                canvas.drawPath(cutPath, stroke)
            }
        }
        if (fillColor != android.graphics.Color.TRANSPARENT) {
            fill.color = withAlpha(fillColor, drawAlpha)
            segmentPath(cutPath, rect, cut, place, rtl)
            canvas.drawPath(cutPath, fill)
        }
        // The merged row draws one shared outline. A lone segment draws its own.
        if (!stripMember && frameColor != null) {
            stroke.strokeWidth = border
            stroke.color = withAlpha(frameColor, drawAlpha)
            stroke.pathEffect = if (dashed) dash() else null
            PanelCut.path(cutPath, rect, cut, rtl, -border / 2f)
            canvas.drawPath(cutPath, stroke)
        }
    }

    private fun segmentPath(out: Path, rect: RectF, cut: Float, place: ButtonChrome.SegmentPlace, rtl: Boolean) {
        val pts = ButtonChrome.segmentCorners(rect.width(), rect.height(), cut, place, rtl)
        out.reset()
        if (pts.size < 4) return
        out.moveTo(rect.left + pts[0], rect.top + pts[1])
        var i = 2
        while (i < pts.size) {
            out.lineTo(rect.left + pts[i], rect.top + pts[i + 1])
            i += 2
        }
        out.close()
    }

    private fun dash() = DashPathEffect(floatArrayOf(px(Tokens.Shape.DISABLED_DASH_DP[0]), px(Tokens.Shape.DISABLED_DASH_DP[1])), 0f)

    // Setting a Paint's colour resets its alpha, so the framework alpha is kept here and multiplied
    // into every colour in draw()
    private var drawAlpha = 255

    override fun setAlpha(alpha: Int) {
        val a = alpha.coerceIn(0, 255)
        if (a != drawAlpha) { drawAlpha = a; invalidateSelf() }
    }

    override fun getAlpha(): Int = drawAlpha
    override fun setColorFilter(colorFilter: ColorFilter?) { fill.colorFilter = colorFilter; stroke.colorFilter = colorFilter }
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = if (drawAlpha == 0) PixelFormat.TRANSPARENT else PixelFormat.TRANSLUCENT

    companion object {
        /** [color] with its alpha multiplied by [alpha] (0-255). Pure int maths, so it is unit-tested. */
        fun withAlpha(color: Int, alpha: Int): Int {
            val a = (color ushr 24) * alpha.coerceIn(0, 255) / 255
            return (a shl 24) or (color and 0xFFFFFF) // alpha mask, not a colour
        }
    }
}

/** Attaches the chromekit press state to existing views (list rows, menu rows, icon buttons). */
object HudPress {

    /**
     * Full-row press: the whole row fills red and its labels and tinted icons turn black while
     * pressed, then decay. Untinted images (app icons) are left alone. Returns the drawable.
     */
    fun row(view: View, normalFill: Int = android.graphics.Color.TRANSPARENT): HudPressDrawable {
        val d = (view.background as? HudPressDrawable) ?: HudPressDrawable(view.resources.displayMetrics, HudPressDrawable.Style.ROW)
        d.normalFill = normalFill
        d.onVisual = { v -> recolor(view, v == HudPressDrawable.Visual.PRESSED) }
        if (view.background !== d) view.background = d
        view.isClickable = true
        return d
    }

    private fun recolor(v: View, pressed: Boolean) {
        if (v is TextView) {
            if (pressed) memo(v).press(v.textColors, ColorStateList.valueOf(ThemeRole.ON_FILL))
            else (v.getTag(KEY_TEXT) as? PressMemo<*>)?.release()
        }
        if (v is ImageView && (v.imageTintList != null || v.getTag(KEY_TINT) != null)) {
            if (pressed) {
                if (v.getTag(KEY_TINT) == null) v.setTag(KEY_TINT, v.imageTintList)
                v.imageTintList = ColorStateList.valueOf(ThemeRole.ON_FILL)
            } else (v.getTag(KEY_TINT) as? ColorStateList)?.let { v.imageTintList = it; v.setTag(KEY_TINT, null) }
        }
        if (v is ViewGroup) for (i in 0 until v.childCount) recolor(v.getChildAt(i), pressed)
    }

    @Suppress("UNCHECKED_CAST")
    private fun memo(v: TextView): PressMemo<ColorStateList> =
        (v.getTag(KEY_TEXT) as? PressMemo<ColorStateList>) ?: PressMemo<ColorStateList> { v.setTextColor(it) }.also { v.setTag(KEY_TEXT, it) }

    /**
     * Sets [v]'s text colour as its resting colour. While its row is latched pressed (black on red),
     * the colour is kept for the release instead of being overwritten by the pre-press one (#21).
     */
    fun setRestingTextColor(v: TextView, color: Int) {
        val m = v.getTag(KEY_TEXT) as? PressMemo<*>
        if (m == null) v.setTextColor(color) else memo(v).setResting(ColorStateList.valueOf(color))
    }

    /** [v]'s resting text colour: the colour it returns to after a press, not the black pressed label. */
    fun restingTextColor(v: TextView): Int =
        (v.getTag(KEY_TEXT) as? PressMemo<*>)?.let { memo(v).resting(v.textColors).defaultColor } ?: v.currentTextColor

    // View tag keys must be resource ids; these are declared in res/values/ids.xml
    private val KEY_TEXT = com.oni3xe.cybrlauncher.R.id.tag_press_text
    private val KEY_TINT = com.oni3xe.cybrlauncher.R.id.tag_press_tint
}

/**
 * Remembers a view property across a press: [press] saves the current value and shows the pressed
 * one, [release] puts the saved value back, and [setResting] while pressed replaces what [release]
 * restores (so a value changed by the click that the press triggered survives the latch).
 */
class PressMemo<T>(private val apply: (T) -> Unit) {
    private var saved: T? = null
    private var held = false

    fun press(current: T, pressedValue: T) {
        if (!held) { saved = current; held = true }
        apply(pressedValue)
    }

    fun release() {
        if (!held) return
        held = false
        saved?.let(apply)
        saved = null
    }

    fun setResting(value: T) { if (held) saved = value else apply(value) }

    fun resting(current: T): T = if (held) saved ?: current else current
}
