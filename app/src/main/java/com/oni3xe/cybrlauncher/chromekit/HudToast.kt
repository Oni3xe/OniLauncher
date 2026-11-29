package com.oni3xe.cybrlauncher.chromekit

import com.oni3xe.cybrlauncher.chromekit.theme.ThemeColor
import com.oni3xe.cybrlauncher.chromekit.theme.ThemeRole
import android.app.Activity
import android.graphics.Rect
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import com.oni3xe.cybrlauncher.ChamferedFrame
import com.oni3xe.cybrlauncher.R

/**
 * chromekit toast, in the activity's own window (not a system toast, which draws its own bubble):
 * bottom, just above [above] (the action bar) or the bottom gutter; `scrim` fill, 1dp `red.dim`
 * frame with 6dp cuts on the top-start and bottom-end corners, cyan `> ` prefix and `text` body. Error toasts get a
 * magenta frame and a magenta `!! ` prefix. Shown for [Tokens.Motion.TOAST_MS]; reveals and hides
 * in 4 steps (none under reduce motion). A new toast replaces the one on screen.
 */
object HudToast {
    private const val STEPS = 4

    fun show(activity: Activity, message: String, error: Boolean = false, above: View? = null) {
        val content = activity.findViewById<ViewGroup>(android.R.id.content) as? FrameLayout ?: return
        content.findViewWithTag<View>(TAG)?.let { content.removeView(it) }
        val dm = activity.resources.displayMetrics
        fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, dm).toInt()
        val prefix = if (error) "!! " else "> "
        val tv = TextView(activity).apply {
            tag = TAG
            text = SpannableStringBuilder(prefix + message).apply {
                setSpan(ForegroundColorSpan(if (error) ThemeRole.ERROR else ThemeColor.CYAN), 0, prefix.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            setTextColor(ThemeColor.TEXT)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, Tokens.Type.LOG_SP + 1f) // JetBrains Mono 13sp (data)
            try { typeface = activity.resources.getFont(R.font.jetbrains_mono_regular) } catch (_: Exception) {}
            val f = ChamferedFrame.attach(this, Tokens.Shape.CHAMFER_DP, 0f, if (error) ThemeRole.ERROR else ThemeRole.BORDER,
                fill = ThemeColor.SCRIM, contentPadDp = Tokens.Space.S12.toFloat(), keepBorder = error)
            val o = f.outerPx().toInt()
            setPadding(dp(12f) + o, dp(10f) + o, dp(12f) + o, dp(10f) + o)
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        val g = dp(Tokens.Space.GUTTER.toFloat())
        val lp = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM)
        lp.leftMargin = g; lp.rightMargin = g
        // Above the action bar: its top, measured from the bottom of the content frame.
        val loc = IntArray(2); val cloc = IntArray(2)
        content.getLocationInWindow(cloc)
        lp.bottomMargin = if (above != null && above.isShown) {
            above.getLocationInWindow(loc)
            (cloc[1] + content.height - loc[1]).coerceAtLeast(0) + dp(Tokens.Space.S8.toFloat())
        } else dp(Tokens.Space.S24.toFloat())
        content.addView(tv, lp)
        val reduce = try {
            android.provider.Settings.Global.getFloat(activity.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        } catch (_: Exception) { false }
        fun step(shown: Int) {
            val h = tv.height
            tv.clipBounds = if (shown >= STEPS || h == 0) null else Rect(0, h - h * shown / STEPS, tv.width, h)
        }
        if (!reduce) {
            tv.clipBounds = Rect() // hidden until the first step
            for (i in 1..STEPS) tv.postDelayed({ step(i) }, Tokens.Motion.PANEL_OPEN_MS / STEPS * i)
        }
        val closeAt = Tokens.Motion.TOAST_MS
        if (!reduce) for (i in 1..STEPS) tv.postDelayed({ step(STEPS - i) }, closeAt + Tokens.Motion.PANEL_CLOSE_MS / STEPS * (i - 1))
        tv.postDelayed({ content.removeView(tv) }, closeAt + if (reduce) 0 else Tokens.Motion.PANEL_CLOSE_MS)
    }

    private const val TAG = "chromekit.toast"
}
