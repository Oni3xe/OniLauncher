package com.oni3xe.cybrlauncher

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.Executors

object FontManager {

    private const val FONT_FILE = "custom_font"

    private val io = Executors.newSingleThreadExecutor { r -> Thread(r, "font-import").apply { isDaemon = true } }
    private val main = Handler(Looper.getMainLooper())

    const val DEFAULT_STYLE = "rajdhani_semibold"
    const val DEFAULT_SIZE = "large"

    class BundledFont(val id: String, val label: String, val res: Int)

    /** Bundled Rajdhani weights, each selectable on its own. */
    val BUNDLED = listOf(
        BundledFont("rajdhani_light", "rajdhani light", R.font.rajdhani_light),
        BundledFont("rajdhani_regular", "rajdhani regular", R.font.rajdhani_regular),
        BundledFont("rajdhani_medium", "rajdhani medium", R.font.rajdhani_medium),
        BundledFont("rajdhani_semibold", "rajdhani semibold", R.font.rajdhani_semibold),
        BundledFont("rajdhani_bold", "rajdhani bold", R.font.rajdhani_bold),
    )

    fun styleLabel(style: String): String = when (style) {
        "clean" -> "clean"
        "system" -> "phone default"
        "custom" -> "custom"
        "mono" -> "mono"
        else -> BUNDLED.find { it.id == style }?.label ?: "mono"
    }

    private var cachedTypeface: Typeface? = null
    private var cachedStyle: String = ""

    fun getTypeface(ctx: Context): Typeface {
        val bold = Prefs.fontBold(ctx)
        val style = Prefs.fontStyle(ctx) + if (bold) "+bold" else ""
        cachedTypeface?.let { if (cachedStyle == style) return it }

        // Mono and clean load the actual font files: Samsung's font styles redirect the MONOSPACE and
        // SANS_SERIF typefaces to the chosen style, which made all three options look the same.
        val tf = when (val chosen = Prefs.fontStyle(ctx)) {
            "system" -> phoneDefault(bold)
            else -> {
                val base = when {
                    chosen == "clean" -> systemFont("RobotoStatic-Regular.ttf", "Roboto-Regular.ttf") ?: Typeface.SANS_SERIF
                    chosen == "custom" -> loadCustomFont(ctx) ?: mono(ctx)
                    isBundled(chosen) -> loadBundled(ctx, chosen) ?: mono(ctx)
                    else -> mono(ctx)
                }
                // Single-weight fonts (imported/downloaded/bundled) get a synthetic bold
                if (bold) Typeface.create(base, Typeface.BOLD) else base
            }
        }
        cachedStyle = style
        cachedTypeface = tf
        return tf
    }

    private fun isBundled(style: String) = BUNDLED.any { it.id == style }

    private fun loadBundled(ctx: Context, style: String): Typeface? {
        val res = BUNDLED.find { it.id == style }?.res ?: return null
        return try { ctx.resources.getFont(res) } catch (_: Exception) { null }
    }

    private fun loadCustomFont(ctx: Context): Typeface? = buildTypeface(File(ctx.filesDir, FONT_FILE))

    // chromekit data font: bundled JetBrains Mono (OFL), so "mono" looks the same on every phone
    private fun mono(ctx: Context): Typeface =
        try { ctx.resources.getFont(R.font.jetbrains_mono_regular) } catch (_: Exception) { null }
            ?: systemFont("DroidSansMono.ttf", "CutiveMono.ttf") ?: Typeface.MONOSPACE

    /**
     * The font the phone's own UI uses. Samsung's system apps use One UI Sans, but ordinary apps asking
     * for the default font get Roboto, so load One UI Sans directly - unless a custom Samsung font style
     * is active, in which case the default typeface already is that style.
     */
    private fun phoneDefault(bold: Boolean): Typeface {
        val oneUi = File("/system/fonts/OneUISans-VF.ttf")
        if (oneUi.exists() && !customStyleActive()) {
            try {
                // Variable font: real bold weight instead of a synthetic one
                Typeface.Builder(oneUi).setFontVariationSettings("'wght' ${if (bold) 700 else 400}").build()
                    ?.let { return it }
            } catch (_: Exception) {}
        }
        return if (bold) Typeface.create(Typeface.DEFAULT, Typeface.BOLD) else Typeface.DEFAULT
    }

    /** True when the default typeface has been replaced (e.g. a Samsung font style) - it no longer measures like Roboto. */
    private fun customStyleActive(): Boolean {
        val roboto = systemFont("Roboto-Regular.ttf", "RobotoStatic-Regular.ttf") ?: return false
        val sample = "The quick brown fox 0123456789"
        val p = android.graphics.Paint().apply { textSize = 100f }
        p.typeface = Typeface.DEFAULT
        val def = p.measureText(sample)
        p.typeface = roboto
        return kotlin.math.abs(def - p.measureText(sample)) > 1f
    }

    /** First of [names] that exists in /system/fonts, loaded straight from the file. */
    private fun systemFont(vararg names: String): Typeface? =
        names.firstNotNullOfOrNull { buildTypeface(File("/system/fonts", it)) }

    // Typeface.Builder returns null for unreadable files instead of silently falling back
    private fun buildTypeface(file: File): Typeface? =
        if (!file.exists()) null else try { Typeface.Builder(file).build() } catch (_: Exception) { null }

    /** True once a font has been imported or downloaded (it stays until the next one replaces it). */
    fun hasCustomFont(ctx: Context): Boolean = File(ctx.filesDir, FONT_FILE).isFile

    /** [copyFontToInternal] on a background thread; [onDone] runs on the main thread. */
    fun importFont(ctx: Context, uri: Uri, onDone: (Boolean) -> Unit) {
        val app = ctx.applicationContext
        io.execute {
            val ok = copyFontToInternal(app, uri)
            main.post { onDone(ok) }
        }
    }

    /**
     * Copies the picked font into app storage. Blocking: call it off the main thread. The copy goes
     * to a temp file and is validated first; only then does it replace the current font in one
     * rename, so a bad pick or a failed copy never removes a working custom font.
     */
    fun copyFontToInternal(ctx: Context, uri: Uri): Boolean {
        val tmp = File(ctx.filesDir, "$FONT_FILE.tmp")
        return try {
            ctx.contentResolver.openInputStream(uri)?.use { input ->
                tmp.outputStream().use { out -> input.copyTo(out) }
            } ?: return false
            if (buildTypeface(tmp) == null) { tmp.delete(); return false }
            val outFile = File(ctx.filesDir, FONT_FILE)
            try {
                Files.move(tmp.toPath(), outFile.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(tmp.toPath(), outFile.toPath(), StandardCopyOption.REPLACE_EXISTING)
            }
            clearCache()
            true
        } catch (_: Exception) {
            tmp.delete()
            false
        }
    }

    /**
     * Returns size multiplier based on font size pref.
     * Clock size is independent - not affected by this.
     */
    fun sizeMultiplier(ctx: Context): Float {
        return when (Prefs.fontSize(ctx)) {
            "small" -> 0.85f
            "large" -> 1.2f
            else -> 1.0f
        }
    }

    fun clockSizeSp(ctx: Context): Float {
        return when (Prefs.clockSize(ctx)) {
            "small" -> 38f
            "large" -> 64f
            else -> 52f
        }
    }

    /**
     * Applies typeface + size multiplier to every TextView under [root], so the chosen font
     * is used consistently instead of on a handful of hand-picked views.
     * The original XML size is remembered in a tag so repeated calls don't compound.
     * RecyclerView contents are skipped - their adapters apply the font on bind.
     */
    fun applyTo(root: View, tf: Typeface, mult: Float, skip: Set<View> = emptySet()) {
        if (root in skip || root is RecyclerView) return
        if (root is TextView) {
            val basePx = (root.getTag(R.id.tag_base_text_size) as? Float)
                ?: root.textSize.also { root.setTag(R.id.tag_base_text_size, it) }
            // Keep text that's bold in the XML bold, using its original style (not the last one applied)
            val baseStyle = (root.getTag(R.id.tag_base_text_style) as? Int)
                ?: (root.typeface?.style ?: Typeface.NORMAL).also { root.setTag(R.id.tag_base_text_style, it) }
            if (baseStyle and Typeface.BOLD != 0) root.setTypeface(tf, Typeface.BOLD) else root.typeface = tf
            root.setTextSize(TypedValue.COMPLEX_UNIT_PX, basePx * mult)
        }
        if (root is ViewGroup) for (i in 0 until root.childCount) applyTo(root.getChildAt(i), tf, mult, skip)
    }

    fun clearCache() {
        cachedTypeface = null
        cachedStyle = ""
    }
}
