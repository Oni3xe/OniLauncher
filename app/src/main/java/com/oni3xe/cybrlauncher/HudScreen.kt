package com.oni3xe.cybrlauncher

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.view.View
import android.widget.LinearLayout
import com.oni3xe.cybrlauncher.chromekit.Tokens

/**
 * Marks a screen whose chrome is chromekit tokens only (Settings and Gestures): it is not repainted
 * from the user palette, and [CyberDialog]s opened from it use token colours and the bundled
 * Rajdhani instead of the user's palette and font, so nothing there can render white.
 */
interface TokensOnlyScreen

/** Shared chrome for the tokens-only settings screens (chromekit 1.1). */
object HudScreen {
    private fun px(ctx: Context, dp: Float) = dp * ctx.resources.displayMetrics.density

    /** Screen frame: 1dp red.dim with the 6dp top-start chamfer, on [screen] (inside the system bar insets). */
    fun frame(screen: View, frame: ChamferedFrame) {
        val ctx = screen.context
        frame.chamferPx = px(ctx, Tokens.Shape.CHAMFER_DP)
        frame.strokePx = px(ctx, Tokens.Shape.BORDER_DP)
        frame.borderColor = Tokens.Role.BORDER
        screen.background = frame
        val b = px(ctx, Tokens.Shape.BORDER_DP).toInt().coerceAtLeast(1)
        screen.setPadding(b, b, b, b)
    }

    /** Window keeps the background image / colour; the screen fills surface.1 when there's no image. */
    fun refresh(activity: Activity, frame: ChamferedFrame) {
        Palette.applyWindow(activity)
        frame.fillColor = if (Wallpaper.isVisible(activity)) Color.TRANSPARENT else Tokens.Color.SURFACE_1
    }

    /** chromekit panel: scrim fill, 1dp red.dim frame, 6dp top-start chamfer (rows start below the cut). */
    fun panel(v: View) {
        ChamferedFrame.attach(v, Tokens.Shape.CHAMFER_DP, 0f, Tokens.Role.BORDER, fill = Tokens.Color.SCRIM, contentPadDp = Tokens.Shape.BORDER_DP)
        val b = px(v.context, Tokens.Shape.BORDER_DP).toInt().coerceAtLeast(1)
        v.setPadding(b, px(v.context, Tokens.Shape.CHAMFER_DP).toInt(), b, b)
    }

    /** 1dp red.deep row divider, inset to the 12dp gutters. */
    fun divider(ctx: Context) = View(ctx).apply {
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, px(ctx, 1f).toInt().coerceAtLeast(1)).apply {
            val m = px(ctx, Tokens.Space.GUTTER.toFloat()).toInt(); marginStart = m; marginEnd = m
        }
        setBackgroundColor(Tokens.Role.DIVIDER)
    }

    /** Token colours for [CyberDialog]s opened from a [TokensOnlyScreen] (same roles as [Palette.Colors]). */
    val DIALOG_COLORS = Palette.Colors(
        background = Tokens.Color.BG,
        foreground = Tokens.Color.RED,
        muted = Tokens.Color.TEXT_MUTED,
        accent = Tokens.Color.CYAN,
        border = Tokens.Role.BORDER,
        text = Tokens.Color.TEXT,
        textSoft = Tokens.Color.TEXT_MUTED,
        mid = Tokens.Color.CYAN_DIM,
        dim = Tokens.Color.CYAN,
        dialogBorder = Tokens.Color.RED,
        searchBg = Tokens.Color.SURFACE_1,
        press = Tokens.Color.RED,
        highlight = Tokens.Color.CYAN_DEEP,
        ripple = Tokens.Color.RED_DEEP,
        edge = Tokens.Color.RED_DEEP,
        important = Tokens.Color.RED,
        // Dialog list rows: titles in text (the selected row turns cyan)
        option = Tokens.Color.TEXT,
        clock = Tokens.Color.CYAN,
        task = Tokens.Color.TEXT,
        taskDone = Tokens.Color.CYAN,
    )
}
