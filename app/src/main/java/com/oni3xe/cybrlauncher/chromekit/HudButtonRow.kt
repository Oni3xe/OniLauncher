package com.oni3xe.cybrlauncher.chromekit

import android.content.Context
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.util.AttributeSet
import android.widget.LinearLayout

/**
 * One button of a [HudButtonRow]. The kit's Compose `HudRowButton` has no icon; [icon] is how a
 * Views row keeps a leading glyph (the home nav) without dropping it.
 */
class HudRowButton(
    val label: String,
    val enabled: Boolean = true,
    val selected: Boolean = false,
    val contentDescription: String? = null,
    val icon: Drawable? = null,
    val onClick: () -> Unit,
)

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
open class HudButtonRow @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null,
) : LinearLayout(context, attrs) {

    init {
        orientation = HORIZONTAL
        clipChildren = false
    }

    /** Rebuilds the row from [buttons]. An [HudRowButton.icon] is drawn before the label. */
    fun setButtons(buttons: List<HudRowButton>) {
        removeAllViews()
        for (b in buttons) {
            val view = HudButton(context).apply {
                setLabel(b.label)
                isEnabled = b.enabled
                isSelected = b.selected
                if (b.contentDescription != null) contentDescription = b.contentDescription
                if (b.icon != null) setCompoundDrawablesRelativeWithIntrinsicBounds(b.icon, null, null, null)
                setOnClickListener { b.onClick() }
            }
            addView(view, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        }
        sync()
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

/**
 * A tab bar, the Views form of chromekit's `HudTabRow`. This launcher has no tab bar; the same
 * strip rules apply when one is added. Classic and Terminal stay separate. Segmented merges them.
 */
class HudRowTab(
    val label: String,
    val fullName: String,
    val selected: Boolean = false,
    val onClick: () -> Unit,
)

class HudTabRow @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null,
) : HudButtonRow(context, attrs) {

    fun setTabs(tabs: List<HudRowTab>) {
        setButtons(tabs.map { tab ->
            HudRowButton(tab.label, selected = tab.selected, contentDescription = tab.fullName, onClick = tab.onClick)
        })
    }
}
