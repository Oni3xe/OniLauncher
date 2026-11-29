package com.oni3xe.cybrlauncher.chromekit.theme

/**
 * One chromekit theme's resolved colours as ARGB longs, generated from chromekit's
 * tokens/themes.json into [GeneratedThemes] (Themes.kt). Same fields as the kit's Compose
 * `ThemePalette`, so the generator output compiles unchanged in this Views app.
 */
internal data class ThemePalette(
    val id: String, val label: String, val colorName: String, val lowContrast: Boolean,
    val bg: Long, val surface1: Long, val surface2: Long, val scrim: Long,
    val redBright: Long, val red: Long, val redDim: Long, val redDeep: Long,
    val cyanBright: Long, val cyan: Long, val cyanDim: Long, val cyanDeep: Long,
    val text: Long, val textMuted: Long, val disabled: Long,
    val green: Long, val gold: Long, val error: Long, val warning: Long,
    val glass: GlassStyle, val shadow: ShadowStyle,
)

/**
 * The glass variant (themes.json "glass"): [surfaceAlpha] for surface.1, surface.2 and scrim,
 * [borderAlpha] for the light hairline (theme text colour), [blurRadiusDp] for the backdrop blur,
 * [glowAlpha] / [glowRadiusDp] for the soft primary glow on panels.
 */
data class GlassStyle(
    val surfaceAlpha: Float,
    val borderAlpha: Float,
    val blurRadiusDp: Float,
    val glowAlpha: Float,
    val glowRadiusDp: Float,
)

/**
 * Shadow (themes.json "shadow"): a neon glow in the theme's primary colour, brightest at the panel
 * border ([edgeAlpha] over [edgeWidthDp]) and fading outward from [alpha] to 0 at [radiusDp].
 * Drawn strokes, never shadows.
 */
data class ShadowStyle(val alpha: Float, val radiusDp: Float, val edgeAlpha: Float, val edgeWidthDp: Float)

/** A selectable theme, colours as ARGB ints for Views. */
class LauncherThemeInfo internal constructor(p: ThemePalette) {
    val id = p.id
    /** Code name shown in the picker, e.g. KATANA. Ids never change; names may. */
    val label = p.label
    val colorName = p.colorName
    val lowContrast = p.lowContrast
    val glass = p.glass
    val shadow = p.shadow

    val bg = p.bg.toInt()
    val surface1 = p.surface1.toInt()
    val surface2 = p.surface2.toInt()
    val scrim = p.scrim.toInt()
    val redBright = p.redBright.toInt()
    val red = p.red.toInt()
    val redDim = p.redDim.toInt()
    val redDeep = p.redDeep.toInt()
    val cyanBright = p.cyanBright.toInt()
    val cyan = p.cyan.toInt()
    val cyanDim = p.cyanDim.toInt()
    val cyanDeep = p.cyanDeep.toInt()
    val text = p.text.toInt()
    val textMuted = p.textMuted.toInt()
    val disabled = p.disabled.toInt()
    val green = p.green.toInt()
    val gold = p.gold.toInt()
    val error = p.error.toInt()
    val warning = p.warning.toInt()

    /** "KATANA · Red". */
    val displayName: String get() = "$label · $colorName"

    /** Lower-case code name, which names the bundled default wallpapers (katana, phantom, …). */
    val codename: String get() = label.lowercase()
}

/** The 11 chromekit themes in picker order. Unknown or missing ids resolve to the default (KATANA). */
object LauncherThemes {
    const val DEFAULT_ID: String = GeneratedThemes.DEFAULT_ID
    const val GLASS_DEFAULT: Boolean = GeneratedThemes.GLASS_DEFAULT
    const val SHADOW_DEFAULT: Boolean = GeneratedThemes.SHADOW_DEFAULT

    /** Glass blur style unless the user picks one: glass (chromekit themes.json "blurStyle"). */
    val BLUR_STYLE_DEFAULT: com.oni3xe.chromekit.views.BlurStyle =
        com.oni3xe.chromekit.views.BlurStyle.parse(GeneratedThemes.BLUR_STYLE_DEFAULT)

    /** The "glass" blur style's numbers (chromekit GlassBlurSpec). */
    val GLASS_BLUR = com.oni3xe.chromekit.views.GlassBlurSpec(
        saturation = GeneratedThemes.BLUR_GLASS_SATURATION,
        tone = GeneratedThemes.BLUR_GLASS_TONE,
        bloomThreshold = GeneratedThemes.BLUR_GLASS_BLOOM_THRESHOLD,
        bloomStrength = GeneratedThemes.BLUR_GLASS_BLOOM_STRENGTH,
        edgeAlpha = GeneratedThemes.BLUR_GLASS_EDGE_ALPHA,
        edgeWidthDp = GeneratedThemes.BLUR_GLASS_EDGE_WIDTH_DP,
        grainAlpha = GeneratedThemes.BLUR_GLASS_GRAIN_ALPHA,
    )
    /** Panel cut: straight 45° cuts on the top-start and bottom-end corners. */
    const val PANEL_CHAMFER_DP: Float = GeneratedThemes.PANEL_CHAMFER_DP

    val all: List<LauncherThemeInfo> = GeneratedThemes.ALL.map { LauncherThemeInfo(it) }
    val default: LauncherThemeInfo = all.first { it.id == DEFAULT_ID }

    fun find(id: String?): LauncherThemeInfo? = all.firstOrNull { it.id == id }
    fun byId(id: String?): LauncherThemeInfo = find(id) ?: default
}
