package com.oni3xe.cybrlauncher

import com.oni3xe.cybrlauncher.WallpaperSize.IMPORT_MAX_SIDE
import com.oni3xe.cybrlauncher.WallpaperSize.coverSample
import com.oni3xe.cybrlauncher.WallpaperSize.coverSize
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.RenderNode
import androidx.annotation.RequiresApi
import com.oni3xe.chromekit.views.GlassBlur
import com.oni3xe.chromekit.views.GlassBlurSpec
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.View
import com.oni3xe.cybrlauncher.chromekit.theme.ActiveTheme
import com.oni3xe.cybrlauncher.chromekit.theme.LauncherThemeInfo
import com.oni3xe.cybrlauncher.chromekit.theme.ThemeColor
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.Collections
import java.util.WeakHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The background image modes and their pure rules (unit tested; no Android state). */
object WallpaperModes {
    /** Pure black. */
    const val NONE = "none"
    /** The theme background (a very dark tint of its main colour; CHOPPER's slate). */
    const val THEME = "theme"
    /** The theme's bundled wallpaper. */
    const val DEFAULT = "default"
    /** "import": the user's own photo. */
    const val CUSTOM = "custom"
    val ALL = listOf(NONE, THEME, DEFAULT, CUSTOM)

    /** One-time migration to the four modes: an imported photo stays, everything else is the default wallpaper. */
    fun migrated(mode: String?, customExists: Boolean): String = if (mode == CUSTOM && customExists) CUSTOM else DEFAULT

    /** The cached glass backdrop RenderNode is reused only if its inputs match AND it still has a recording (#34). */
    fun reuseGlassNode(sameInputs: Boolean, hasDisplayList: Boolean): Boolean = sameInputs && hasDisplayList

    /** The background mode shared with other Oni apps (chromekit `BackgroundMode` values). */
    fun share(mode: String, customExists: Boolean): String = when (mode) {
        NONE -> "none"
        THEME -> "theme"
        CUSTOM -> if (customExists) "import" else "default"
        else -> "default"
    }
}

/**
 * Bundled or user-picked wallpaper, processed off the main thread and drawn
 * under the UI. Blur is a software stack blur so it works on minSdk 26.
 *
 * chromekit 1.2: the default wallpaper follows the theme: each theme bundles a "glow" image for the
 * regular look and a "tower" image for glass ([defaultRes]). It applies automatically unless the
 * user picked their own photo ([MODE_CUSTOM]).
 *
 * The background image setting has four modes: [MODE_NONE] pure black, [MODE_THEME] the theme's
 * background (a very dark tint of its main colour; CHOPPER's slate), [MODE_DEFAULT] the theme's
 * bundled wallpaper and [MODE_CUSTOM] ("import") the user's own. In glass mode a small, heavily blurred copy is kept
 * for the panels' frosted backdrop ([drawBackdrop]).
 */
object Wallpaper {
    const val MODE_DEFAULT = WallpaperModes.DEFAULT
    const val MODE_CUSTOM = WallpaperModes.CUSTOM
    const val MODE_NONE = WallpaperModes.NONE
    const val MODE_THEME = WallpaperModes.THEME
    val MODES get() = WallpaperModes.ALL

    fun migratedMode(mode: String?, customExists: Boolean) = WallpaperModes.migrated(mode, customExists)

    fun shareMode(ctx: Context): String = WallpaperModes.share(Prefs.wallpaperMode(ctx), customFile(ctx).exists())

    /** What's drawn under the image (or alone): pure black for none, else the theme background. */
    fun baseColor(ctx: Context): Int =
        if (Prefs.wallpaperMode(ctx) == MODE_NONE) com.oni3xe.cybrlauncher.chromekit.Tokens.Color.BG else ThemeColor.BG

    const val DEFAULT_OPACITY = 100
    const val DEFAULT_BLUR = 10

    private const val CUSTOM_FILE = "wallpaper_custom.webp"
    private const val DEBOUNCE_MS = 180L
    /** Largest photo file accepted for import (it is downsampled to screen size anyway). */
    internal const val MAX_IMPORT_BYTES = 50L * 1024 * 1024
    /** Longest side of a stored imported photo, and its WebP quality. */
    private const val IMPORT_QUALITY = 95

    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "wallpaper").apply { isDaemon = true }
    }
    private val main = Handler(Looper.getMainLooper())
    private val attached = Collections.newSetFromMap(WeakHashMap<Drawable, Boolean>())

    @Volatile private var cache: Bitmap? = null
    /** Glass backdrop: [cache] downscaled by [BACKDROP_SCALE] and blurred; null unless glass is on. */
    @Volatile private var backdrop: Bitmap? = null
    private const val BACKDROP_SCALE = 4
    /** Blur and the glass backdrop work from at most this longest side (they don't need more). */
    private const val BLUR_BASE_SIDE = 1080
    private const val MAX_FULL_BLUR_PIXELS = 1440L * 3200
    @Volatile private var cacheKey: String? = null
    // One build runs at a time on [executor]; requests made meanwhile collapse into one more build.
    private val loading = AtomicBoolean(false)
    private val pending = AtomicBoolean(false)
    private var appCtx: Context? = null

    private val debounceRebuild = Runnable {
        val ctx = appCtx ?: return@Runnable
        schedule(ctx)
    }

    /** True when an image shows (the default wallpaper or an imported one). */
    fun isVisible(ctx: Context): Boolean = Prefs.wallpaperMode(ctx).let { it != MODE_NONE && it != MODE_THEME }

    fun modeLabel(ctx: Context): String = when (Prefs.wallpaperMode(ctx)) {
        MODE_NONE -> "none"
        MODE_THEME -> "theme colour"
        MODE_CUSTOM -> if (customFile(ctx).exists()) "import" else "default wallpaper"
        else -> "default wallpaper"
    }

    /** True when the theme's bundled wallpaper is showing (no photo of the user's own). */
    fun usesThemeDefault(ctx: Context): Boolean = when (Prefs.wallpaperMode(ctx)) {
        MODE_NONE, MODE_THEME -> false
        MODE_CUSTOM -> !customFile(ctx).exists()
        else -> true
    }

    /** The bundled wallpaper for [theme]: "tower" in glass mode, "glow" in the regular look. */
    fun defaultRes(theme: LauncherThemeInfo, glass: Boolean): Int = when (theme.codename) {
        "phantom" -> if (glass) R.drawable.wp_phantom_tower else R.drawable.wp_phantom_glow
        "ember" -> if (glass) R.drawable.wp_ember_tower else R.drawable.wp_ember_glow
        "icebreaker" -> if (glass) R.drawable.wp_icebreaker_tower else R.drawable.wp_icebreaker_glow
        "sakura" -> if (glass) R.drawable.wp_sakura_tower else R.drawable.wp_sakura_glow
        "matrix" -> if (glass) R.drawable.wp_matrix_tower else R.drawable.wp_matrix_glow
        "neon" -> if (glass) R.drawable.wp_neon_tower else R.drawable.wp_neon_glow
        "sodium" -> if (glass) R.drawable.wp_sodium_tower else R.drawable.wp_sodium_glow
        "ghost" -> if (glass) R.drawable.wp_ghost_tower else R.drawable.wp_ghost_glow
        "nomad" -> if (glass) R.drawable.wp_nomad_tower else R.drawable.wp_nomad_glow
        "chopper" -> if (glass) R.drawable.wp_chopper_tower else R.drawable.wp_chopper_glow
        else -> if (glass) R.drawable.wp_katana_tower else R.drawable.wp_katana_glow
    }

    /**
     * The id the theme provider serves the current wallpaper under (`content://…/wallpaper/<id>`):
     * `<codename>_glow` / `<codename>_tower` for a bundled one, `custom_<mtime>` for the user's photo
     * (changes when the photo does), null for none.
     */
    fun shareId(ctx: Context): String? {
        if (!isVisible(ctx)) return null
        if (!usesThemeDefault(ctx)) return "custom_" + customFile(ctx).lastModified()
        return ActiveTheme.theme.codename + if (ActiveTheme.glass) "_tower" else "_glow"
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

    /** Switches to an image-less mode ([MODE_NONE] or [MODE_THEME]) and drops the cached image. */
    fun remove(ctx: Context, mode: String = MODE_NONE) {
        Prefs.setWallpaperMode(ctx, mode)
        evict()
        ping()
    }

    fun reset(ctx: Context) {
        val app = ctx.applicationContext
        Prefs.resetWallpaper(app)
        evict()
        schedule(app)
    }

    /** Frees the cached bitmaps (memory pressure while home is hidden); the next prepare() rebuilds. */
    fun trim() {
        main.post {
            evict()
            node = null
            nodeKey = null
        }
    }

    private fun evict() {
        cache = null
        cacheKey = null
        backdrop = null
    }

    private fun key(ctx: Context): String {
        val mode = Prefs.wallpaperMode(ctx)
        val srcStamp = when (mode) {
            MODE_CUSTOM -> customFile(ctx).let { if (it.exists()) it.lastModified() else 0L }
            else -> 0L
        }
        val theme = if (usesThemeDefault(ctx)) "${ActiveTheme.theme.id}-${ActiveTheme.glass}" else "-"
        val (w, h) = screenSize(ctx)
        return "$mode-$srcStamp-$theme-${ActiveTheme.glass}-${Prefs.wallpaperBlur(ctx)}-${w}x$h"
    }

    private fun schedule(ctx: Context) {
        // Mark the request first, so one made while a build is finishing is never lost
        pending.set(true)
        if (!loading.compareAndSet(false, true)) return
        executor.execute {
            try {
                while (pending.getAndSet(false)) build(ctx)
            } finally {
                loading.set(false)
                if (pending.get()) schedule(ctx)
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
        var bmp = src
        if (blur > 0) {
            val radius = (blur * 0.4f).roundToInt().coerceAtLeast(1)
            val scale = when {
                radius >= 20 -> 4
                radius >= 8 -> 2
                else -> 1
            }
            // The blur strength is tuned for a BLUR_BASE_SIDE image. A light blur runs at full
            // resolution with the radius scaled to match, so it stays sharp; a strong one starts from
            // that base size, since it doesn't need the detail.
            val base = blurBase(bmp)
            if (scale > 1) {
                bmp = downscaleTo(bmp, BLUR_BASE_SIDE)
                val w = (bmp.width / scale).coerceAtLeast(1)
                val h = (bmp.height / scale).coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(bmp, w, h, true)
                if (scaled !== bmp && bmp !== cache) bmp.recycle()
                bmp = scaled
            }
            bmp = when {
                scale > 1 -> stackBlur(bmp, (radius / scale).coerceAtLeast(1))
                // Past about a 1440p screen the full-size blur buffers get large; use the base size
                bmp.width.toLong() * bmp.height > MAX_FULL_BLUR_PIXELS -> stackBlur(downscaleTo(bmp, BLUR_BASE_SIDE), radius)
                else -> stackBlur(bmp, (radius / base).roundToInt().coerceAtLeast(1))
            }
        }
        backdrop = if (ActiveTheme.glass) buildBackdrop(ctx, bmp) else null
        cache = bmp
        cacheKey = key
        ping()
    }

    /**
     * The wallpaper at the resolution the screen shows it: the centre-cropped part covers the real
     * screen (current orientation; a rotation changes [key] and rebuilds) pixel for pixel, never
     * stretched up from a smaller decode. Larger sources are decoded with the largest power-of-2
     * sample that still covers, then scaled down exactly to cover so memory stays at screen size.
     */
    private fun decodeSource(ctx: Context): Bitmap? {
        val (w, h) = screenSize(ctx)
        val bmp = when (Prefs.wallpaperMode(ctx)) {
            MODE_CUSTOM -> {
                val f = customFile(ctx)
                if (f.exists()) decodeFile(f, w, h) else decodeDefault(ctx, w, h)
            }
            MODE_DEFAULT -> decodeDefault(ctx, w, h)
            else -> null
        } ?: return null
        return scaleToCover(bmp, w, h, maxSide = Int.MAX_VALUE)
    }

    /**
     * The real screen size in the current orientation (status and navigation bars included, which
     * the wallpaper sits behind). Falls back to the app's display metrics.
     */
    @Suppress("DEPRECATION")
    internal fun screenSize(ctx: Context): Pair<Int, Int> {
        val dm = android.util.DisplayMetrics()
        try {
            ctx.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)?.getRealMetrics(dm)
        } catch (_: Exception) {}
        if (dm.widthPixels > 0 && dm.heightPixels > 0) return dm.widthPixels to dm.heightPixels
        val app = ctx.resources.displayMetrics
        return app.widthPixels.coerceAtLeast(1) to app.heightPixels.coerceAtLeast(1)
    }

    /**
     * Decodes a picked photo straight to [coverSize] for a [side]x[side] box (capped at
     * [IMPORT_MAX_SIDE]). Android 9+ decodes at exactly that size (and applies the photo's EXIF
     * rotation); older versions decode with a power-of-2 sample, bounded so a huge photo never
     * decodes far above the cap, then scale down exactly.
     */
    private fun decodeForImport(file: File, side: Int): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            return try {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { d, info, _ ->
                    val (w, h) = coverSize(info.size.width, info.size.height, side, side, IMPORT_MAX_SIDE)
                    d.setTargetSize(w, h)
                    d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } catch (_: Exception) { null }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = coverSample(bounds.outWidth, bounds.outHeight, side, side)
        while (max(bounds.outWidth, bounds.outHeight) / sample > IMPORT_MAX_SIDE * 2) sample *= 2
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bmp = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
        return scaleToCover(bmp, side, side, IMPORT_MAX_SIDE)
    }

    /** How much smaller than [bmp] the blur's tuning size is (1 = no larger than BLUR_BASE_SIDE). */
    private fun blurBase(bmp: Bitmap): Float =
        max(bmp.width, bmp.height).toFloat().let { if (it > BLUR_BASE_SIDE) BLUR_BASE_SIDE / it else 1f }

    /** [bmp] with its longest side at most [side] (recycled if replaced). */
    private fun downscaleTo(bmp: Bitmap, side: Int): Bitmap {
        val longest = max(bmp.width, bmp.height)
        if (longest <= side) return bmp
        val f = side.toFloat() / longest
        return try {
            Bitmap.createScaledBitmap(bmp, (bmp.width * f).roundToInt().coerceAtLeast(1), (bmp.height * f).roundToInt().coerceAtLeast(1), true)
                .also { if (it !== bmp) bmp.recycle() }
        } catch (_: OutOfMemoryError) { bmp }
    }

    /** [bmp] scaled down to [coverSize] (recycled if replaced); unchanged when it is already that size. */
    private fun scaleToCover(bmp: Bitmap, tw: Int, th: Int, maxSide: Int): Bitmap {
        val (w, h) = coverSize(bmp.width, bmp.height, tw, th, maxSide)
        if (w >= bmp.width && h >= bmp.height) return bmp
        return try {
            Bitmap.createScaledBitmap(bmp, w, h, true).also { if (it !== bmp) bmp.recycle() }
        } catch (_: OutOfMemoryError) { bmp }
    }

    /** A small, heavily blurred copy of [src] for the glass panels' backdrop. */
    private fun buildBackdrop(ctx: Context, src: Bitmap): Bitmap? = try {
        // From the blur base size (not the full-resolution wallpaper), as the glass blur was tuned
        val base = blurBase(src)
        val w = (src.width * base / BACKDROP_SCALE).roundToInt().coerceAtLeast(1)
        val h = (src.height * base / BACKDROP_SCALE).roundToInt().coerceAtLeast(1)
        val small = Bitmap.createScaledBitmap(src, w, h, true).let {
            if (it === src) src.copy(Bitmap.Config.ARGB_8888, true) else it
        }
        val radiusDp = ActiveTheme.glassStyle?.blurRadiusDp ?: 12f
        val radius = (radiusDp * ctx.resources.displayMetrics.density / BACKDROP_SCALE).roundToInt().coerceIn(1, 40)
        stackBlur(small, radius)
    } catch (_: OutOfMemoryError) {
        null
    }

    /**
     * Glass: draws the blurred wallpaper as it sits behind [view] (the caller clips to the panel).
     * Same centre-crop as [WallpaperDrawable], over the theme background at the image opacity.
     * Without a wallpaper, or before the first build, nothing is drawn (the panel stays translucent).
     */
    fun drawBackdrop(canvas: Canvas, view: View) {
        val ctx = view.context
        if (!isVisible(ctx)) return
        val bmp = backdrop ?: return
        val root = view.rootView ?: return
        val winW = root.width
        val winH = root.height
        if (winW <= 0 || winH <= 0) return
        view.getLocationInWindow(loc)
        canvas.save()
        canvas.translate(-loc[0].toFloat(), -loc[1].toFloat())
        backdropDst.set(0, 0, winW, winH)
        canvas.drawColor(baseColor(ctx))
        centerCrop(bmp, winW, winH, backdropSrc)
        val opacity = (Prefs.wallpaperOpacity(ctx) * 255 / 100).coerceIn(0, 255)
        // Glass blur style: API 33+ one RuntimeShader (bloom, saturation/tone, grain) over the blurred
        // backdrop; below (or software canvas) the colour matrix plus a grain tile. Plain: as is.
        val spec = ActiveTheme.glassBlur
        if (spec != null && Build.VERSION.SDK_INT >= 33 && canvas.isHardwareAccelerated) {
            canvas.drawRenderNode(glassNode(bmp, winW, winH, opacity, spec))
        } else {
            backdropPaint.alpha = opacity
            backdropPaint.colorFilter = spec?.let { glassFilter(it) }
            canvas.drawBitmap(bmp, backdropSrc, backdropDst, backdropPaint)
            if (spec != null) {
                if (grainPaint.shader == null) grainPaint.shader = GlassBlur.grainShader()
                grainPaint.alpha = GlassBlur.grainPaintAlpha(spec)
                canvas.drawRect(0f, 0f, winW.toFloat(), winH.toFloat(), grainPaint)
            }
        }
        canvas.restore()
    }

    private val grainPaint = Paint()
    private var filterSpec: GlassBlurSpec? = null
    private var filter: android.graphics.ColorFilter? = null

    private fun glassFilter(spec: GlassBlurSpec): android.graphics.ColorFilter =
        filter?.takeIf { filterSpec == spec } ?: GlassBlur.colorFilter(spec).also { filter = it; filterSpec = spec }

    private var node: Any? = null
    private var nodeKey: List<Any>? = null

    /** The backdrop recorded once into a RenderNode with the glass effect; re-recorded when its inputs change. */
    @RequiresApi(33)
    private fun glassNode(bmp: Bitmap, w: Int, h: Int, opacity: Int, spec: GlassBlurSpec): RenderNode {
        val key = listOf(System.identityHashCode(bmp), w, h, opacity, spec, backdropSrc.toShortString())
        // Reuse only while it still holds its recording: when the window stops (another app on top),
        // the system frees the hardware resources of everything drawn in it, this node's display list
        // included. Reusing the empty node drew only the opaque base colour under the panel fill, so
        // glass slates came back fully opaque after returning (#34).
        (node as? RenderNode)?.let { if (WallpaperModes.reuseGlassNode(key == nodeKey, it.hasDisplayList())) return it }
        val n = (node as? RenderNode) ?: RenderNode("cybr-glass-backdrop")
        n.setPosition(0, 0, w, h)
        val rc = n.beginRecording(w, h)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply { alpha = opacity }
        rc.drawBitmap(bmp, backdropSrc, Rect(0, 0, w, h), paint)
        n.endRecording()
        n.setRenderEffect(GlassBlur.backdropEffect(spec))
        node = n
        nodeKey = key
        return n
    }

    private val loc = IntArray(2)
    private val backdropSrc = Rect()
    private val backdropDst = Rect()
    private val backdropPaint = Paint(Paint.FILTER_BITMAP_FLAG)

    /** The part of [bmp] that fills a [w]x[h] box, centre-cropped. */
    fun centerCrop(bmp: Bitmap, w: Int, h: Int, out: Rect) {
        val viewAspect = w.toFloat() / h.toFloat()
        val bmpAspect = bmp.width.toFloat() / bmp.height.toFloat()
        if (bmpAspect > viewAspect) {
            val srcW = (bmp.height * viewAspect).roundToInt().coerceAtLeast(1)
            val srcX = ((bmp.width - srcW) / 2).coerceAtLeast(0)
            out.set(srcX, 0, srcX + srcW, bmp.height)
        } else {
            val srcH = (bmp.width / viewAspect).roundToInt().coerceAtLeast(1)
            val srcY = ((bmp.height - srcH) / 2).coerceAtLeast(0)
            out.set(0, srcY, bmp.width, srcY + srcH)
        }
    }

    private fun decodeDefault(ctx: Context, tw: Int, th: Int): Bitmap? {
        val id = defaultRes(ActiveTheme.theme, ActiveTheme.glass)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(ctx.resources, id, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = coverSample(bounds.outWidth, bounds.outHeight, tw, th)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeResource(ctx.resources, id, opts)
    }

    private fun decodeFile(file: File, tw: Int, th: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val opts = BitmapFactory.Options().apply {
            inSampleSize = coverSample(bounds.outWidth, bounds.outHeight, tw, th)
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(file.absolutePath, opts)
    }

    private fun writeDownsampled(ctx: Context, uri: Uri) {
        val tmp = File(ctx.cacheDir, "wallpaper_import.tmp")
        val tmpOut = File(ctx.filesDir, "$CUSTOM_FILE.tmp")
        try {
            (ctx.contentResolver.openInputStream(uri) ?: throw IOException("couldn't open image"))
                .use { input -> tmp.outputStream().use { copyCapped(input, it, MAX_IMPORT_BYTES) } }
            // Stored once for both orientations: at least the screen's long side in each direction, so
            // the centre crop covers the screen natively in portrait and in landscape. Bigger photos
            // are scaled exactly to that (capped at IMPORT_MAX_SIDE), smaller ones are kept as they are.
            val (sw, sh) = screenSize(ctx)
            val long = max(sw, sh)
            val bmp = decodeForImport(tmp, long) ?: throw IOException("couldn't decode image")
            val dest = customFile(ctx)
            FileOutputStream(tmpOut).use { fos ->
                val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
                if (!bmp.compress(format, IMPORT_QUALITY, fos)) throw IOException("couldn't save image")
            }
            bmp.recycle()
            if (!tmpOut.renameTo(dest)) {
                tmpOut.copyTo(dest, overwrite = true)
                tmpOut.delete()
            }
            // New photo, new wallpaper id for apps following the theme
            ThemeProvider.notifyChanged(ctx)
        } finally {
            tmp.delete()
            tmpOut.delete()
        }
    }

    /** Copies at most [limit] bytes, so a huge or endless stream can't fill the cache. */
    internal fun copyCapped(input: InputStream, out: OutputStream, limit: Long) {
        val buf = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val n = input.read(buf)
            if (n < 0) return
            total += n
            if (total > limit) throw IOException("image is larger than ${limit / (1024 * 1024)} MB")
            out.write(buf, 0, n)
        }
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
        canvas.drawColor(Wallpaper.baseColor(ctx))
        if (!Wallpaper.isVisible(ctx)) return
        val bmp = Wallpaper.bitmap() ?: run {
            Wallpaper.prepare(ctx)
            return
        }
        val b = bounds
        if (b.isEmpty || bmp.width <= 0 || bmp.height <= 0) return
        Wallpaper.centerCrop(bmp, b.width(), b.height(), srcRect)
        paint.alpha = (Prefs.wallpaperOpacity(ctx) * 255 / 100).coerceIn(0, 255)
        canvas.drawBitmap(bmp, srcRect, b, paint)
    }

    override fun setAlpha(alpha: Int) {}
    override fun setColorFilter(colorFilter: ColorFilter?) {}
    @Suppress("DeprecatedCallableAddReplaceWith")
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.OPAQUE
}
