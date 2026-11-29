package com.oni3xe.cybrlauncher.chromekit

import com.oni3xe.cybrlauncher.chromekit.theme.ThemeColor
import com.oni3xe.cybrlauncher.chromekit.theme.ThemeRole
import android.content.Context
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import androidx.appcompat.widget.AppCompatTextView
import com.oni3xe.cybrlauncher.R

/**
 * chromekit button: `[ LABEL ]` in caps, label type, square, 40dp visual inside a 48dp touch
 * target, with the full state model from [HudPressDrawable] (pressed latch, phosphor step-off,
 * KEYBOARD_TAP haptic, glow, selected, dashed disabled). Labels are never truncated.
 *
 * Set [label] (plain text, no brackets); destructive actions pass `destructive = true` to read `[ ! LABEL ]`.
 */
class HudButton @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null,
) : AppCompatTextView(context, attrs) {

    private val press = HudPressDrawable(resources.displayMetrics, HudPressDrawable.Style.BUTTON)

    var label: String = ""
        private set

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
        val pad = dp(Tokens.Layout.BUTTON_PADDING_H_DP)
        setPadding(pad, 0, pad, 0)
        setTextSize(TypedValue.COMPLEX_UNIT_SP, Tokens.Type.LABEL_SP)
        letterSpacing = Tokens.Type.LABEL_TRACKING_SP / Tokens.Type.LABEL_SP
        try { typeface = resources.getFont(R.font.rajdhani_semibold) } catch (_: Exception) {}
        press.onVisual = { applyLabelColor() }
        applyLabelColor()
        text?.toString()?.takeIf { it.isNotEmpty() }?.let { setLabel(it) }
    }

    fun setLabel(text: String, destructive: Boolean = false) {
        label = text
        val caps = text.trim().removePrefix("[").removeSuffix("]").trim().uppercase()
        this.text = if (destructive) "[ ! $caps ]" else "[ $caps ]"
        if (contentDescription == null) contentDescription = text.trim()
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
        val c = when {
            !isEnabled -> ThemeColor.DISABLED
            press.visual == HudPressDrawable.Visual.PRESSED -> ThemeRole.ON_FILL
            press.visual == HudPressDrawable.Visual.DECAY -> ThemeColor.RED
            isSelected -> ThemeRole.SELECTED
            else -> ThemeRole.COMMAND
        }
        setTextColor(c)
        // Icons in the label (e.g. the external-link arrow) follow the label colour
        compoundDrawableTintList = android.content.res.ColorStateList.valueOf(c)
    }

    private fun dp(v: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()
}
