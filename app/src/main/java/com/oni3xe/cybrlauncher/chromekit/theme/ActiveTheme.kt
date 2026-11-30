package com.oni3xe.cybrlauncher.chromekit.theme

import android.content.Context
import androidx.core.graphics.ColorUtils
import com.oni3xe.chromekit.theme.ButtonSize
import com.oni3xe.chromekit.theme.ButtonStyle
import com.oni3xe.cybrlauncher.Prefs

/**
 * The launcher's active look: one of the 11 chromekit themes plus the independent Glass and Shadow
 * toggles (both off by default) and the button style and size. Read from [Prefs] by [load]; every
 * colour in the UI comes from [ThemeColor] / [ThemeRole], which read this. Before the first [load]
 * it is KATANA, solid, no Shadow, Segmented buttons at Regular size: the launcher's own default
 * (`defaultButtonStyle = ButtonStyle.Segmented`), which is exactly the chromekit tokens plus that
 * button default.
 */
object ActiveTheme {
    @Volatile var theme: LauncherThemeInfo = LauncherThemes.default
        private set
    @Volatile var glass: Boolean = LauncherThemes.GLASS_DEFAULT
        private set
    @Volatile var shadow: Boolean = LauncherThemes.SHADOW_DEFAULT
        private set
    /** Glass blur style (only matters with glass on): glass by default. */
    @Volatile var blurStyle: com.oni3xe.chromekit.views.BlurStyle = LauncherThemes.BLUR_STYLE_DEFAULT
        private set
    /** Unstored default is Segmented. A stored id wins. */
    @Volatile var buttonStyle: ButtonStyle = Prefs.BUTTON_STYLE_DEFAULT
        private set
    /** Unstored default is Regular. A stored id wins. */
    @Volatile var buttonSize: ButtonSize = Prefs.BUTTON_SIZE_DEFAULT
        private set

    /** Bumped on every change, so caches keyed on it (Palette, wallpaper) rebuild. */
    @Volatile var version: Int = 0
        private set

    fun load(ctx: Context) {
        val t = LauncherThemes.byId(Prefs.themeId(ctx))
        val g = Prefs.themeGlass(ctx)
        val s = Prefs.themeShadow(ctx)
        val b = Prefs.blurStyle(ctx)
        val style = Prefs.buttonStyle(ctx)
        val size = Prefs.buttonSize(ctx)
        if (t !== theme || g != glass || s != shadow || b != blurStyle || style != buttonStyle || size != buttonSize) {
            theme = t; glass = g; shadow = s; blurStyle = b; buttonStyle = style; buttonSize = size
            version++
        }
    }

    /** Glass values when glass is on, else null. */
    val glassStyle: GlassStyle? get() = if (glass) theme.glass else null

    /** The glass blur style's look (bloom, tone, grain, edge band) when glass is on with style glass, else null. */
    val glassBlur: com.oni3xe.chromekit.views.GlassBlurSpec?
        get() = if (glass && blurStyle == com.oni3xe.chromekit.views.BlurStyle.GLASS) LauncherThemes.GLASS_BLUR else null

    /** Shadow values when Shadow is on, else null. */
    val shadowStyle: ShadowStyle? get() = if (shadow) theme.shadow else null

    /** [color] at the glass surface alpha when glass is on; unchanged otherwise. */
    fun surface(color: Int): Int {
        val g = glassStyle ?: return color
        val a = (android.graphics.Color.alpha(color) / 255f * g.surfaceAlpha * 255f).toInt().coerceIn(0, 255)
        return ColorUtils.setAlphaComponent(color, a)
    }
}

/** The active theme's colours, named like [com.oni3xe.cybrlauncher.chromekit.Tokens.Color]. */
object ThemeColor {
    private val t get() = ActiveTheme.theme
    val BG: Int get() = t.bg
    /** surface.1, translucent in glass mode. */
    val SURFACE_1: Int get() = ActiveTheme.surface(t.surface1)
    val SURFACE_2: Int get() = ActiveTheme.surface(t.surface2)
    val SCRIM: Int get() = ActiveTheme.surface(t.scrim)
    val RED_BRIGHT: Int get() = t.redBright
    val RED: Int get() = t.red
    val RED_DIM: Int get() = t.redDim
    val RED_DEEP: Int get() = t.redDeep
    val CYAN_BRIGHT: Int get() = t.cyanBright
    val CYAN: Int get() = t.cyan
    val CYAN_DIM: Int get() = t.cyanDim
    val CYAN_DEEP: Int get() = t.cyanDeep
    val TEXT: Int get() = t.text
    val TEXT_MUTED: Int get() = t.textMuted
    val DISABLED: Int get() = t.disabled
    val GREEN: Int get() = t.green
    val GOLD: Int get() = t.gold
    val ERROR: Int get() = t.error
    val WARNING: Int get() = t.warning
}

/** The active theme's colour roles, named like [com.oni3xe.cybrlauncher.chromekit.Tokens.Role]. */
object ThemeRole {
    val BACKGROUND: Int get() = ThemeColor.BG
    val BORDER: Int get() = ThemeColor.RED_DIM
    val BORDER_ACTIVE: Int get() = ThemeColor.RED
    val DIVIDER: Int get() = ThemeColor.RED_DEEP
    val COMMAND: Int get() = ThemeColor.RED
    val WARNING: Int get() = ThemeColor.WARNING
    val SELECTED: Int get() = ThemeColor.CYAN
    val READOUT: Int get() = ThemeColor.CYAN
    val OK: Int get() = ThemeColor.GREEN
    val SPECIAL: Int get() = ThemeColor.GOLD
    val ERROR: Int get() = ThemeColor.ERROR
    val ON_FILL: Int get() = ThemeColor.BG
    val MENU: Int get() = ThemeColor.RED
}
