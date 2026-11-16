package com.minimal.launcher

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.widget.ImageView
import kotlin.math.min

/**
 * App icon colour and shape, applied to list/grid rows, the auto-launch icon, and any other
 * [AppAdapter] (e.g. the "choose app" dialog).
 *
 * Shape is applied by redrawing the icon through a mask. [ImageView.clipToOutline] is not enough:
 * most modern icons are [AdaptiveIconDrawable]s, which already clip themselves to the phone's
 * default mask, so clipping the view around that already-shaped artwork has no visible effect.
 * For adaptive icons we draw the background and foreground layers ourselves, with our mask.
 *
 * MinimalSF Extended's "coloured app icons" still wins when it's on: icons stay in their
 * original colours, same as before this setting existed. Shape is applied either way.
 */
object IconStyle {

    const val COLOR_GRAYSCALE = "grayscale"
    const val COLOR_ORIGINAL = "original"
    const val COLOR_TINT = "tint"

    const val SHAPE_ORIGINAL = "original"
    const val SHAPE_CIRCLE = "circle"
    const val SHAPE_SQUIRCLE = "squircle"
    const val SHAPE_ROUNDED = "rounded"
    const val SHAPE_SQUARE = "square"

    const val DEFAULT_TINT = "#FF646D"
    const val DEFAULT_FRAME = DEFAULT_TINT
    const val DEFAULT_FRAME_ON = true

    fun colorLabel(mode: String) = when (mode) {
        COLOR_ORIGINAL -> "original"
        COLOR_TINT -> "tint"
        else -> "grayscale"
    }

    fun shapeLabel(shape: String) = when (shape) {
        SHAPE_CIRCLE -> "circle"
        SHAPE_SQUIRCLE -> "squircle"
        SHAPE_ROUNDED -> "rounded square"
        SHAPE_SQUARE -> "square"
        else -> "original"
    }

    fun apply(icon: ImageView, ctx: Context = icon.context) {
        val src = unwrap(icon.drawable) ?: return
        val shape = Prefs.iconShape(ctx)
        val framed = Prefs.iconFrameEnabled(ctx)
        val drawable = if (shape == SHAPE_ORIGINAL && !framed) {
            src
        } else {
            val color = parseHex(Prefs.iconFrameHex(ctx)) ?: parseHex(DEFAULT_FRAME) ?: Color.parseColor(DEFAULT_FRAME)
            val stroke = 2f * ctx.resources.displayMetrics.density
            ShapedIconDrawable(src, shape, framed, color, stroke)
        }
        icon.setImageDrawable(drawable)
        icon.scaleType = ImageView.ScaleType.FIT_CENTER
        icon.clipToOutline = false
        icon.colorFilter = colorFilter(ctx)
    }

    fun colorFilter(ctx: Context): ColorFilter? {
        // The optional plugin's toggle keeps the pre-existing behaviour when it's on
        if (Extended.flags(ctx).colourIcons) return null
        return when (Prefs.iconColorMode(ctx)) {
            COLOR_ORIGINAL -> null
            COLOR_TINT -> tintFilter(parseHex(Prefs.iconTintHex(ctx)) ?: parseHex(DEFAULT_TINT) ?: Color.WHITE)
            else -> GRAYSCALE
        }
    }

    /** Peel off our wrapper so we can re-apply or restore the original drawable. */
    private fun unwrap(d: Drawable?): Drawable? {
        var cur = d ?: return null
        while (cur is ShapedIconDrawable) cur = cur.source
        return cur
    }

    private val GRAYSCALE = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) })

    /** Desaturate, then colourise so glyph detail remains visible. */
    private fun tintFilter(color: Int): ColorMatrixColorFilter {
        val r = Color.red(color) / 255f
        val g = Color.green(color) / 255f
        val b = Color.blue(color) / 255f
        val a = Color.alpha(color) / 255f
        val lr = 0.213f; val lg = 0.715f; val lb = 0.072f
        return ColorMatrixColorFilter(ColorMatrix(floatArrayOf(
            lr * r, lg * r, lb * r, 0f, 0f,
            lr * g, lg * g, lb * g, 0f, 0f,
            lr * b, lg * b, lb * b, 0f, 0f,
            0f,     0f,     0f,     a,  0f
        )))
    }

    /** Accepts #RGB, #RRGGBB, #AARRGGBB, with or without '#'. */
    fun parseHex(raw: String): Int? {
        val t = raw.trim().removePrefix("#")
        val hex = when (t.length) {
            3 -> buildString { t.forEach { c -> append(c); append(c) } }.let { "FF$it" }
            6 -> "FF$t"
            8 -> t
            else -> return null
        }
        if (hex.any { it !in "0123456789abcdefABCDEF" }) return null
        return hex.toLong(16).toInt()
    }

    fun formatHex(color: Int): String {
        val body = color and 0xFFFFFF
        return if (Color.alpha(color) == 0xFF) "#%06X".format(body) else "#%08X".format(color)
    }
}

/**
 * Draws [source] clipped to [shape]. Copies of the artwork are used so the cached app icon
 * in [AppRepository] is never mutated (its bounds and colour filter stay as they were).
 */
private class ShapedIconDrawable(
    val source: Drawable,
    private val shape: String,
    private val framed: Boolean = false,
    private val frameColor: Int = Color.WHITE,
    private val strokeWidth: Float = 0f,
) : Drawable() {

    private val adaptive = peekAdaptive(source)
    // Copies: setBounds / setColorFilter must not touch the shared AppInfo.icon
    private val bg = copy(adaptive?.background)
    private val fg = copy(adaptive?.foreground)
    private val plain = if (adaptive != null) null else copy(source)
    // Full copy used when the shape is "original", so the system mask is left alone
    private val selfMasked = if (shape == IconStyle.SHAPE_ORIGINAL) copy(source) else null

    private val path = Path()
    private val strokePath = Path()
    private val pathRect = RectF()
    private val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
    }
    private val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        updatePath(b)
        if (shape != IconStyle.SHAPE_ORIGINAL) {
            val layer = canvas.saveLayer(b.left.toFloat(), b.top.toFloat(), b.right.toFloat(), b.bottom.toFloat(), null)
            drawArtwork(canvas, b)
            canvas.drawPath(path, maskPaint)
            canvas.restoreToCount(layer)
        } else {
            selfMasked?.let { it.setBounds(b); it.draw(canvas) }
        }
        if (framed) {
            framePaint.color = frameColor
            framePaint.strokeWidth = strokeWidth
            canvas.drawPath(strokePath, framePaint)
        }
    }

    private fun drawArtwork(canvas: Canvas, b: Rect) {
        if (bg != null || fg != null) {
            // Adaptive layers are 25% larger than the viewport on each side (the safe zone)
            val inset = (min(b.width(), b.height()) * AdaptiveIconDrawable.getExtraInsetFraction()).toInt()
            val l = b.left - inset; val t = b.top - inset
            val r = b.right + inset; val bot = b.bottom + inset
            bg?.let { it.setBounds(l, t, r, bot); it.draw(canvas) }
            fg?.let { it.setBounds(l, t, r, bot); it.draw(canvas) }
        } else {
            plain?.let { it.setBounds(b); it.draw(canvas) }
        }
    }

    private fun updatePath(b: Rect) {
        val r = pathRect.apply { set(b) }
        if (pathRect == lastPathRect && !path.isEmpty) return
        lastPathRect.set(r)
        path.reset()
        strokePath.reset()
        val maxInset = (min(r.width(), r.height()) / 2f - 1f).coerceAtLeast(0f)
        val maskInset = if (framed) strokeWidth.coerceAtMost(maxInset) else 0f
        val strokeInset = if (framed) (strokeWidth / 2f).coerceAtMost(maxInset) else 0f
        addShape(r, path, maskInset)
        if (framed) addShape(r, strokePath, strokeInset)
    }

    private fun addShape(bounds: RectF, out: Path, inset: Float) {
        val r = RectF(bounds)
        if (inset > 0f) r.inset(inset, inset)
        when (shape) {
            IconStyle.SHAPE_CIRCLE -> out.addOval(r, Path.Direction.CW)
            IconStyle.SHAPE_ROUNDED -> {
                val rad = min(r.width(), r.height()) * 0.22f
                out.addRoundRect(r, rad, rad, Path.Direction.CW)
            }
            IconStyle.SHAPE_SQUARE -> out.addRect(r, Path.Direction.CW)
            IconStyle.SHAPE_ORIGINAL -> addOriginalPath(r, out)
            else -> squircle(r, out)
        }
    }

    private fun addOriginalPath(r: RectF, out: Path) {
        val src = selfMasked
        if (src is AdaptiveIconDrawable) {
            src.setBounds(r.left.toInt(), r.top.toInt(), r.right.toInt(), r.bottom.toInt())
            out.set(src.iconMask)
        } else {
            out.addRect(r, Path.Direction.CW)
        }
    }

    private val lastPathRect = RectF()

    /**
     * Four cubic curves through the midpoints of the sides. A handle of 0.55 is a circle;
     * a higher value stays closer to the box, which reads as a squircle.
     */
    private fun squircle(r: RectF, out: Path) {
        val cx = r.centerX(); val cy = r.centerY()
        val ax = r.width() / 2f; val ay = r.height() / 2f
        val k = 0.78f
        out.moveTo(cx, r.top)
        out.cubicTo(cx + ax * k, r.top, r.right, cy - ay * k, r.right, cy)
        out.cubicTo(r.right, cy + ay * k, cx + ax * k, r.bottom, cx, r.bottom)
        out.cubicTo(cx - ax * k, r.bottom, r.left, cy + ay * k, r.left, cy)
        out.cubicTo(r.left, cy - ay * k, cx - ax * k, r.top, cx, r.top)
        out.close()
    }

    override fun onBoundsChange(bounds: Rect) {
        lastPathRect.setEmpty()
        path.reset()
    }

    override fun setAlpha(alpha: Int) {
        bg?.alpha = alpha; fg?.alpha = alpha; plain?.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        // Only the copies, never the shared source
        bg?.colorFilter = colorFilter; fg?.colorFilter = colorFilter; plain?.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity() = PixelFormat.TRANSLUCENT

    override fun getIntrinsicWidth() = source.intrinsicWidth
    override fun getIntrinsicHeight() = source.intrinsicHeight

    companion object {
        private fun peekAdaptive(d: Drawable): AdaptiveIconDrawable? {
            var cur: Drawable? = d
            repeat(6) {
                when (val c = cur) {
                    null -> return null
                    is AdaptiveIconDrawable -> return c
                    is android.graphics.drawable.DrawableWrapper -> cur = c.drawable
                    is android.graphics.drawable.InsetDrawable -> cur = c.drawable
                    else -> return null
                }
            }
            return null
        }

        private fun copy(d: Drawable?): Drawable? =
            d?.constantState?.newDrawable()?.mutate() ?: d?.mutate()
    }
}
