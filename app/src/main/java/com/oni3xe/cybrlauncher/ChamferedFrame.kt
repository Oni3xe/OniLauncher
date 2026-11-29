package com.oni3xe.cybrlauncher

import com.oni3xe.chromekit.views.GlassBlur
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.util.TypedValue
import android.view.View
import android.view.ViewTreeObserver
import androidx.core.graphics.ColorUtils
import com.oni3xe.cybrlauncher.chromekit.theme.ActiveTheme
import com.oni3xe.cybrlauncher.chromekit.theme.LauncherThemeInfo
import com.oni3xe.cybrlauncher.chromekit.theme.LauncherThemes
import com.oni3xe.cybrlauncher.chromekit.theme.ThemeColor
import com.oni3xe.cybrlauncher.chromekit.theme.ThemeRole
import kotlin.math.max
import kotlin.math.min

/**
 * A chromekit frame: 1dp border, straight 45° cuts on the top-start and bottom-end corners
 * ([PanelCut], mirrored in RTL; 6dp on menus, toasts, dialogs and the screen frame, the 10dp panel
 * cut on panels), a scrim fill and an optional faint outer glow. Used for the settings panels and
 * screen frame, the now-playing panel, the todo panel, the nav bar, the search bar, menus, toasts
 * and every dialog.
 *
 * It follows the active theme's toggles at draw time:
 * - Glass: translucent fill (the theme surfaces already carry the glass alpha) and, with [backdrop],
 *   the blurred wallpaper behind the panel ([Wallpaper.drawBackdrop]; a software blur, so it works
 *   below API 31 as well; [backdropAlpha] below 1 for a less blurred look). The frame colour does
 *   not change.
 * - Shadow: a soft glow in the theme's primary colour, brightest at the border and fading smoothly
 *   outward along the cut outline ([ShadowBands]: strokes of at most 1px, never a shadow layer),
 *   and a 1dp primary frame. Shadow off draws nothing outside the frame.
 * Where the glow goes ([shadowMode]): [ShadowMode.ROOM] (panels) draws it inside the bounds, the
 * frame inset by [outerPx], a constant room (see [attach]); [ShadowMode.OUTSIDE] (the search bar)
 * draws it outside the bounds, so the parent must not clip children; [ShadowMode.INSIDE] (the
 * full-screen settings frame, which has no room outside) draws it inward from the frame line.
 */
class ChamferedFrame : Drawable() {

    var borderColor: Int = ThemeRole.BORDER
        set(value) { field = value; invalidateSelf() }
    var fillColor: Int = ThemeColor.SCRIM
        set(value) { field = value; invalidateSelf() }
    var chamferPx: Float = 0f
        set(value) { field = value; invalidateSelf() }
    var strokePx: Float = 1f
        set(value) { field = value; invalidateSelf() }
    var glowPx: Float = 0f
        set(value) { field = value; invalidateSelf() }
    /** Shadow allowed (off for frames that never glow, e.g. a frame nested in another frame). */
    var allowShadow: Boolean = true
        set(value) { field = value; invalidateSelf() }
    /** Where the Shadow glow is drawn (see the class doc). */
    var shadowMode: ShadowMode = ShadowMode.ROOM
        set(value) { field = value; invalidateSelf() }
    /** Glass: draw the blurred wallpaper behind the panel (panels in the activity window only). */
    var backdrop: Boolean = false
        set(value) { field = value; invalidateSelf() }
    /** Keep [borderColor] when Shadow is on (e.g. the error toast's magenta frame). */
    var keepBorder: Boolean = false
        set(value) { field = value; invalidateSelf() }
    var density: Float = 1f

    /** The view whose window position maps the backdrop; set by [attach]. */
    private var host: java.lang.ref.WeakReference<View>? = null
    private var scrollHooked = false

    private val path = Path()
    private val glowPath = Path()
    private val rect = RectF()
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

    /**
     * Room kept around the frame for the Shadow glow: the same in every theme and whether Shadow
     * or glass is on ([SHADOW_ROOM_DP]), so panels never move when a toggle changes.
     */
    fun outerPx(): Float =
        if (allowShadow && shadowMode == ShadowMode.ROOM) max(glowPx, SHADOW_ROOM_DP * density) else glowPx

    /** Inset from the view edge to the inner content, past the glow and chamfer. */
    fun contentInset(): Int = (outerPx() + chamferPx).toInt().coerceAtLeast(0)

    /** Glass backdrop opacity: 1 = the blurred wallpaper; lower lets the sharp wallpaper show (less blurred). */
    var backdropAlpha: Float = 1f
        set(value) { field = value; invalidateSelf() }
    private val backdropPaintAlpha get() = (backdropAlpha * 255).toInt().coerceIn(0, 255)

    override fun draw(canvas: Canvas) {
        val outer = outerPx()
        val inset = outer + strokePx / 2f
        rect.set(bounds)
        rect.inset(inset, inset)
        if (rect.width() <= strokePx || rect.height() <= strokePx) return
        val rtl = layoutDirection == android.util.LayoutDirection.RTL
        val c = chamferPx.coerceAtMost(min(rect.width(), rect.height()) / 2f)
        PanelCut.path(path, rect, c, rtl, 0f)

        val glass = ActiveTheme.glassStyle
        val shadowOn = allowShadow && ActiveTheme.shadow
        val primary = ThemeColor.RED

        // Shadow: a smooth glow (bands of at most 1px). Shadow off draws nothing outside the frame.
        val bands = ShadowBands.forFrame(ActiveTheme.theme, ActiveTheme.shadow, allowShadow, density)
        val inward = shadowMode == ShadowMode.INSIDE
        if (!inward) for (i in bands.indices step 3) glow(canvas, rect, c, rtl, bands[i], bands[i + 1], primary, bands[i + 2])

        if (glass != null && backdrop) {
            host?.get()?.let { v ->
                canvas.save()
                canvas.clipPath(path)
                if (backdropAlpha >= 1f) Wallpaper.drawBackdrop(canvas, v)
                else {
                    canvas.saveLayerAlpha(rect.left, rect.top, rect.right, rect.bottom, backdropPaintAlpha)
                    Wallpaper.drawBackdrop(canvas, v)
                    canvas.restore()
                }
                canvas.restore()
            }
        }

        fillPaint.color = fillColor
        canvas.drawPath(path, fillPaint)

        if (inward && bands.isNotEmpty()) {
            // The same fade, inward from the frame line (offsets from the stroke's inner edge)
            canvas.save()
            canvas.clipPath(path)
            // chromekit screenFrameShadowBands(): offsets from the stroke centre here, so the same
            // place from the view edge
            val inner = ShadowBands.inward(bands, strokePx / 2f)
            for (i in inner.indices step 3) glow(canvas, rect, c, rtl, inner[i], inner[i + 1], primary, inner[i + 2])
            canvas.restore()
        }

        // Glass blur style: a subtle light band just inside the frame, brightest at the top-start
        // corner (chromekit GlassBlur.edgeGradient), on the panel's own cut outline
        val blur = ActiveTheme.glassBlur
        if (glass != null && blur != null) {
            val w = blur.edgeWidthDp * density
            PanelCut.path(edgePath, rect, c, rtl, -(strokePx / 2f + w / 2f))
            edgePaint.strokeWidth = w
            val key = listOf(rect.left, rect.top, rect.right, rect.bottom, rtl, ThemeColor.TEXT, blur)
            if (key != edgeKey) {
                edgePaint.shader = GlassBlur.edgeGradient(rect.left, rect.top, rect.right, rect.bottom, rtl, ThemeColor.TEXT, blur)
                edgeKey = key
            }
            canvas.drawPath(edgePath, edgePaint)
        }

        // Glass never changes the frame colour; Shadow turns it primary (not an error toast's frame)
        strokePaint.color = if (shadowOn && !keepBorder) primary else borderColor
        strokePaint.strokeWidth = strokePx
        canvas.drawPath(path, strokePaint)
    }

    private val edgePath = Path()
    private var edgeKey: List<Any>? = null
    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeJoin = Paint.Join.MITER }

    private fun glow(canvas: Canvas, r: RectF, c: Float, rtl: Boolean, offset: Float, width: Float, color: Int, alpha: Float) {
        PanelCut.path(glowPath, r, c, rtl, offset)
        glowPaint.color = ColorUtils.setAlphaComponent(color, (alpha * 255).toInt().coerceIn(0, 255))
        glowPaint.strokeWidth = width
        canvas.drawPath(glowPath, glowPaint)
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

    /** Keeps the glass backdrop lined up while the panel scrolls or moves. */
    fun hook(view: View) {
        host = java.lang.ref.WeakReference(view)
        if (scrollHooked) return
        scrollHooked = true
        Wallpaper.attach(this)
        view.viewTreeObserver.addOnScrollChangedListener(
            ViewTreeObserver.OnScrollChangedListener { if (ActiveTheme.glass && backdrop) invalidateSelf() }
        )
    }

    companion object {
        /**
         * Room kept for the Shadow glow, fixed so panel sizes and margins never change with the
         * shadow tokens. The fade's faint tail past it (radiusDp 10: under 2% alpha) is drawn into
         * the parent where the parent doesn't clip ([unclip]).
         */
        const val SHADOW_ROOM_DP: Float = 8f

        /** Lets a framed [view]'s glow reach past its bounds (and its parent's) without being clipped. */
        fun unclip(view: View, levels: Int = 1) {
            var p = view.parent
            repeat(levels) {
                val g = p as? android.view.ViewGroup ?: return
                g.clipChildren = false
                g.clipToPadding = false
                p = g.parent
            }
        }

        /** The panel cut (chromekit 1.2 themes.json "panel.chamferDp", 10dp). */
        const val PANEL_CHAMFER_DP = LauncherThemes.PANEL_CHAMFER_DP

        /** chromekit scrim: 85% black (translucent in glass mode), so a wallpaper can show through. */
        val FILL: Int get() = ThemeColor.SCRIM

        /**
         * Frames [view]. Padding: [contentPadDp] (or glow + chamfer when null; [topPadDp] for the top
         * edge when given) plus the extra room the Shadow / glass glow needs beyond [glowDp].
         */
        fun attach(
            view: View,
            chamferDp: Float,
            glowDp: Float,
            border: Int,
            fill: Int = FILL,
            contentPadDp: Float? = null,
            backdrop: Boolean = false,
            keepBorder: Boolean = false,
            topPadDp: Float? = null,
            allowShadow: Boolean = true,
        ): ChamferedFrame {
            val dm = view.resources.displayMetrics
            fun px(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, dm)
            val frame = (view.background as? ChamferedFrame) ?: ChamferedFrame()
            frame.density = dm.density
            frame.chamferPx = px(chamferDp)
            frame.glowPx = px(glowDp)
            frame.strokePx = px(1f)
            frame.borderColor = border
            frame.fillColor = fill
            frame.backdrop = backdrop
            frame.keepBorder = keepBorder
            frame.allowShadow = allowShadow
            frame.hook(view)
            val extra = frame.outerPx() - frame.glowPx
            val base = contentPadDp?.let { px(it) } ?: (frame.glowPx + frame.chamferPx)
            val inset = (base + extra).toInt()
            val top = topPadDp?.let { (px(it) + frame.outerPx()).toInt() } ?: inset
            if (view.paddingLeft != inset || view.paddingTop != top || view.paddingRight != inset || view.paddingBottom != inset) {
                view.setPadding(inset, top, inset, inset)
            }
            if (view.background !== frame) view.background = frame
            else frame.invalidateSelf()
            return frame
        }
    }
}

/**
 * The chromekit cut outline: straight 45° cuts on the top-start and bottom-end corners, mirrored in
 * RTL (chromekit `opposingChamferOutline`); there is no single-corner cut. Pure geometry, unit tested.
 */
object PanelCut {
    private const val TWO_MINUS_SQRT2 = 0.58578646f

    /**
     * The outline of the rect [l],[t],[r],[b] grown by [offset] (negative shrinks) as x,y pairs,
     * clockwise from the end of the top-start cut on the top edge. The cut grows with the offset
     * so the outline stays parallel, the same distance away along the cuts as along the edges.
     */
    fun corners(l: Float, t: Float, r: Float, b: Float, c: Float, rtl: Boolean, offset: Float = 0f): FloatArray {
        val x0 = l - offset; val y0 = t - offset; val x1 = r + offset; val y1 = b + offset
        val k = if (c <= 0f) 0f else (c + TWO_MINUS_SQRT2 * offset).coerceIn(0f, min(x1 - x0, y1 - y0) / 2f)
        return if (!rtl) floatArrayOf(x0 + k, y0, x1, y0, x1, y1 - k, x1 - k, y1, x0, y1, x0, y0 + k)
        else floatArrayOf(x0, y0, x1 - k, y0, x1, y0 + k, x1, y1, x0 + k, y1, x0, y1 - k)
    }

    fun path(out: Path, r: RectF, c: Float, rtl: Boolean, offset: Float): Path =
        fill(out, corners(r.left, r.top, r.right, r.bottom, c, rtl, offset))

    private fun fill(out: Path, p: FloatArray): Path {
        out.reset()
        out.moveTo(p[0], p[1])
        var i = 2
        while (i < p.size) { out.lineTo(p[i], p[i + 1]); i += 2 }
        out.close()
        return out
    }
}

/**
 * The Shadow glow as strokes outside the frame, mirroring chromekit `shadowBands()`: (offset of the
 * stroke centre, stroke width, alpha) triples. Bands are at most 1px wide and the alpha eases
 * continuously (edge alpha to the outer alpha over the edge width, then a quadratic fade to 0), so
 * there are no visible steps. Pure math, unit tested.
 */
object ShadowBands {
    private val NONE = FloatArray(0)

    fun of(radius: Float, edge: Float, alpha: Float, edgeAlpha: Float): FloatArray {
        if (radius <= 0f || (alpha <= 0f && edgeAlpha <= 0f)) return NONE
        val e = edge.coerceIn(0f, radius)
        val n = kotlin.math.ceil(radius).toInt().coerceAtLeast(1)
        val w = radius / n
        val out = ArrayList<Float>(n * 3)
        for (i in 0 until n) {
            val d = w * (i + 0.5f)
            val a = when {
                d < e -> edgeAlpha + (alpha - edgeAlpha) * (d / e)
                radius - e <= 0f -> 0f
                else -> { val f = 1f - (d - e) / (radius - e); alpha * f * f }
            }.coerceIn(0f, 1f)
            if (a >= 1f / 255f) { out += d; out += w; out += a }
        }
        return out.toFloatArray()
    }

    /**
     * The screen frame's glow, mirroring chromekit `screenFrameShadowBands()`: the same bands moved
     * inside the frame line, offsets measured from [from] (the view edge in the kit: the border
     * width; here the stroke centre: half of it) inward.
     */
    fun inward(bands: FloatArray, from: Float): FloatArray {
        val out = bands.copyOf()
        for (i in out.indices step 3) out[i] = -(from + out[i])
        return out
    }

    /** What a frame draws: nothing unless Shadow is on and the frame allows it (glass doesn't matter). */
    fun forFrame(theme: LauncherThemeInfo, shadowOn: Boolean, allowShadow: Boolean, density: Float): FloatArray {
        if (!shadowOn || !allowShadow) return NONE
        val s = theme.shadow
        return of(s.radiusDp * density, s.edgeWidthDp * density, s.alpha, s.edgeAlpha)
    }
}

/** Where a [ChamferedFrame] draws its Shadow glow. */
enum class ShadowMode { ROOM, OUTSIDE, INSIDE }
