package com.oni3xe.cybrlauncher.chromekit

import android.content.Context
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup

/**
 * One row of [HudButton]s, end-aligned with 8dp gaps (dialogs). It never wraps, never scrolls and
 * never truncates: when the labels don't fit at full padding, side padding shrinks to 4dp, and
 * only then the label size steps down (never below the caption size).
 */
class HudActionRow(context: Context) : ViewGroup(context) {

    private val gap = dp(Tokens.Layout.ACTION_GAP_DP)

    fun addButton(b: HudButton) = addView(b, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val avail = MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
        val buttons = (0 until childCount).map { getChildAt(it) }.filter { it.visibility != View.GONE }.filterIsInstance<HudButton>()
        fun total(): Int {
            buttons.forEach { it.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED) }
            return buttons.sumOf { it.measuredWidth } + gap * (buttons.size - 1).coerceAtLeast(0)
        }
        val full = dp(Tokens.Layout.BUTTON_PADDING_H_DP)
        val minW = dp(Tokens.Layout.MENU_SLOT_DP)
        buttons.forEach { it.setPadding(full, 0, full, 0); it.minWidth = minW; it.setTextSize(TypedValue.COMPLEX_UNIT_SP, Tokens.Type.LABEL_SP) }
        if (MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.UNSPECIFIED && total() > avail) {
            val tight = dp(Tokens.Space.S4)
            buttons.forEach { it.setPadding(tight, 0, tight, 0); it.minWidth = 0 }
            var sp = Tokens.Type.LABEL_SP
            while (total() > avail && sp > Tokens.Type.CAPTION_SP) {
                sp -= 0.5f
                buttons.forEach { it.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp) }
            }
        } else total()
        val h = (buttons.maxOfOrNull { it.measuredHeight } ?: 0) + paddingTop + paddingBottom
        setMeasuredDimension(resolveSize(MeasureSpec.getSize(widthMeasureSpec), widthMeasureSpec), resolveSize(h, heightMeasureSpec))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val rtl = layoutDirection == View.LAYOUT_DIRECTION_RTL
        var x = if (rtl) paddingLeft else (r - l) - paddingRight
        for (i in childCount - 1 downTo 0) {
            val c = getChildAt(i)
            if (c.visibility == View.GONE) continue
            val w = c.measuredWidth
            val top = paddingTop
            if (rtl) { c.layout(x, top, x + w, top + c.measuredHeight); x += w + gap }
            else { c.layout(x - w, top, x, top + c.measuredHeight); x -= w + gap }
        }
    }

    private fun dp(v: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()
}
