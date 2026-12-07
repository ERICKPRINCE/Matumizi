package app.matumizi.core

import kotlin.math.exp

/**
 * Pulling the ring down to look for payments the phone missed: how far the ring stretches under the finger,
 * and what the little hint says at each stage.
 */
object Pull {
    /** Chosen so that a full pull (1.0, the distance that sets the search off) is 75% of the way to the limit. */
    private const val RATE = 1.386f

    /**
     * How far the ring stretches for a pull of [fraction] (1.0 is the pull that triggers the search), from 0
     * towards 1 but never reaching it. It gives way more and more, like a rubber band, so the ring never runs
     * away from the finger.
     */
    fun stretch(fraction: Float): Float {
        if (fraction.isNaN() || fraction <= 0f) return 0f
        return 1f - exp(-RATE * fraction)
    }

    /** True once the pull is long enough that letting go will search. */
    fun armed(fraction: Float): Boolean = fraction >= 1f

    enum class Hint { PULL, LET_GO, LOOKING }

    fun hint(fraction: Float, looking: Boolean): Hint = when {
        looking -> Hint.LOOKING
        armed(fraction) -> Hint.LET_GO
        else -> Hint.PULL
    }

    fun text(hint: Hint): String = when (hint) {
        Hint.PULL -> "Pull to look for new payments"
        Hint.LET_GO -> "Let go to look"
        Hint.LOOKING -> "Looking for new payments…"
    }
}
