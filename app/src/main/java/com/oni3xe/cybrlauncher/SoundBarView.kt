package com.oni3xe.cybrlauncher

import com.oni3xe.cybrlauncher.chromekit.theme.ThemeColor
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.media.audiofx.Visualizer
import android.util.AttributeSet
import android.view.View
import androidx.core.graphics.ColorUtils
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin

/**
 * A row of log-scaled spectrum bars for the now-playing strip. Levels can come from
 * [android.media.audiofx.Visualizer] on the mixed output, or from a gentle fallback
 * animation when capture isn't available.
 */
class SoundBarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private val displayed = FloatArray(BAR_COUNT)
    private val targets = FloatArray(BAR_COUNT)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var shader: Shader? = null
    private var userColor = ThemeColor.RED
    private var topColor = ThemeColor.RED
    private var running = false
    private var fallback = false
    private var visualizer: Visualizer? = null
    private var captureFailed = false
    private var startMs = 0L

    fun setBarColor(color: Int) {
        val c = color or 0xFF000000.toInt()
        userColor = c
        // Bright tip, darker base — the reference look, derived from the chosen colour
        topColor = ColorUtils.blendARGB(c, Color.WHITE, 0.12f)
        val bottom = ColorUtils.blendARGB(c, Color.BLACK, 0.58f)
        shader = LinearGradient(
            0f, paddingTop.toFloat(),
            0f, (height - paddingBottom).toFloat().coerceAtLeast(paddingTop + 1f),
            topColor, bottom, Shader.TileMode.CLAMP
        )
        paint.shader = shader
        invalidate()
    }

    /** Start or stop drawing. Capture is started separately with [startCapture]. */
    fun setActive(on: Boolean) {
        if (on == running) return
        running = on
        if (on) {
            startMs = System.currentTimeMillis()
            postOnAnimation(frame)
        } else {
            removeCallbacks(frame)
            displayed.fill(0f)
            targets.fill(0f)
            invalidate()
        }
    }

    /**
     * Try to follow the mixed audio output (session 0). Returns false if the visualizer
     * can't be created, so the caller can fall back to a procedural animation.
     */
    fun isCapturing() = visualizer != null

    fun startCapture(): Boolean {
        if (visualizer != null) return true
        // This device refused session 0 once; it won't change while the view lives, so don't
        // retry the native setup on every resume (the caller falls back to the local animation).
        if (captureFailed) return false
        stopCapture()
        fallback = false
        var v: Visualizer? = null
        return try {
            v = Visualizer(0)
            val range = Visualizer.getCaptureSizeRange()
            val size = (1024).coerceIn(range[0], range[1])
            v.captureSize = size
            val rate = (Visualizer.getMaxCaptureRate() / 2).coerceAtLeast(8000)
            v.setDataCaptureListener(object : Visualizer.OnDataCaptureListener {
                override fun onWaveFormDataCapture(visualizer: Visualizer?, waveform: ByteArray?, samplingRate: Int) {}
                override fun onFftDataCapture(visualizer: Visualizer?, fft: ByteArray?, samplingRate: Int) {
                    if (fft != null) post { ingestFft(fft) }
                }
            }, rate, false, true)
            v.enabled = true
            visualizer = v
            true
        } catch (_: Throwable) {
            // Some devices throw Error/RuntimeException subclasses from native setup. Release the
            // half-built visualizer here: it was never stored in [visualizer], so nothing else would.
            v?.let { try { it.release() } catch (_: Throwable) {} }
            captureFailed = true
            false
        }
    }

    fun startFallback() {
        if (fallback) return
        stopCapture()
        fallback = true
        if (running) postOnAnimation(frame)
    }

    fun stopCapture() {
        fallback = false
        releaseVisualizer()
    }

    private fun releaseVisualizer() {
        val v = visualizer ?: return
        visualizer = null
        try { v.enabled = false } catch (_: Exception) {}
        try { v.release() } catch (_: Exception) {}
    }

    override fun onDetachedFromWindow() {
        setActive(false)
        stopCapture()
        super.onDetachedFromWindow()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        setBarColor(userColor)
    }

    override fun onDraw(canvas: Canvas) {
        val shader = shader ?: return
        paint.shader = shader
        val left = paddingLeft.toFloat()
        val right = (width - paddingRight).toFloat()
        val top = paddingTop.toFloat()
        val bottom = (height - paddingBottom).toFloat()
        val inner = (right - left).coerceAtLeast(1f)
        val h = (bottom - top).coerceAtLeast(1f)
        val gap = resources.displayMetrics.density * 1.5f
        val barW = ((inner - gap * (BAR_COUNT - 1)) / BAR_COUNT).coerceAtLeast(1f)
        var x = left
        for (i in 0 until BAR_COUNT) {
            val bh = displayed[i] * h
            if (bh > 0.5f) {
                canvas.drawRect(x, bottom - bh, x + barW, bottom, paint)
            }
            x += barW + gap
        }
    }

    private val frame = object : Runnable {
        override fun run() {
            if (!running) return
            if (fallback) fillFallback(System.currentTimeMillis())
            var moving = fallback
            for (i in 0 until BAR_COUNT) {
                val t = targets[i]
                val d = displayed[i]
                val next = if (t > d) d + (t - d) * ATTACK else d * DECAY
                displayed[i] = if (next < 0.004f && t < 0.004f) 0f else next
                if (displayed[i] > 0f || t > 0f) moving = true
            }
            invalidate()
            if (moving) postOnAnimation(this)
        }
    }

    private fun ingestFft(fft: ByteArray) {
        if (!running || fallback) return
        val bins = fft.size / 2
        if (bins < BAR_COUNT + 2) return
        val maxBin = bins - 1
        val minIdx = 1f
        val maxIdx = maxBin.toFloat()
        val span = (maxIdx / minIdx)
        for (b in 0 until BAR_COUNT) {
            val t0 = b / BAR_COUNT.toFloat()
            val t1 = (b + 1) / BAR_COUNT.toFloat()
            val i0 = (minIdx * span.pow(t0)).toInt().coerceIn(1, maxBin)
            val i1 = (minIdx * span.pow(t1)).toInt().coerceAtLeast(i0 + 1).coerceAtMost(maxBin + 1)
            var sum = 0f
            for (i in i0 until i1) {
                val re = fft[i * 2].toInt().toFloat()
                val im = fft[i * 2 + 1].toInt().toFloat()
                sum += hypot(re, im)
            }
            val avg = sum / (i1 - i0)
            // 8-bit bins; a little extra gain on the high end, which is usually quieter
            val gain = 1f + 0.45f * (b / (BAR_COUNT - 1).toFloat())
            val db = 20f * log10(avg * gain + 1f)
            targets[b] = ((db - 6f) / 28f).coerceIn(0f, 1f)
        }
        if (running) postOnAnimation(frame)
    }

    private fun fillFallback(now: Long) {
        val t = (now - startMs) / 1000f
        for (i in 0 until BAR_COUNT) {
            val p = i * 0.73f
            val v = 0.22f +
                0.32f * (0.5f + 0.5f * sin(t * 2.15f + p)) +
                0.22f * (0.5f + 0.5f * sin(t * 3.40f + p * 1.4f)) +
                0.16f * (0.5f + 0.5f * sin(t * 5.10f + i * 0.51f))
            targets[i] = v.coerceIn(0.06f, 1f)
        }
    }

    companion object {
        const val BAR_COUNT = 28
        private const val ATTACK = 0.42f
        private const val DECAY = 0.82f
    }
}
