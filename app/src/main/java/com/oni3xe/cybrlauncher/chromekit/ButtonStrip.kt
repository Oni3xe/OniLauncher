package com.oni3xe.cybrlauncher.chromekit

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import com.oni3xe.chromekit.theme.ButtonStyle
import com.oni3xe.cybrlauncher.PanelCut
import com.oni3xe.cybrlauncher.chromekit.theme.ActiveTheme
import com.oni3xe.cybrlauncher.chromekit.theme.ThemeColor

/**
 * The Views side of chromekit's [HudButtonRow] / [HudTabRow]. Classic and Terminal leave each
 * button's own chrome alone. Segmented, with two or more visible buttons, merges them: one shared
 * outline, a 1dp divider, square inner corners, and 45° cuts only on the outer ends.
 */
object ButtonStrip {
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.MITER
    }
    private val path = Path()
    private val union = RectF()

    fun buttons(row: ViewGroup): List<View> = buildList {
        for (i in 0 until row.childCount) {
            val v = row.getChildAt(i)
            if (v.visibility != View.VISIBLE) continue
            val bg = v.background as? HudPressDrawable ?: continue
            if (bg.isButton) add(v)
        }
    }

    /** Marks each visible button as a strip segment, or clears that when they stay separate. */
    fun mark(row: ViewGroup) {
        val views = buttons(row)
        val merge = ActiveTheme.buttonStyle == ButtonStyle.Segmented && views.size >= 2
        views.forEachIndexed { i, v ->
            val press = v.background as HudPressDrawable
            press.stripMember = merge
            press.segmentPlace = if (merge) ButtonChrome.segmentPlace(i, views.size) else ButtonChrome.SegmentPlace.ONLY
        }
    }

    /** Shared outline and dividers. No-op unless Segmented has at least two segments. */
    fun draw(canvas: Canvas, row: ViewGroup) {
        if (ActiveTheme.buttonStyle != ButtonStyle.Segmented) return
        val views = buttons(row)
        if (views.size < 2) return
        val dm = row.resources.displayMetrics
        fun px(dp: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, dm)
        val border = px(Tokens.Shape.BORDER_DP)
        val band = px(ButtonChrome.visualHeightDp(ActiveTheme.buttonSize))
        val cut = px(ButtonChrome.cutDp(ActiveTheme.buttonSize))
        val rtl = row.layoutDirection == View.LAYOUT_DIRECTION_RTL
        var left = Float.MAX_VALUE
        var right = -Float.MAX_VALUE
        var top = 0f
        for (v in views) {
            val t = v.top + ((v.height - band) / 2f).coerceAtLeast(0f)
            if (v.left < left) left = v.left.toFloat()
            if (v.right > right) right = v.right.toFloat()
            top = t
        }
        union.set(left, top, right, top + band)
        val enabled = views.any { it.isEnabled }
        stroke.strokeWidth = border
        stroke.color = if (enabled) ThemeColor.RED_DIM else ThemeColor.DISABLED
        stroke.pathEffect = if (enabled) null else DashPathEffect(
            floatArrayOf(px(Tokens.Shape.DISABLED_DASH_DP[0]), px(Tokens.Shape.DISABLED_DASH_DP[1])), 0f,
        )
        PanelCut.path(path, union, cut, rtl, -border / 2f)
        canvas.drawPath(path, stroke)
        stroke.pathEffect = null
        for (i in 0 until views.size - 1) {
            val v = views[i]
            val x = if (rtl) v.left.toFloat() else v.right.toFloat()
            canvas.drawLine(x, union.top, x, union.bottom, stroke)
        }
    }
}
