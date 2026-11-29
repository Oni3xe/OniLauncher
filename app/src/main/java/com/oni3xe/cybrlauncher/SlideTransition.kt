package com.oni3xe.cybrlauncher

import android.content.Context
import android.provider.Settings
import android.view.View
import android.view.animation.Animation
import android.view.animation.AnimationUtils

/**
 * The settings slide, reused in-window. Settings pages open and close with the system's activity
 * transition: the `activityOpenEnterAnimation` / `activityCloseEnterAnimation` of this theme's
 * `windowAnimationStyle` (the launcher defines no custom one). [play] loads those exact animation
 * resources, so All Apps slides with the same spec, duration and easing as settings on this device,
 * and scales them like the system scales that transition: by the "transition animation scale"
 * (0 = off, which "remove animations" also sets).
 */
object SlideTransition {
    enum class Kind(val attr: Int) {
        /** A screen opening (settings page in; All Apps in). */
        OPEN(android.R.attr.activityOpenEnterAnimation),
        /** A screen closing (back to the previous settings page; back home from All Apps). */
        CLOSE(android.R.attr.activityCloseEnterAnimation),
    }

    /** Off at scale 0 (or below), like the system's activity transitions. */
    fun enabled(transitionScale: Float): Boolean = transitionScale > 0f

    /** The duration the system would use for a [baseMs] transition at [transitionScale]. */
    fun scaledMs(baseMs: Long, transitionScale: Float): Long =
        if (!enabled(transitionScale)) 0L else (baseMs * transitionScale).toLong()

    fun transitionScale(ctx: Context): Float = runCatching {
        Settings.Global.getFloat(ctx.contentResolver, Settings.Global.TRANSITION_ANIMATION_SCALE, 1f)
    }.getOrDefault(1f)

    /** The system animation settings uses for [kind], from this theme's window animation style; null if none. */
    fun load(ctx: Context, kind: Kind): Animation? = runCatching {
        val t = ctx.theme.obtainStyledAttributes(intArrayOf(android.R.attr.windowAnimationStyle))
        val style = t.getResourceId(0, 0)
        t.recycle()
        if (style == 0) return@runCatching null
        val a = ctx.obtainStyledAttributes(style, intArrayOf(kind.attr))
        val res = a.getResourceId(0, 0)
        a.recycle()
        if (res == 0) null else AnimationUtils.loadAnimation(ctx, res)
    }.getOrNull()

    /** Plays the settings [kind] slide on [view] (already in its new state); nothing with reduced motion. */
    fun play(view: View, kind: Kind) {
        view.clearAnimation()
        val scale = transitionScale(view.context)
        if (!enabled(scale) || !view.isShown) return
        val anim = load(view.context, kind) ?: return
        if (scale != 1f) anim.scaleCurrentDuration(scale)
        view.startAnimation(anim)
    }
}
