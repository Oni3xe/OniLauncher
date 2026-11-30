package com.oni3xe.cybrlauncher.chromekit

import com.oni3xe.cybrlauncher.chromekit.theme.ActiveTheme
import com.oni3xe.cybrlauncher.chromekit.theme.ThemeColor
import com.oni3xe.cybrlauncher.chromekit.theme.ThemeRole
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import com.oni3xe.cybrlauncher.ChamferedFrame
import com.oni3xe.cybrlauncher.R

/** One command for [HudActionBar] or its `[ ... ]` menu. */
class HudAction(val label: String, val onClick: () -> Unit)

/**
 * chromekit action bar for Views: one start-aligned row of [HudButton]s that never wraps, never
 * scrolls and never truncates. Actions sit in 104dp slots (wider only if a label needs it) with
 * 8dp gaps. Actions that don't fit, and every [menu] item, go to a final `[ ... ]` button (72dp
 * slot) that opens a [HudMenuPanel] above it. Side gutters come from the view's padding.
 */
class HudActionBar @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null,
) : ViewGroup(context, attrs) {

    private var actions: List<HudAction> = emptyList()
    private var menu: List<HudAction> = emptyList()
    private val buttons = mutableListOf<HudButton>()
    private val more = HudButton(context).apply {
        setLabel("...")
        contentDescription = "more actions"
        setOnClickListener { openMenu() }
    }
    /** Classic and Terminal keep the 8dp gap. Segmented joins the visible actions into one strip. */
    private fun gap(): Int =
        if (com.oni3xe.cybrlauncher.chromekit.theme.ActiveTheme.buttonStyle == com.oni3xe.chromekit.theme.ButtonStyle.Segmented) 0
        else dp(Tokens.Layout.ACTION_GAP_DP)
    /** How many of [actions] are on the bar after the last measure. */
    private var shown = 0

    init { addView(more) }

    fun setActions(actions: List<HudAction>, menu: List<HudAction> = emptyList()) {
        this.actions = actions
        this.menu = menu
        buttons.forEach { removeView(it) }
        buttons.clear()
        actions.forEach { a ->
            val b = HudButton(context).apply {
                setLabel(a.label)
                minWidth = dp(Tokens.Layout.ACTION_SLOT_DP)
                minimumWidth = minWidth
                setOnClickListener { a.onClick() }
            }
            buttons += b
            addView(b, childCount - 1)
        }
        requestLayout()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val avail = MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
        val unspecified = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        (buttons + more).forEach { it.measure(unspecified, unspecified) }
        shown = if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED) buttons.size
        else fit(buttons.map { it.measuredWidth }, more.measuredWidth, gap(), avail, menu.isNotEmpty())
        buttons.forEachIndexed { i, b -> b.visibility = if (i < shown) View.VISIBLE else View.GONE }
        more.visibility = if (shown < buttons.size || menu.isNotEmpty()) View.VISIBLE else View.GONE
        val h = (buttons + more).maxOf { it.measuredHeight } + paddingTop + paddingBottom
        setMeasuredDimension(resolveSize(MeasureSpec.getSize(widthMeasureSpec), widthMeasureSpec), resolveSize(h, heightMeasureSpec))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val rtl = layoutDirection == View.LAYOUT_DIRECTION_RTL
        var x = if (rtl) (r - l) - paddingRight else paddingLeft
        for (c in buttons + more) {
            if (c.visibility == View.GONE) continue
            val w = c.measuredWidth
            if (rtl) { c.layout(x - w, paddingTop, x, paddingTop + c.measuredHeight); x -= w + gap() }
            else { c.layout(x, paddingTop, x + w, paddingTop + c.measuredHeight); x += w + gap() }
        }
        ButtonStrip.mark(this)
    }

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        ButtonStrip.draw(canvas, this)
    }

    private fun openMenu() {
        val items = actions.drop(shown) + menu
        if (items.isNotEmpty()) HudMenuPanel.show(more, items)
    }

    private fun dp(v: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()

    companion object {
        /**
         * How many actions (widths in px, in declared order) fit on a row of [avail] px. When they
         * don't all fit, or [forceMenu] is set, room is kept for the `[ ... ]` button of [menuWidth].
         * At 104dp slots, 8dp gaps and 12dp gutters this is the standard's capacity: without
         * overflow floor((W - 24 + 8) / 112), with it floor((W - 96) / 112).
         */
        fun fit(widths: List<Int>, menuWidth: Int, gap: Int, avail: Int, forceMenu: Boolean): Int {
            fun width(n: Int) = widths.take(n).sum() + gap * (n - 1).coerceAtLeast(0)
            if (!forceMenu && width(widths.size) <= avail) return widths.size
            var n = 0
            while (n < widths.size && width(n + 1) + gap + menuWidth <= avail) n++
            return n
        }
    }
}

/**
 * chromekit menu panel: anchored above the `[ ... ]` button with its end edge aligned to it, at
 * least 160dp wide, 6dp cuts on the top-start and bottom-end corners, `bg` fill, 1dp `red` frame, 48dp rows with full names
 * in red caps, `red.deep` dividers and a full-row press. Closes on selection, an outside tap or
 * back. Opens in 4 discrete steps over 120ms and closes over 90ms (none under reduce motion).
 */
object HudMenuPanel {
    private const val STEPS = 4
    private const val MIN_WIDTH_DP = 160

    fun show(anchor: View, items: List<HudAction>): PopupWindow {
        val ctx = anchor.context
        val dm = ctx.resources.displayMetrics
        fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, dm).toInt()
        val reduce = reduceMotion(ctx)
        val handler = Handler(Looper.getMainLooper())
        lateinit var popup: PopupWindow
        val list = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        val frame = ChamferedFrame.attach(list, Tokens.Shape.CHAMFER_DP, 0f, ThemeColor.RED, fill = ActiveTheme.surface(ThemeColor.BG),
            contentPadDp = Tokens.Shape.BORDER_DP)
        val o = frame.outerPx().toInt()
        list.setPadding(dp(1f) + o, dp(Tokens.Shape.CHAMFER_DP) + o, dp(1f) + o, dp(Tokens.Shape.CHAMFER_DP) + o)
        var closing = false
        fun close(then: (() -> Unit)?) {
            if (closing) return
            closing = true
            if (reduce) { popup.dismiss(); then?.invoke(); return }
            steps(list, handler, Tokens.Motion.PANEL_CLOSE_MS, opening = false) { popup.dismiss(); then?.invoke() }
        }
        items.forEachIndexed { i, item ->
            if (i > 0) list.addView(View(ctx).apply { setBackgroundColor(ThemeRole.DIVIDER) },
                LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(Tokens.Shape.BORDER_DP)))
            val row = TextView(ctx).apply {
                text = item.label.uppercase()
                setTextColor(ThemeRole.MENU)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, Tokens.Type.LABEL_SP)
                letterSpacing = Tokens.Type.LABEL_TRACKING_SP / Tokens.Type.LABEL_SP
                try { typeface = ctx.resources.getFont(R.font.rajdhani_semibold) } catch (_: Exception) {}
                gravity = Gravity.CENTER_VERTICAL or Gravity.START
                maxLines = 1
                minHeight = dp(Tokens.Layout.BUTTON_TOUCH_HEIGHT_DP.toFloat())
                setPadding(dp(Tokens.Space.S12.toFloat()), 0, dp(Tokens.Space.S12.toFloat()), 0)
                isFocusable = true
                setOnClickListener { close(item.onClick) }
            }
            HudPress.row(row)
            list.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        }
        val screenW = dm.widthPixels
        list.measure(View.MeasureSpec.makeMeasureSpec(screenW, View.MeasureSpec.AT_MOST), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        val w = list.measuredWidth.coerceAtLeast(dp(MIN_WIDTH_DP.toFloat())).coerceAtMost(screenW)
        val h = list.measuredHeight
        popup = PopupWindow(list, w, h, true).apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            isOutsideTouchable = true
            elevation = 0f
            animationStyle = 0
        }
        val loc = IntArray(2).also { anchor.getLocationInWindow(it) }
        val rtl = anchor.layoutDirection == View.LAYOUT_DIRECTION_RTL
        // End edge aligned with the button; the panel sits a gap above it (inside its 48dp target).
        val x = (if (rtl) loc[0] else loc[0] + anchor.width - w).coerceIn(0, (screenW - w).coerceAtLeast(0))
        val inset = (anchor.height - dp(Tokens.Layout.BUTTON_VISUAL_HEIGHT_DP.toFloat())) / 2
        val y = (loc[1] + inset - dp(Tokens.Space.S8.toFloat()) - h).coerceAtLeast(0)
        if (!reduce) list.clipBounds = Rect(0, h, w, h)
        popup.showAtLocation(anchor, Gravity.NO_GRAVITY, x, y)
        if (!reduce) steps(list, handler, Tokens.Motion.PANEL_OPEN_MS, opening = true) {}
        popup.setOnDismissListener { handler.removeCallbacksAndMessages(null) }
        return popup
    }

    /** Reveals (or hides) [v] from the bottom edge, which is next to the button, in [STEPS] steps. */
    private fun steps(v: View, handler: Handler, totalMs: Long, opening: Boolean, done: () -> Unit) {
        val stepMs = totalMs / STEPS
        for (i in 1..STEPS) {
            handler.postDelayed({
                val shown = if (opening) i else STEPS - i
                val h = v.height.takeIf { it > 0 } ?: v.measuredHeight
                v.clipBounds = if (shown >= STEPS) null else Rect(0, h - h * shown / STEPS, v.width.coerceAtLeast(v.measuredWidth), h)
                if (i == STEPS) done()
            }, stepMs * (i - 1) + if (opening) stepMs else 0)
        }
    }

    private fun reduceMotion(ctx: Context): Boolean = try {
        android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    } catch (_: Exception) { false }
}
