package com.oni3xe.cybrlauncher.chromekit

import com.oni3xe.cybrlauncher.chromekit.theme.ActiveTheme
import com.oni3xe.chromekit.theme.ButtonSize
import com.oni3xe.chromekit.theme.ButtonStyle
import android.content.Context
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import androidx.appcompat.widget.AppCompatTextView

/**
 * chromekit button. Classic + Regular is `[ LABEL ]` in caps, label type, square, 40dp visual
 * inside a 48dp touch target. Terminal is `> LABEL` in JetBrains Mono over an underline.
 * Segmented is the label on the double-cut strip. Compact shortens the chrome to 28dp.
 * The style and size come from [ActiveTheme] (Segmented / Regular unless the user stored another).
 * The press model is [HudPressDrawable] (pressed latch, phosphor step-off, KEYBOARD_TAP haptic,
 * glow, selected, dashed disabled). Labels are never truncated.
 *
 * Set [label] (plain text, no brackets); destructive actions pass `destructive = true`.
 */
class HudButton @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null,
) : AppCompatTextView(context, attrs) {

    private val press = HudPressDrawable(resources.displayMetrics, HudPressDrawable.Style.BUTTON)

    var label: String = ""
        private set

    private var destructive = false
    private var appliedStyle: ButtonStyle? = null
    private var appliedSize: ButtonSize? = null

    init {
        background = press
        gravity = Gravity.CENTER
        isAllCaps = false
        maxLines = 1
        ellipsize = null
        includeFontPadding = false
        isClickable = true
        isFocusable = true
        minHeight = dp(Tokens.Layout.BUTTON_TOUCH_HEIGHT_DP)
        minimumHeight = minHeight
        minWidth = dp(Tokens.Layout.MENU_SLOT_DP)
        minimumWidth = minWidth
        press.onVisual = { applyLabelColor() }
        text?.toString()?.takeIf { it.isNotEmpty() }?.let { setLabel(it) }
        syncChrome()
        applyLabelColor()
    }

    fun setLabel(text: String, destructive: Boolean = false) {
        label = text
        this.destructive = destructive
        this.text = ButtonChrome.face(ActiveTheme.buttonStyle, text, destructive)
        if (contentDescription == null) contentDescription = text.trim()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        syncChrome()
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    /** Applies the active style and size. A stored choice wins; otherwise Segmented / Regular. */
    private fun syncChrome() {
        val style = ActiveTheme.buttonStyle
        val size = ActiveTheme.buttonSize
        if (style == appliedStyle && size == appliedSize) return
        appliedStyle = style
        appliedSize = size
        press.chrome = ButtonChrome.pressChrome(style)
        press.visualHeightDp = ButtonChrome.visualHeightDp(size)
        press.cutDp = ButtonChrome.cutDp(size)
        val pad = dp(ButtonChrome.paddingHDp(size))
        setPadding(pad, 0, pad, 0)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, ButtonChrome.labelSp(size))
        letterSpacing = Tokens.Type.LABEL_TRACKING_SP / Tokens.Type.LABEL_SP
        typeface = ButtonChrome.typeface(context, style)
        if (label.isNotEmpty()) text = ButtonChrome.face(style, label, destructive)
    }

    override fun setSelected(selected: Boolean) {
        super.setSelected(selected)
        @Suppress("SENSELESS_COMPARISON") // called from the super constructor before press exists
        if (press != null) { press.selected = selected; applyLabelColor() }
    }

    override fun setEnabled(enabled: Boolean) {
        super.setEnabled(enabled)
        @Suppress("SENSELESS_COMPARISON")
        if (press != null) { press.enabledState = enabled; applyLabelColor() }
    }

    private fun applyLabelColor() {
        @Suppress("SENSELESS_COMPARISON")
        if (press == null) return
        val c = ButtonChrome.labelColor(press, isEnabled, isSelected)
        setTextColor(c)
        // Icons in the label (e.g. the external-link arrow) follow the label colour
        compoundDrawableTintList = android.content.res.ColorStateList.valueOf(c)
    }

    private fun dp(v: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()
}
