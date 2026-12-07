package com.oni3xe.cybrlauncher.chromekit

import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.widget.LinearLayout

/**
 * A horizontal row of buttons, the Views form of chromekit's `HudButtonRow`.
 *
 * Classic and Terminal draw each child as its own control (the look those styles already have).
 * Segmented merges the visible children into one strip: one outline, 1dp dividers, square inner
 * corners, 45° cuts only on the outer ends.
 *
 * Children stay [HudButton]s or any view whose background is a [HudPressDrawable] button, so an
 * icon set as a compound drawable is kept.
 */
class HudButtonRow @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null,
) : LinearLayout(context, attrs) {

    init {
        orientation = HORIZONTAL
        clipChildren = false
    }

    fun sync() {
        ButtonStrip.mark(this)
        invalidate()
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        ButtonStrip.mark(this)
    }

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        ButtonStrip.draw(canvas, this)
    }
}
