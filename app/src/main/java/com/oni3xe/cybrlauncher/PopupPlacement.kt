package com.oni3xe.cybrlauncher

/** Placement of the add-task popup, pure (unit tested). */
object PopupPlacement {
    /** How far the add-task popup sits below its former place (centred above the keyboard): 0.75in = 120dp. */
    const val ADD_TASK_DROP_DP = 120

    /**
     * Where the card's top goes, pure: centred in the room above [imeAnchorPx] (between the
     * system bars), then [dropPx] lower, kept inside the bars. Computed once per show.
     */
    fun fixedCardTop(hostH: Int, barTop: Int, barBottom: Int, imeAnchorPx: Int, cardH: Int, dropPx: Int): Int {
        val bottom = hostH - maxOf(barBottom, imeAnchorPx)
        val centred = barTop + (bottom - barTop - cardH) / 2
        val maxTop = (hostH - barBottom - cardH).coerceAtLeast(barTop)
        return (centred + dropPx).coerceIn(barTop, maxTop)
    }
}
