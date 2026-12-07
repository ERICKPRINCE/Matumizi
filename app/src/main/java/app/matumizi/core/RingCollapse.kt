package app.matumizi.core

/**
 * How the big "safe to spend" ring gives way to a slim bar when the list scrolls up under it. Every number here
 * is a plain function of the scroll position, so the screen only measures pixels and applies what comes back,
 * and none of it needs a phone to test.
 */
object RingCollapse {
    /** The ring has shrunk to this share of its size by the time it has gone. */
    const val END_SCALE = 0.7f

    /** The ring fades out and the bar fades in between these two points of the collapse (0 to 1). */
    const val FADE_FROM = 0.35f
    const val FADE_TO = 0.85f

    /**
     * How far the ring has gone, from 0 (all of it still below the edge) to 1 (all of it above the edge).
     *
     * @param ringTop where the ring's top edge is, in the list's own pixels; null when the ring is not among
     *   the items on screen
     * @param ringHeight the ring's height in pixels
     * @param edge where the pinned bar ends, in the same pixels: the ring starts to go once its top passes it
     * @param scrolledPast only used when [ringTop] is null: true if the ring is above the screen, false if
     *   it is below
     */
    fun progress(ringTop: Int?, ringHeight: Int, edge: Int, scrolledPast: Boolean): Float {
        if (ringTop == null) return if (scrolledPast) 1f else 0f
        if (ringHeight <= 0) return 0f
        return ((edge - ringTop).toFloat() / ringHeight.toFloat()).coerceIn(0f, 1f)
    }

    /** The ring's size as it goes: 1 untouched, [END_SCALE] once gone. */
    fun ringScale(progress: Float): Float = 1f + (END_SCALE - 1f) * progress.coerceIn(0f, 1f)

    /** How much of the pinned bar shows: 0 hidden, 1 solid. */
    fun barAlpha(progress: Float): Float = smoothStep(FADE_FROM, FADE_TO, progress)

    /**
     * How much of the ring shows. It always adds up with [barAlpha] to exactly 1, so the amount never fades
     * away between the two.
     */
    fun ringAlpha(progress: Float): Float = 1f - barAlpha(progress)

    /**
     * True once the bar is at least half there. From then on it is the one a screen reader announces, and the
     * ring stays quiet, so the same amount is never read twice.
     */
    fun barSpoken(progress: Float): Boolean = barAlpha(progress) >= 0.5f

    /** 0 below [from], 1 above [to], and a smooth S-shaped ramp between the two. */
    fun smoothStep(from: Float, to: Float, x: Float): Float {
        if (to <= from) return if (x >= to) 1f else 0f
        val t = ((x - from) / (to - from)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }
}
