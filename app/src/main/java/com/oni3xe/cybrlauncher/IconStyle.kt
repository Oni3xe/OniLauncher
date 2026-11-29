package com.oni3xe.cybrlauncher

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
import com.oni3xe.cybrlauncher.chromekit.Tokens
import kotlin.math.min

/**
 * App icon colour and shape, applied to list/grid rows, favourites, the auto-launch icon, and any
 * other [AppAdapter] (e.g. the "choose app" dialog).
 *
 * Shape is applied by redrawing the icon through a mask. [ImageView.clipToOutline] is not enough:
 * most modern icons are [AdaptiveIconDrawable]s, which already clip themselves to the phone's
 * default mask, so clipping the view around that already-shaped artwork has no visible effect.
 * For adaptive icons we draw the background and foreground layers ourselves, with our mask.
 *
 * Colour follows the icon colour setting (original, tint, or grayscale). Shape is applied either way.
 *
 * chromekit 1.2 shapes: rounded square, circle, or square. Square gets the panel cut, straight 45°
 * cuts on the top-start and bottom-end corners ([Tokens.Shape.CHAMFER_DP], mirrored in RTL); the
 * rounded square and circle are the only curves (an icon shape, never a panel). The artwork is
 * scaled into the area inside the frame and masked to the shape, so nothing reaches the frame.
 */
object IconStyle {

    const val COLOR_GRAYSCALE = "grayscale"
    const val COLOR_ORIGINAL = "original"
    const val COLOR_TINT = "tint"

    const val SHAPE_ROUNDED = "rounded"
    const val SHAPE_CIRCLE = "circle"
    const val SHAPE_SQUARE = "square"

    /** The shapes on offer, in picker order. (original and squircle were removed in 1.2.) */
    val SHAPES = listOf(SHAPE_ROUNDED, SHAPE_CIRCLE, SHAPE_SQUARE)

    const val DEFAULT_FRAME_ON = true

    fun colorLabel(mode: String) = when (mode) {
        COLOR_ORIGINAL -> "original"
        COLOR_TINT -> "tint"
        else -> "grayscale"
    }

    fun shapeLabel(shape: String) = when (shape) {
        SHAPE_CIRCLE -> "circle"
        SHAPE_SQUARE -> "square"
        else -> "rounded square"
    }

    fun apply(icon: ImageView, ctx: Context = icon.context) {
        val src = unwrap(icon.drawable) ?: return
        val shape = Prefs.iconShape(ctx)
        val framed = Prefs.iconFrameEnabled(ctx)
        val density = ctx.resources.displayMetrics.density
        val stroke = 2f * density
        val chamfer = if (shape == SHAPE_SQUARE) Tokens.Shape.CHAMFER_DP * density else 0f
        val drawable = ShapedIconDrawable(src, shape, framed, Prefs.iconFrame(ctx), stroke, chamfer)
        icon.setImageDrawable(drawable)
        icon.scaleType = ImageView.ScaleType.FIT_CENTER
        icon.clipToOutline = false
        icon.colorFilter = colorFilter(ctx)
    }

    fun colorFilter(ctx: Context): ColorFilter? {
        return when (Prefs.iconColorMode(ctx)) {
            COLOR_ORIGINAL -> null
            COLOR_TINT -> tintFilter(Prefs.iconTint(ctx))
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
 * Draws [source] scaled into the area inside the frame and masked to [shape]. Copies of the artwork
 * are used so the cached app icon in [AppRepository] is never mutated (its bounds and colour filter
 * stay as they were).
 */
private class ShapedIconDrawable(
    val source: Drawable,
    private val shape: String,
    private val framed: Boolean = false,
    private val frameColor: Int,
    private val strokeWidth: Float = 0f,
    private val chamferPx: Float = 0f,
) : Drawable() {

    private val adaptive = peekAdaptive(source)
    // Copies: setBounds / setColorFilter must not touch the shared AppInfo.icon
    private val bg = copy(adaptive?.background)
    private val fg = copy(adaptive?.foreground)
    private val plain = if (adaptive != null) null else copy(source)

    private val path = Path()
    private val strokePath = Path()
    private val pathRect = RectF()
    private val inner = RectF()
    private val artRect = Rect()
    // Scratch for rebuilding the cached paths; only touched when the bounds change, never per frame.
    private val shapeRect = RectF()
    private val cut = Path()
    private val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
    // The mask is composited as a whole layer, so everything outside the shape is cleared too.
    // (Drawing the path itself with DST_IN only touches the pixels inside it, which let the square
    // corners of some artwork spill past round and rounded frames.)
    private val maskLayerPaint = Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
    private val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.MITER
        strokeMiter = 8f
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        if (b.isEmpty) return
        updatePath(b)
        val l = b.left.toFloat(); val t = b.top.toFloat(); val r = b.right.toFloat(); val bt = b.bottom.toFloat()
        val layer = canvas.saveLayer(l, t, r, bt, null)
        drawArtwork(canvas)
        val mask = canvas.saveLayer(l, t, r, bt, maskLayerPaint)
        canvas.drawPath(path, maskPaint)
        canvas.restoreToCount(mask)
        canvas.restoreToCount(layer)
        if (framed) {
            framePaint.color = frameColor
            framePaint.strokeWidth = strokeWidth
            canvas.drawPath(strokePath, framePaint)
        }
    }

    /** The artwork fills [inner] (inside the frame), never the frame itself. */
    private fun drawArtwork(canvas: Canvas) {
        inner.round(artRect)
        if (bg != null || fg != null) {
            // Adaptive layers are 25% larger than the viewport on each side (the safe zone)
            val inset = (min(artRect.width(), artRect.height()) * AdaptiveIconDrawable.getExtraInsetFraction()).toInt()
            val l = artRect.left - inset; val t = artRect.top - inset
            val r = artRect.right + inset; val bot = artRect.bottom + inset
            bg?.let { it.setBounds(l, t, r, bot); it.draw(canvas) }
            fg?.let { it.setBounds(l, t, r, bot); it.draw(canvas) }
        } else {
            plain?.let { it.setBounds(artRect); it.draw(canvas) }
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
        inner.set(r)
        inner.inset(maskInset, maskInset)
        addShape(r, path, maskInset)
        if (framed) addShape(r, strokePath, strokeInset)
    }

    private fun addShape(bounds: RectF, out: Path, inset: Float) {
        val r = shapeRect.apply { set(bounds) }
        if (inset > 0f) r.inset(inset, inset)
        when (shape) {
            IconStyle.SHAPE_CIRCLE -> out.addOval(r, Path.Direction.CW)
            IconStyle.SHAPE_SQUARE -> {
                // The cut is sized on the outer bounds; an inset rect gets the cut that keeps its
                // edges parallel to the outer ones, so the frame and the mask stay concentric.
                val c = IconChamfer.insetCut(chamferPx, inset)
                if (c > 0f) out.set(IconChamfer.path(cut, r, c, rtl())) else out.addRect(r, Path.Direction.CW)
            }
            else -> {
                val rad = min(r.width(), r.height()) * 0.22f
                out.addRoundRect(r, rad, rad, Path.Direction.CW)
            }
        }
    }

    private fun rtl() = layoutDirection == android.util.LayoutDirection.RTL

    private val lastPathRect = RectF()

    override fun onBoundsChange(bounds: Rect) {
        lastPathRect.setEmpty()
        path.reset()
    }

    override fun onLayoutDirectionChanged(layoutDirection: Int): Boolean {
        // The cuts are top-start and bottom-end: rebuild the cached paths for the other corners.
        lastPathRect.setEmpty()
        path.reset()
        return true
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

/**
 * The chromekit 1.2 cut for square app icons: [r] with straight 45° cuts of [c] px on the top-start
 * and bottom-end corners (top-left + bottom-right, or top-right + bottom-left in RTL). [corners] is
 * the geometry, kept pure so it is unit tested.
 */
internal object IconChamfer {
    /** The polygon as x,y pairs, clockwise from the end of the top-start cut on the top edge. */
    fun corners(l: Float, t: Float, r: Float, b: Float, c: Float, rtl: Boolean): FloatArray {
        val k = c.coerceIn(0f, min(r - l, b - t) / 2f)
        return if (!rtl) floatArrayOf(l + k, t, r, t, r, b - k, r - k, b, l, b, l, t + k)
        else floatArrayOf(l, t, r - k, t, r, t + k, r, b, l + k, b, l, b - k)
    }

    /** Cut for a rect inset by [inset] inside bounds cut by [c], with the cut line moved by [inset] too. */
    fun insetCut(c: Float, inset: Float): Float = (c - (2f - SQRT2) * inset).coerceAtLeast(0f)

    private const val SQRT2 = 1.4142135f

    fun path(out: Path, r: RectF, c: Float, rtl: Boolean): Path {
        val p = corners(r.left, r.top, r.right, r.bottom, c, rtl)
        out.reset()
        out.moveTo(p[0], p[1])
        var i = 2
        while (i < p.size) { out.lineTo(p[i], p[i + 1]); i += 2 }
        out.close()
        return out
    }
}
