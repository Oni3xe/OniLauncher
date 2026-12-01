package com.oni3xe.cybrlauncher

import android.content.Context
import android.graphics.Typeface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.oni3xe.chromekit.HudGlitch
import com.oni3xe.chromekit.HudGlitchHeader
import com.oni3xe.chromekit.HudGlitchText
import com.oni3xe.chromekit.rememberHudGlitch
import com.oni3xe.chromekit.systemReduceMotion
import com.oni3xe.chromekit.theme.ChromekitTokens
import com.oni3xe.chromekit.theme.CybrColors
import com.oni3xe.chromekit.theme.CybrTheme
import com.oni3xe.chromekit.theme.JetBrainsMono
import com.oni3xe.chromekit.theme.ShadowStyle
import com.oni3xe.cybrlauncher.chromekit.theme.ActiveTheme
import com.oni3xe.cybrlauncher.chromekit.theme.ThemeColor

/**
 * Settings and gestures host chromekit's [HudGlitchHeader]: the 1dp frame line is the header's
 * bottom border, scanlines stay on the header, and [pulseHeader] runs the full burst. Home does
 * not use that header. Its clock is a [HudGlitchText] whose burst runs only from [pulseClock].
 */
object HeaderDividerHost {
    var headerGlitch: HudGlitch? = null
        private set
    var clockGlitch: HudGlitch? = null
        private set

    private var clockTime by mutableStateOf("00:00")
    private var clockSizeSp by mutableFloatStateOf(52f)
    private var clockType by mutableStateOf<Typeface?>(null)
    private var themeTick by mutableIntStateOf(0)

    fun pulseHeader() { headerGlitch?.pulse() }

    /** Home's clock burst. Not the header glitch, and not called from any other button. */
    fun pulseClock() { clockGlitch?.pulse() }

    fun pulseHeaderFrom(ctx: Context) {
        if (ctx is SettingsActivity || ctx is GesturesActivity) pulseHeader()
    }

    fun setClock(text: String, sizeSp: Float) {
        clockTime = text
        clockSizeSp = sizeSp
    }

    fun clockLabel(): String = clockTime

    fun setClockTypeface(typeface: Typeface) { clockType = typeface }

    /** Re-reads theme colours into the open compositions. */
    fun noteTheme() { themeTick++ }

    /**
     * Binds one screen's header. The page status belongs to that screen (each settings page is
     * its own activity), so going back to the main page never shows a sub-page's title.
     */
    fun bindHeader(view: ComposeView, title: String, status: String, preview: HudGlitch? = null) {
        prepare(view)
        view.setContent {
            themeTick
            CybrTheme(tokens = tokens()) {
                if (preview != null) {
                    SideEffect { headerGlitch = preview; view.setTag(R.id.tag_header_glitch, preview) }
                    HudGlitchHeader(title, status, reducedMotion = false, glitch = preview)
                } else {
                    val reduced = systemReduceMotion()
                    val g = rememberHudGlitch(enabled = !reduced)
                    SideEffect { headerGlitch = g; view.setTag(R.id.tag_header_glitch, g) }
                    HudGlitchHeader(title, status, reducedMotion = reduced, glitch = g)
                }
            }
        }
    }

    /** From onResume: [pulseHeader] drives this screen's header again, not the page that was on top. */
    fun resumeHeader(view: ComposeView) {
        (view.getTag(R.id.tag_header_glitch) as? HudGlitch)?.let { headerGlitch = it }
    }

    fun bindClock(view: ComposeView, preview: HudGlitch? = null) {
        prepare(view)
        view.setContent {
            themeTick
            CybrTheme(tokens = tokens()) {
                val reduced = systemReduceMotion()
                val g = preview ?: rememberHudGlitch(enabled = !reduced)
                SideEffect { clockGlitch = g }
                ClockLine(if (reduced) null else g)
            }
        }
    }

    @Composable
    private fun ClockLine(glitch: HudGlitch?) {
        val family = clockType?.let { FontFamily(it) } ?: JetBrainsMono
        HudGlitchText(
            text = clockTime,
            style = TextStyle(
                fontFamily = family,
                fontWeight = FontWeight.Bold,
                fontSize = clockSizeSp.sp,
                letterSpacing = (clockSizeSp * -0.04f).sp,
            ),
            color = Color(ThemeColor.RED),
            glitch = glitch,
            bands = true,
            flash = false,
        )
    }

    private fun prepare(view: ComposeView) {
        view.setTag(R.id.tag_color_skip, true)
        view.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        view.setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
    }

    private fun tokens() = ChromekitTokens.copy(
        colors = CybrColors(
            bg = Color(ThemeColor.BG),
            surface1 = Color(ThemeColor.SURFACE_1),
            surface2 = Color(ThemeColor.SURFACE_2),
            scrim = Color(ThemeColor.SCRIM),
            redBright = Color(ThemeColor.RED_BRIGHT),
            red = Color(ThemeColor.RED),
            redDim = Color(ThemeColor.RED_DIM),
            redDeep = Color(ThemeColor.RED_DEEP),
            cyanBright = Color(ThemeColor.CYAN_BRIGHT),
            cyan = Color(ThemeColor.CYAN),
            cyanDim = Color(ThemeColor.CYAN_DIM),
            cyanDeep = Color(ThemeColor.CYAN_DEEP),
            text = Color(ThemeColor.TEXT),
            textMuted = Color(ThemeColor.TEXT_MUTED),
            disabled = Color(ThemeColor.DISABLED),
            green = Color(ThemeColor.GREEN),
            gold = Color(ThemeColor.GOLD),
            error = Color(ThemeColor.ERROR),
            warning = Color(ThemeColor.WARNING),
        ),
        shadow = ActiveTheme.shadowStyle?.let { ShadowStyle(it.alpha, it.radiusDp, it.edgeAlpha, it.edgeWidthDp) },
    )
}
