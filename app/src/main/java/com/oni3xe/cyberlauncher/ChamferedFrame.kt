package com.oni3xe.cyberlauncher

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.util.TypedValue
import android.view.View
import androidx.core.graphics.ColorUtils
import kotlin.math.min

/**
 * A 45-degree chamfered (not rounded) frame with a 1dp border and a faint outer glow,
 * in the style of a Hyprland window. Used for the now-playing panel and its toggle.
 */
class ChamferedFrame : Drawable() {

    var borderColor: Int = 0xFFFF646D.toInt()
        set(value) { field = value; invalidateSelf() }
    var fillColor: Int = FILL
        set(value) { field = value; invalidateSelf() }
    var chamferPx: Float = 0f
        set(value) { field = value; invalidateSelf() }
    var strokePx: Float = 1f
        set(value) { field = value; invalidateSelf() }
    var glowPx: Float = 0f
        set(value) { field = value; invalidateSelf() }

    private val path = Path()
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.MITER
        strokeMiter = 8f
    }
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.MITER
        strokeMiter = 8f
    }

    /** Inset from the view edge to the inner content, past the glow and chamfer. */
    fun contentInset(): Int = (glowPx + chamferPx).toInt().coerceAtLeast(0)

    override fun draw(canvas: Canvas) {
        val inset = glowPx + strokePx / 2f
        val r = RectF(bounds)
        r.inset(inset, inset)
        if (r.width() <= strokePx || r.height() <= strokePx) return
        val c = chamferPx.coerceAtMost(min(r.width(), r.height()) / 2f)
        build(path, r, c)

        fillPaint.color = fillColor
        canvas.drawPath(path, fillPaint)

        if (glowPx > 0f) {
            // Two faint strokes around the edge, instead of a software blur
            glowPaint.color = ColorUtils.setAlphaComponent(borderColor, 0x24)
            glowPaint.strokeWidth = glowPx
            canvas.drawPath(path, glowPaint)
            glowPaint.color = ColorUtils.setAlphaComponent(borderColor, 0x3A)
            glowPaint.strokeWidth = glowPx * 0.4f
            canvas.drawPath(path, glowPaint)
        }

        strokePaint.color = borderColor
        strokePaint.strokeWidth = strokePx
        canvas.drawPath(path, strokePaint)
    }

    override fun setAlpha(alpha: Int) {
        fillPaint.alpha = alpha
        strokePaint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        fillPaint.colorFilter = colorFilter
        strokePaint.colorFilter = colorFilter
        glowPaint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    companion object {
        // Very dark, slightly open so a wallpaper can show through
        const val FILL = 0xD0000000.toInt()

        fun attach(
            view: View,
            chamferDp: Float,
            glowDp: Float,
            border: Int,
            fill: Int = FILL,
            contentPadDp: Float? = null,
        ): ChamferedFrame {
            val dm = view.resources.displayMetrics
            fun px(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, dm)
            val frame = (view.background as? ChamferedFrame) ?: ChamferedFrame()
            frame.chamferPx = px(chamferDp)
            frame.glowPx = px(glowDp)
            frame.strokePx = px(1f)
            frame.borderColor = border
            frame.fillColor = fill
            val inset = (contentPadDp?.let { px(it) } ?: (frame.glowPx + frame.chamferPx)).toInt()
            if (view.paddingLeft != inset || view.paddingTop != inset) {
                view.setPadding(inset, inset, inset, inset)
            }
            if (view.background !== frame) view.background = frame
            return frame
        }

        private fun build(path: Path, r: RectF, c: Float) {
            path.reset()
            path.moveTo(r.left + c, r.top)
            path.lineTo(r.right - c, r.top)
            path.lineTo(r.right, r.top + c)
            path.lineTo(r.right, r.bottom - c)
            path.lineTo(r.right - c, r.bottom)
            path.lineTo(r.left + c, r.bottom)
            path.lineTo(r.left, r.bottom - c)
            path.lineTo(r.left, r.top + c)
            path.close()
        }
    }
}
