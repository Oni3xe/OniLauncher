package com.oni3xe.cybrlauncher

import kotlin.math.max
import kotlin.math.roundToInt

/** Wallpaper sizing math, kept free of Android classes so it can be unit tested. */
internal object WallpaperSize {
    /** Longest side an imported wallpaper is stored at. */
    const val IMPORT_MAX_SIDE = 4096

    /** Largest power-of-2 sample that keeps the decoded image at least [tw] wide and [th] tall. */
    fun coverSample(width: Int, height: Int, tw: Int, th: Int): Int {
        var sample = 1
        while (width / (sample * 2) >= tw && height / (sample * 2) >= th) sample *= 2
        return sample
    }

    /**
     * The size that exactly covers [tw]x[th] (width >= tw and height >= th, aspect kept), never
     * larger than the source and with the longest side at most [maxSide].
     */
    fun coverSize(width: Int, height: Int, tw: Int, th: Int, maxSide: Int): Pair<Int, Int> {
        var scale = max(tw.toDouble() / width, th.toDouble() / height).coerceAtMost(1.0)
        val longest = max(width, height) * scale
        if (longest > maxSide) scale *= maxSide / longest
        return (width * scale).roundToInt().coerceAtLeast(1) to (height * scale).roundToInt().coerceAtLeast(1)
    }
}
