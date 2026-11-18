package com.oni3xe.cyberlauncher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Collections
import java.util.WeakHashMap
import java.util.concurrent.Executors
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Bundled or user-picked wallpaper, processed off the main thread and drawn
 * under the UI. Blur is a software stack blur so it works on minSdk 26.
 */
object Wallpaper {
    const val MODE_DEFAULT = "default"
    const val MODE_CUSTOM = "custom"
    const val MODE_NONE = "none"

    const val DEFAULT_OPACITY = 100
    const val DEFAULT_BLUR = 10
    const val DEFAULT_NOISE = 8

    private const val CUSTOM_FILE = "wallpaper_custom.webp"
    private const val DEBOUNCE_MS = 180L

    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "wallpaper").apply { isDaemon = true }
    }
    private val main = Handler(Looper.getMainLooper())
    private val attached = Collections.newSetFromMap(WeakHashMap<Drawable, Boolean>())

    @Volatile private var cache: Bitmap? = null
    @Volatile private var cacheKey: String? = null
    @Volatile private var loading = false
    @Volatile private var pending = false
    private var appCtx: Context? = null

    private val debounceRebuild = Runnable {
        val ctx = appCtx ?: return@Runnable
        schedule(ctx)
    }

    fun isVisible(ctx: Context): Boolean = Prefs.wallpaperMode(ctx) != MODE_NONE

    fun modeLabel(ctx: Context): String = when (Prefs.wallpaperMode(ctx)) {
        MODE_NONE -> "none"
        MODE_CUSTOM -> if (customFile(ctx).exists()) "custom" else "default"
        else -> "default"
    }

    fun customFile(ctx: Context): File = File(ctx.filesDir, CUSTOM_FILE)

    fun bitmap(): Bitmap? = cache

    fun attach(drawable: Drawable) {
        synchronized(attached) { attached.add(drawable) }
    }

    fun invalidate() {
        ping()
    }

    fun prepare(ctx: Context) {
        val app = ctx.applicationContext
        appCtx = app
        if (!isVisible(app)) {
            evict()
            ping()
            return
        }
        val key = key(app)
        if (key == cacheKey && cache != null) return
        schedule(app)
    }

    fun rebuild(ctx: Context) {
        val app = ctx.applicationContext
        appCtx = app
        ping()
        main.removeCallbacks(debounceRebuild)
        main.postDelayed(debounceRebuild, DEBOUNCE_MS)
    }

    fun import(ctx: Context, uri: Uri, onDone: (Boolean) -> Unit) {
        val app = ctx.applicationContext
        appCtx = app
        executor.execute {
            val ok = try {
                writeDownsampled(app, uri)
                true
            } catch (_: Exception) {
                false
            }
            if (ok) {
                Prefs.setWallpaperMode(app, MODE_CUSTOM)
                evict()
                build(app)
            }
            main.post { onDone(ok) }
        }
    }

    fun remove(ctx: Context) {
        Prefs.setWallpaperMode(ctx, MODE_NONE)
        evict()
        ping()
    }

    fun reset(ctx: Context) {
        val app = ctx.applicationContext
        Prefs.resetWallpaper(app)
        evict()
        schedule(app)
    }

    private fun evict() {
        cache = null
        cacheKey = null
    }

    private fun key(ctx: Context): String {
        val mode = Prefs.wallpaperMode(ctx)
        val srcStamp = when (mode) {
            MODE_CUSTOM -> customFile(ctx).let { if (it.exists()) it.lastModified() else 0L }
            MODE_DEFAULT -> 1L
            else -> 0L
        }
        val dm = ctx.resources.displayMetrics
        return "$mode-$srcStamp-${Prefs.wallpaperBlur(ctx)}-${Prefs.wallpaperNoise(ctx)}-${dm.widthPixels}x${dm.heightPixels}"
    }

    private fun schedule(ctx: Context) {
        if (loading) {
            pending = true
            return
        }
        loading = true
        executor.execute {
            try {
                build(ctx)
            } finally {
                loading = false
                if (pending) {
                    pending = false
                    schedule(ctx)
                }
            }
        }
    }

    private fun build(ctx: Context) {
        if (!isVisible(ctx)) {
            evict()
            ping()
            return
        }
        val key = key(ctx)
        val src = decodeSource(ctx)
        if (src == null) {
            evict()
            cacheKey = key
            ping()
            return
        }
        val blur = Prefs.wallpaperBlur(ctx)
        val noise = Prefs.wallpaperNoise(ctx)
        var bmp = src
        if (blur > 0) {
            val radius = (blur * 0.4f).roundToInt().coerceAtLeast(1)
            val scale = when {
                radius >= 20 -> 4
                radius >= 8 -> 2
                else -> 1
            }
            if (scale > 1) {
                val w = (bmp.width / scale).coerceAtLeast(1)
                val h = (bmp.height / scale).coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(bmp, w, h, true)
                if (scaled !== bmp && bmp !== cache) bmp.recycle()
                bmp = scaled
            }
            bmp = stackBlur(bmp, (radius / scale).coerceAtLeast(1))
        }
        if (noise > 0) bmp = addNoise(bmp, noise)
        cache = bmp
        cacheKey = key
        ping()
    }

    private fun decodeSource(ctx: Context): Bitmap? {
        val dm = ctx.resources.displayMetrics
        val maxSide = max(dm.widthPixels, dm.heightPixels).coerceIn(720, 1080)
        return when (Prefs.wallpaperMode(ctx)) {
            MODE_CUSTOM -> {
                val f = customFile(ctx)
                if (f.exists()) decodeFile(f, maxSide) else decodeDefault(ctx, maxSide)
            }
            MODE_DEFAULT -> decodeDefault(ctx, maxSide)
            else -> null
        }
    }

    private fun decodeDefault(ctx: Context, maxSide: Int): Bitmap? {
        val id = R.drawable.default_wallpaper
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(ctx.resources, id, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxSide)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeResource(ctx.resources, id, opts)
    }

    private fun decodeFile(file: File, maxSide: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, maxSide)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(file.absolutePath, opts)
    }

    private fun sampleSize(width: Int, height: Int, maxSide: Int): Int {
        var sample = 1
        var side = max(width, height)
        while (side / (sample * 2) >= maxSide) sample *= 2
        return sample
    }

    private fun writeDownsampled(ctx: Context, uri: Uri) {
        val tmp = File(ctx.cacheDir, "wallpaper_import.tmp")
        (ctx.contentResolver.openInputStream(uri) ?: throw IOException("couldn't open image"))
            .use { input -> tmp.outputStream().use { input.copyTo(it) } }
        try {
            val dm = ctx.resources.displayMetrics
            val maxSide = max(dm.widthPixels, dm.heightPixels).coerceIn(720, 1920)
            val bmp = decodeFile(tmp, maxSide) ?: throw IOException("couldn't decode image")
            val dest = customFile(ctx)
            val tmpOut = File(ctx.filesDir, "$CUSTOM_FILE.tmp")
            FileOutputStream(tmpOut).use { fos ->
                val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
                if (!bmp.compress(format, 90, fos)) throw IOException("couldn't save image")
            }
            bmp.recycle()
            if (!tmpOut.renameTo(dest)) {
                tmpOut.copyTo(dest, overwrite = true)
                tmpOut.delete()
            }
        } finally {
            tmp.delete()
        }
    }

    private fun addNoise(src: Bitmap, percent: Int): Bitmap {
        val bmp = if (src.isMutable && src.config == Bitmap.Config.ARGB_8888) {
            src
        } else {
            src.copy(Bitmap.Config.ARGB_8888, true).also {
                if (it !== src && src !== cache) src.recycle()
            }
        }
        val w = bmp.width
        val h = bmp.height
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
        val rng = Random(0x4E01E5L)
        val amp = (percent * 1.2f).roundToInt().coerceAtLeast(1)
        val span = amp * 2 + 1
        for (i in pixels.indices) {
            val n = rng.nextInt(span) - amp
            val c = pixels[i]
            val r = (Color.red(c) + n).coerceIn(0, 255)
            val g = (Color.green(c) + n).coerceIn(0, 255)
            val b = (Color.blue(c) + n).coerceIn(0, 255)
            pixels[i] = (c and 0xFF000000.toInt()) or (r shl 16) or (g shl 8) or b
        }
        bmp.setPixels(pixels, 0, w, 0, 0, w, h)
        return bmp
    }

    /** Mario Klingemann's stack blur, used so wallpaper blur works below API 31. */
    private fun stackBlur(src: Bitmap, radius: Int): Bitmap {
        val bmp = if (src.isMutable && src.config == Bitmap.Config.ARGB_8888) {
            src
        } else {
            src.copy(Bitmap.Config.ARGB_8888, true).also {
                if (it !== src && src !== cache) src.recycle()
            }
        }
        if (radius < 1) return bmp
        val w = bmp.width
        val h = bmp.height
        val pix = IntArray(w * h)
        bmp.getPixels(pix, 0, w, 0, 0, w, h)

        val wm = w - 1
        val hm = h - 1
        val div = radius + radius + 1
        val r = IntArray(w * h)
        val g = IntArray(w * h)
        val b = IntArray(w * h)
        val vmin = IntArray(max(w, h))
        var divsum = (div + 1) shr 1
        divsum *= divsum
        val dv = IntArray(256 * divsum)
        for (i in dv.indices) dv[i] = i / divsum

        val stack = Array(div) { IntArray(3) }
        val r1 = radius + 1
        var yi = 0
        var yw = 0

        for (y in 0 until h) {
            var rinsum = 0
            var ginsum = 0
            var binsum = 0
            var routsum = 0
            var goutsum = 0
            var boutsum = 0
            var rsum = 0
            var gsum = 0
            var bsum = 0
            for (i in -radius..radius) {
                val p = pix[yi + min(wm, max(i, 0))]
                val sir = stack[i + radius]
                sir[0] = (p shr 16) and 0xFF
                sir[1] = (p shr 8) and 0xFF
                sir[2] = p and 0xFF
                val rbs = r1 - kotlin.math.abs(i)
                rsum += sir[0] * rbs
                gsum += sir[1] * rbs
                bsum += sir[2] * rbs
                if (i > 0) {
                    rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2]
                } else {
                    routsum += sir[0]; goutsum += sir[1]; boutsum += sir[2]
                }
            }
            var stackPointer = radius
            for (x in 0 until w) {
                r[yi] = dv[rsum]
                g[yi] = dv[gsum]
                b[yi] = dv[bsum]
                rsum -= routsum
                gsum -= goutsum
                bsum -= boutsum
                val stackStart = stackPointer - radius + div
                val sir = stack[stackStart % div]
                routsum -= sir[0]
                goutsum -= sir[1]
                boutsum -= sir[2]
                if (y == 0) vmin[x] = min(x + radius + 1, wm)
                val p = pix[yw + vmin[x]]
                sir[0] = (p shr 16) and 0xFF
                sir[1] = (p shr 8) and 0xFF
                sir[2] = p and 0xFF
                rinsum += sir[0]
                ginsum += sir[1]
                binsum += sir[2]
                rsum += rinsum
                gsum += ginsum
                bsum += binsum
                stackPointer = (stackPointer + 1) % div
                val sir2 = stack[stackPointer % div]
                routsum += sir2[0]
                goutsum += sir2[1]
                boutsum += sir2[2]
                rinsum -= sir2[0]
                ginsum -= sir2[1]
                binsum -= sir2[2]
                yi++
            }
            yw += w
        }

        for (x in 0 until w) {
            var rinsum = 0
            var ginsum = 0
            var binsum = 0
            var routsum = 0
            var goutsum = 0
            var boutsum = 0
            var rsum = 0
            var gsum = 0
            var bsum = 0
            var yp = -radius * w
            for (i in -radius..radius) {
                val yi2 = max(0, yp) + x
                val sir = stack[i + radius]
                sir[0] = r[yi2]
                sir[1] = g[yi2]
                sir[2] = b[yi2]
                val rbs = r1 - kotlin.math.abs(i)
                rsum += r[yi2] * rbs
                gsum += g[yi2] * rbs
                bsum += b[yi2] * rbs
                if (i > 0) {
                    rinsum += sir[0]; ginsum += sir[1]; binsum += sir[2]
                } else {
                    routsum += sir[0]; goutsum += sir[1]; boutsum += sir[2]
                }
                if (i < hm) yp += w
            }
            var yi2 = x
            var stackPointer = radius
            for (y in 0 until h) {
                pix[yi2] = (pix[yi2] and 0xFF000000.toInt()) or
                    (dv[rsum] shl 16) or (dv[gsum] shl 8) or dv[bsum]
                rsum -= routsum
                gsum -= goutsum
                bsum -= boutsum
                val stackStart = stackPointer - radius + div
                val sir = stack[stackStart % div]
                routsum -= sir[0]
                goutsum -= sir[1]
                boutsum -= sir[2]
                if (x == 0) vmin[y] = min(y + r1, hm) * w
                val p = x + vmin[y]
                sir[0] = r[p]
                sir[1] = g[p]
                sir[2] = b[p]
                rinsum += sir[0]
                ginsum += sir[1]
                binsum += sir[2]
                rsum += rinsum
                gsum += ginsum
                bsum += binsum
                stackPointer = (stackPointer + 1) % div
                val sir2 = stack[stackPointer]
                routsum += sir2[0]
                goutsum += sir2[1]
                boutsum += sir2[2]
                rinsum -= sir2[0]
                ginsum -= sir2[1]
                binsum -= sir2[2]
                yi2 += w
            }
        }

        bmp.setPixels(pix, 0, w, 0, 0, w, h)
        return bmp
    }

    private fun ping() {
        main.post {
            val list = synchronized(attached) { attached.toList() }
            list.forEach { it.invalidateSelf() }
        }
    }
}

/** Window background: palette colour, then the wallpaper with the current opacity. */
class WallpaperDrawable(private val ctx: Context) : Drawable() {
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    private val srcRect = Rect()

    init {
        Wallpaper.attach(this)
        Wallpaper.prepare(ctx)
    }

    override fun draw(canvas: Canvas) {
        val pal = Palette.of(ctx)
        canvas.drawColor(pal.background)
        if (!Wallpaper.isVisible(ctx)) return
        val bmp = Wallpaper.bitmap() ?: run {
            Wallpaper.prepare(ctx)
            return
        }
        val b = bounds
        if (b.isEmpty || bmp.width <= 0 || bmp.height <= 0) return
        val viewAspect = b.width().toFloat() / b.height().toFloat()
        val bmpAspect = bmp.width.toFloat() / bmp.height.toFloat()
        if (bmpAspect > viewAspect) {
            val srcW = (bmp.height * viewAspect).roundToInt().coerceAtLeast(1)
            val srcX = ((bmp.width - srcW) / 2).coerceAtLeast(0)
            srcRect.set(srcX, 0, srcX + srcW, bmp.height)
        } else {
            val srcH = (bmp.width / viewAspect).roundToInt().coerceAtLeast(1)
            val srcY = ((bmp.height - srcH) / 2).coerceAtLeast(0)
            srcRect.set(0, srcY, bmp.width, srcY + srcH)
        }
        paint.alpha = (Prefs.wallpaperOpacity(ctx) * 255 / 100).coerceIn(0, 255)
        canvas.drawBitmap(bmp, srcRect, b, paint)
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Suppress("DeprecatedCallableAddReplaceWith")
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE
}
