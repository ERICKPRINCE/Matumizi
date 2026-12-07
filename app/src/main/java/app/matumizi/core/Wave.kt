package app.matumizi.core

import kotlin.math.PI

/**
 * The over-budget ring's wave over time. The ring rises from flat to wavy, travels round at full height for a few
 * seconds, then eases down to a gentle height while it slows to a stop, and stays that way. Nothing on Home moves for
 * ever. Every number here is a plain function of the time since the wave began, so none of it needs a phone to test.
 */
object WaveRun {
    /** The ring turns from flat to fully wavy over this long. */
    const val RISE_MS = 600f

    /** The wave is at full height, and moving, until this moment. */
    const val RUN_MS = 4_000f

    /** After that it eases down to its resting height over this long, still moving, and then stops. */
    const val SETTLE_MS = 800f

    /** The whole run, from the ring turning wavy to it standing still. */
    const val TOTAL_MS = RUN_MS + SETTLE_MS

    /** The height the wave rests at once it has settled, as a share of its full height: gentle, not flat. */
    const val REST = 0.5f

    /** How tall the wave is [elapsedMs] after it began: 0 flat, 1 full height. A broken time reads as at rest. */
    fun amplitude(elapsedMs: Float): Float {
        if (elapsedMs.isNaN()) return REST
        val rise = RingCollapse.smoothStep(0f, RISE_MS, elapsedMs)
        val settle = RingCollapse.smoothStep(RUN_MS, TOTAL_MS, elapsedMs)
        return rise * (1f - (1f - REST) * settle)
    }

    /** True while the wave is still travelling round the ring. It is false from [TOTAL_MS] on, and for a broken time. */
    fun moving(elapsedMs: Float): Boolean = elapsedMs < TOTAL_MS
}

/**
 * How the rows blur as they slide up under the pinned bar. The blur is strongest at the very top of the list and
 * fades to nothing where the bar ends, so a row at rest below the bar is never blurred at all.
 */
object BarBlur {
    /** The blur never ends closer to the top than this share of the list's height... */
    const val MIN_END = 0.02f

    /** ...or further down than this share, however short the list is. */
    const val MAX_END = 0.6f

    /** Used while the list's height is not known yet. */
    const val FALLBACK_END = 0.12f

    /**
     * Where the blur has faded to nothing, as a share of the list's height (0 is the top edge, 1 the bottom).
     *
     * @param clearFrom how far down the list the bar's blur reaches, in the same units as [listHeight]
     * @param listHeight the list's height; zero, negative or not a number while it has not been measured
     */
    fun fadeEnd(clearFrom: Float, listHeight: Float): Float {
        if (!(listHeight > 0f)) return FALLBACK_END
        val share = clearFrom / listHeight
        return if (share.isNaN()) FALLBACK_END else share.coerceIn(MIN_END, MAX_END)
    }
}

/** The soft light round the ring's arc, coloured like the arc. */
object Glow {
    /** How strong the glow is right against the arc, as an opacity. Soft: it is a halo, not a spotlight. */
    const val STRENGTH = 0.38f

    /** A full turn, in radians. */
    const val FULL_TURN = (2.0 * PI).toFloat()

    /** How far round the circle the arc goes, in radians, for a ring that is [fraction] full. */
    fun sweepRadians(fraction: Float): Float =
        if (fraction.isNaN()) 0f else FULL_TURN * fraction.coerceIn(0f, 1f)

    /** How strong the glow is for a ring that is [fraction] full. It grows in with the arc, so an empty ring has none. */
    fun strength(fraction: Float): Float =
        if (fraction.isNaN()) 0f else STRENGTH * RingCollapse.smoothStep(0f, 0.06f, fraction)
}
