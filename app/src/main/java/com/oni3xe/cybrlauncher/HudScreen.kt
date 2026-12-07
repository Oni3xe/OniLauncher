package com.oni3xe.cybrlauncher

import com.oni3xe.cybrlauncher.chromekit.theme.ThemeColor
import com.oni3xe.cybrlauncher.chromekit.theme.ThemeRole
import android.app.Activity
import com.oni3xe.cybrlauncher.chromekit.theme.ActiveTheme
import androidx.core.graphics.ColorUtils
import android.view.ViewGroup
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.TextView
import com.oni3xe.cybrlauncher.chromekit.HudPress
import android.widget.LinearLayout
import com.oni3xe.cybrlauncher.chromekit.Tokens

/**
 * Marks a screen whose chrome is chromekit tokens only (Settings and Gestures): it is not repainted
 * from the user palette, and [CyberDialog]s opened from it use token colours and the bundled
 * Rajdhani instead of the user's palette and font, so nothing there can render white.
 */
interface TokensOnlyScreen

/** Shared chrome for the tokens-only settings screens (chromekit 1.2, in the active theme). */
object HudScreen {
    private fun px(ctx: Context, dp: Float) = dp * ctx.resources.displayMetrics.density

    /** Glass: the main panel's backdrop opacity (less blurred than the item panels, which use 1). */
    private const val SCREEN_BACKDROP_ALPHA = 0.5f
    /** Glass: the main panel's fill opacity relative to the glass surface alpha (lighter than the items). */
    private const val SCREEN_FILL_ALPHA = 0.5f

    /**
     * Screen frame (the main panel under the settings items): 1dp red.dim with the 10dp panel cut on
     * the top-start and bottom-end corners, on [screen] (inside the system bar insets). In glass
     * mode it has its own frosted background, lighter, less opaque and less blurred than the items.
     */
    fun frame(screen: View, frame: ChamferedFrame) {
        val ctx = screen.context
        frame.density = ctx.resources.displayMetrics.density
        frame.chamferPx = px(ctx, ChamferedFrame.PANEL_CHAMFER_DP)
        frame.strokePx = px(ctx, Tokens.Shape.BORDER_DP)
        frame.borderColor = ThemeRole.BORDER
        // Full screen, no room outside it: the Shadow glow fades inward from the frame line
        frame.allowShadow = true
        frame.shadowMode = ShadowMode.INSIDE
        frame.backdrop = true
        frame.backdropAlpha = SCREEN_BACKDROP_ALPHA
        frame.hook(screen)
        screen.background = frame
        val b = px(ctx, Tokens.Shape.BORDER_DP).toInt().coerceAtLeast(1)
        screen.setPadding(b, b, b, b)
    }

    /**
     * Window keeps the background image / colour. The main panel: glass, surface.2 at half the glass
     * surface alpha over a half-strength backdrop; solid, bg (half transparent over an image), so the
     * surface.1 item panels stand out.
     */
    fun refresh(activity: Activity, frame: ChamferedFrame) {
        Palette.applyWindow(activity)
        val g = ActiveTheme.glassStyle
        frame.fillColor = when {
            g != null -> ColorUtils.setAlphaComponent(ActiveTheme.theme.surface2, (g.surfaceAlpha * SCREEN_FILL_ALPHA * 255).toInt().coerceIn(0, 255))
            Wallpaper.isVisible(activity) -> ColorUtils.setAlphaComponent(ThemeColor.BG, 0x80)
            // None: pure black; theme colour: the theme background
            else -> Wallpaper.baseColor(activity)
        }
    }

    /**
     * chromekit panel: surface.1 fill (the scrim, translucent, in glass mode), 1dp frame in the
     * frame colour, the panel cut on the top-start and bottom-end corners (rows sit between the
     * cuts). Glass: frosted backdrop. No Shadow glow (Oni3xe: only the screen frame glows in
     * settings), so there's no glow room: the frame line sits on the gutter in every theme and mode.
     */
    fun panel(v: View) {
        val fill = panelFill()
        // No Shadow around the item slates (the screen frame keeps its glow), so no glow room either
        val f = ChamferedFrame.attach(v, ChamferedFrame.PANEL_CHAMFER_DP, 0f, ThemeRole.BORDER, fill = fill,
            contentPadDp = Tokens.Shape.BORDER_DP, topPadDp = ChamferedFrame.PANEL_CHAMFER_DP, backdrop = true,
            allowShadow = false)
        v.setPadding(v.paddingLeft, v.paddingTop, v.paddingRight, v.paddingTop)
        val room = -f.outerPx().toInt()
        (v.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
            if (lp.marginStart != room || lp.marginEnd != room) { lp.marginStart = room; lp.marginEnd = room; v.layoutParams = lp }
        }
        // The panel reaches into the gutter past its parent's bounds: neither the parent nor the
        // grandparent may clip it, or the glow is cut off at the sides
        ChamferedFrame.unclip(v, levels = 2)
        f.invalidateSelf()
    }

    /** Panel fill: surface.1 (never black), the translucent scrim in glass mode. */
    fun panelFill(): Int = if (ActiveTheme.glass) ThemeColor.SCRIM else ThemeColor.SURFACE_1

    /** 1dp row divider in the frame colour (red.dim, in glass mode too), inset to the 12dp gutters. */
    /**
     * Inflates one settings row (item_hud_row) into [parent] without attaching it: [label] on the
     * left, the value view capped at 45% of the screen width, the header pulse and the chromekit
     * press on tap. Returns the row and its value view.
     */
    fun settingsRow(parent: ViewGroup, label: String, onClick: () -> Unit): Pair<View, TextView> {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_hud_row, parent, false)
        val stateView = v.findViewById<TextView>(R.id.rowState)
        stateView.maxWidth = (parent.resources.displayMetrics.widthPixels * 0.45f).toInt()
        v.findViewById<TextView>(R.id.rowLabel).text = label
        v.setOnClickListener { HeaderDividerHost.pulseHeader(); onClick() }
        HudPress.row(v)
        return v to stateView
    }

    fun divider(ctx: Context) = View(ctx).apply {
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, px(ctx, 1f).toInt().coerceAtLeast(1)).apply {
            val m = px(ctx, Tokens.Space.GUTTER.toFloat()).toInt(); marginStart = m; marginEnd = m
        }
        setBackgroundColor(ThemeRole.BORDER)
    }

    /** Token colours for [CyberDialog]s opened from a [TokensOnlyScreen] (same roles as [Palette.Colors]). */
    val DIALOG_COLORS: Palette.Colors get() = Palette.Colors(
        background = ThemeColor.BG,
        foreground = ThemeColor.RED,
        muted = ThemeColor.TEXT_MUTED,
        accent = ThemeColor.CYAN,
        border = ThemeRole.BORDER,
        text = ThemeColor.TEXT,
        textSoft = ThemeColor.TEXT_MUTED,
        mid = ThemeColor.CYAN_DIM,
        dim = ThemeColor.CYAN,
        dialogBorder = ThemeColor.RED,
        searchBg = ThemeColor.SURFACE_1,
        press = ThemeColor.RED,
        highlight = ThemeColor.CYAN_DEEP,
        ripple = ThemeColor.RED_DEEP,
        edge = ThemeColor.RED_DEEP,
        important = ThemeColor.RED,
        // Dialog list rows: titles in text (the selected row turns cyan)
        option = ThemeColor.TEXT,
        clock = ThemeColor.CYAN,
        task = ThemeColor.TEXT,
        taskDone = ThemeColor.CYAN,
    )
}
