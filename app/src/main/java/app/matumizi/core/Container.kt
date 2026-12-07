package app.matumizi.core

import kotlin.math.sqrt

/**
 * A rectangle given by its four edges, in pixels. It is the plain-Kotlin twin of Compose's Rect, so the movement of
 * the editor can be worked out, and tested, without the screen.
 */
data class Bounds(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width: Float get() = right - left
    val height: Float get() = bottom - top

    /** The part of this that lies inside [outer], or null when none of it does. */
    fun within(outer: Bounds): Bounds? {
        val l = maxOf(left, outer.left)
        val t = maxOf(top, outer.top)
        val r = minOf(right, outer.right)
        val b = minOf(bottom, outer.bottom)
        // Written so that a NaN edge, which compares false with everything, comes out as "nothing inside".
        return if (r > l && b > t) Bounds(l, t, r, b) else null
    }

    /** This rectangle made [factor] times as wide and as tall, about its own middle. */
    fun scaledAboutCentre(factor: Float): Bounds {
        val cx = (left + right) / 2f
        val cy = (top + bottom) / 2f
        val halfW = width * factor / 2f
        val halfH = height * factor / 2f
        return Bounds(cx - halfW, cy - halfH, cx + halfW, cy + halfH)
    }

    companion object {
        /** The rectangle [t] of the way from [from] to [to], edge by edge. */
        fun between(from: Bounds, to: Bounds, t: Float): Bounds = Bounds(
            from.left + (to.left - from.left) * t,
            from.top + (to.top - from.top) * t,
            from.right + (to.right - from.right) * t,
            from.bottom + (to.bottom - from.bottom) * t
        )
    }
}

/**
 * The editor growing out of the row (or the add button) that opened it, until it fills the screen, and shrinking
 * back onto it when it closes. One number, [p], runs the whole movement: 0 is the card sitting on its origin and 1
 * is the card filling the screen. Opening and closing just run [p] up and down; dragging the back gesture sets it
 * by hand. Everything here is a plain function of [p], so the card, its corners, its fill and its contents can
 * never get out of step.
 */
object ContainerMorph {
    /** How much of the screen the card starts from when nothing says where it comes from (a notification, say). */
    const val FALLBACK_SCALE = 0.9f

    /** How dark the rest of the screen goes behind a fully grown card. */
    const val MAX_SCRIM = 0.32f

    /** The card's rectangle at [p]. */
    fun bounds(origin: Bounds, whole: Bounds, p: Float): Bounds = Bounds.between(origin, whole, clamp(p))

    /**
     * The rectangle to grow from: the place the row or button was reported at, trimmed to what is on screen, or a
     * slightly shrunken copy of the screen when that place is unknown or not on screen at all.
     */
    fun originFor(reported: Bounds?, whole: Bounds): Bounds =
        reported?.within(whole) ?: whole.scaledAboutCentre(FALLBACK_SCALE)

    /**
     * How round the card's corners are: [max] while it is small, easing to square as it fills the screen. It falls
     * quickly at first and slowly at the end, so a card pulled back only a little by the back gesture already looks
     * visibly rounded.
     */
    fun cornerRadius(max: Float, p: Float): Float = max * sqrt(1f - clamp(p))

    /** How solid the card's colour is. It comes in over the first quarter, so the row beneath is covered by then. */
    fun fill(p: Float): Float = RingCollapse.smoothStep(0f, 0.25f, clamp(p))

    /** How visible the editor's contents are. They appear once the card is mostly grown, and go first on the way back. */
    fun content(p: Float): Float = RingCollapse.smoothStep(0.3f, 0.8f, clamp(p))

    /** The darkening of the screen around the card. */
    fun scrim(p: Float): Float = MAX_SCRIM * RingCollapse.smoothStep(0f, 0.5f, clamp(p))

    private fun clamp(p: Float): Float = if (p.isNaN()) 0f else p.coerceIn(0f, 1f)
}

/** The back gesture, held part-way: how far the card has come back towards its origin while a finger drags. */
object BackScrub {
    /**
     * How much of the way home a full-width swipe takes the card. It is deliberately short: the swipe shows where the
     * back is heading, and letting go does the rest.
     */
    const val TRAVEL = 0.15f

    /** The card's [p] for a swipe that has gone [progress] of the way (0 when it starts, 1 at the far edge). */
    fun at(progress: Float): Float {
        val x = if (progress.isNaN()) 0f else progress.coerceIn(0f, 1f)
        return 1f - TRAVEL * x
    }
}

/** Where a row of Home's list is on screen. */
object RowBounds {
    /**
     * The row's rectangle on screen, trimmed to the part that can be seen, or null when none of it is showing.
     *
     * @param listLeft where the list's left edge is on screen
     * @param listTop where the list's top edge is on screen
     * @param listWidth the list's width
     * @param listHeight the list's height
     * @param sidePadding the gap between the list's edge and its rows, on each side
     * @param hiddenTop how much of the top of the list is covered by the pinned bar, so a row half under it counts
     *   only for the half that shows
     * @param itemOffset the row's position as the list reports it: counted from where the content starts, which is
     *   below the list's top padding
     * @param itemSize the row's height
     * @param viewportStartOffset the list's own account of where its top edge is in that same counting; it is minus
     *   the top padding
     */
    fun of(
        listLeft: Float,
        listTop: Float,
        listWidth: Float,
        listHeight: Float,
        sidePadding: Float,
        hiddenTop: Float,
        itemOffset: Int,
        itemSize: Int,
        viewportStartOffset: Int
    ): Bounds? {
        val top = listTop + (itemOffset - viewportStartOffset)
        val row = Bounds(listLeft + sidePadding, top, listLeft + listWidth - sidePadding, top + itemSize)
        val visible = Bounds(listLeft, listTop + hiddenTop, listLeft + listWidth, listTop + listHeight)
        return row.within(visible)
    }
}
