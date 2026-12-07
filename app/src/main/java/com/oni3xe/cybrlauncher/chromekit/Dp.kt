package com.oni3xe.cybrlauncher.chromekit

import android.content.Context
import android.util.TypedValue
import android.view.View

/** [v] dp in pixels, unrounded. */
fun Context.dpF(v: Float): Float =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics)

/** [v] dp in whole pixels, truncated toward zero. */
fun Context.dp(v: Float): Int = dpF(v).toInt()

fun Context.dp(v: Int): Int = dp(v.toFloat())

fun View.dp(v: Float): Int = context.dp(v)

fun View.dp(v: Int): Int = context.dp(v)
