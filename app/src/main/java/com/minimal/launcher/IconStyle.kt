package com.minimal.launcher

import android.content.Context
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Outline
import android.graphics.Path
import android.graphics.ColorFilter
import android.os.Build
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.ImageView
import kotlin.math.min

/**
 * App icon colour and shape, applied to list/grid rows and the auto-launch icon.
 * MinimalSF Extended's "coloured app icons" still wins when it's on: icons stay in their
 * original colours, same as before this setting existed.
 */
object IconStyle {

    const val COLOR_GRAYSCALE = "grayscale"
    const val COLOR_ORIGINAL = "original"
    const val COLOR_TINT = "tint"

    const val SHAPE_ORIGINAL = "original"
    const val SHAPE_CIRCLE = "circle"
    const val SHAPE_SQUIRCLE = "squircle"
    const val SHAPE_ROUNDED = "rounded"

    const val DEFAULT_TINT = "#FFFFFF"

    fun colorLabel(mode: String) = when (mode) {
        COLOR_ORIGINAL -> "original"
        COLOR_TINT -> "tint"
        else -> "grayscale"
    }

    fun shapeLabel(shape: String) = when (shape) {
        SHAPE_CIRCLE -> "circle"
        SHAPE_SQUIRCLE -> "squircle"
        SHAPE_ROUNDED -> "rounded square"
        else -> "original"
    }

    fun apply(icon: ImageView, ctx: Context = icon.context) {
        icon.colorFilter = colorFilter(ctx)
        applyShape(icon, Prefs.iconShape(ctx))
    }

    fun colorFilter(ctx: Context): ColorFilter? {
        // The optional plugin's toggle keeps the pre-existing behaviour when it's on
        if (Extended.flags(ctx).colourIcons) return null
        return when (Prefs.iconColorMode(ctx)) {
            COLOR_ORIGINAL -> null
            COLOR_TINT -> tintFilter(parseHex(Prefs.iconTintHex(ctx)) ?: Color.WHITE)
            else -> GRAYSCALE
        }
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

    private fun applyShape(icon: ImageView, shape: String) {
        if (shape == SHAPE_ORIGINAL) {
            icon.scaleType = ImageView.ScaleType.FIT_CENTER
            icon.clipToOutline = false
            icon.outlineProvider = ViewOutlineProvider.BACKGROUND
            icon.invalidateOutline()
            return
        }
        icon.scaleType = ImageView.ScaleType.CENTER_CROP
        icon.clipToOutline = true
        icon.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, outline: Outline) {
                val w = v.width
                val h = v.height
                if (w <= 0 || h <= 0) return
                when (shape) {
                    SHAPE_CIRCLE -> {
                        val s = min(w, h)
                        val l = (w - s) / 2
                        val t = (h - s) / 2
                        outline.setOval(l, t, l + s, t + s)
                    }
                    SHAPE_ROUNDED -> outline.setRoundRect(0, 0, w, h, min(w, h) * 0.22f)
                    else -> {
                        val path = squircle(w.toFloat(), h.toFloat())
                        if (Build.VERSION.SDK_INT >= 30) outline.setPath(path)
                        else if (path.isConvex) @Suppress("DEPRECATION") outline.setConvexPath(path)
                        else outline.setRoundRect(0, 0, w, h, min(w, h) * 0.35f)
                    }
                }
            }
        }
        icon.invalidateOutline()
    }

    /**
     * Four cubic curves through the midpoints of the sides. A handle of 0.55 is a circle;
     * a higher value stays closer to the box, which reads as a squircle.
     */
    private fun squircle(w: Float, h: Float): Path {
        val cx = w / 2f
        val cy = h / 2f
        val ax = w / 2f
        val ay = h / 2f
        val k = 0.78f
        return Path().apply {
            moveTo(cx, 0f)
            cubicTo(cx + ax * k, 0f, w, cy - ay * k, w, cy)
            cubicTo(w, cy + ay * k, cx + ax * k, h, cx, h)
            cubicTo(cx - ax * k, h, 0f, cy + ay * k, 0f, cy)
            cubicTo(0f, cy - ay * k, cx - ax * k, 0f, cx, 0f)
            close()
        }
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
