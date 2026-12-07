package app.matumizi.core

/**
 * The entrance Home plays when the app is opened: what is on the screen settles in from the top down, one piece after
 * another, and all of it is over within [TOTAL_MS]. The pieces take turns (the ring first, then what is under it, then
 * the rows), and each one fades in while rising a little into place.
 *
 * It all runs on one clock that counts milliseconds, and every number here is a plain function of that clock, so the
 * screen only reads the clock while drawing and nothing recomposes while it runs.
 */
object Entrance {
    /** The whole entrance is over within this time. The bars of the week follow the same rule. */
    const val TOTAL_MS = 600

    /** How long one piece takes to settle once its turn has come. */
    const val ITEM_MS = 320

    /** How many turns there are. Whatever is further down than this shares the last turn: it is off screen anyway. */
    const val TURNS = 8

    /** How far a piece rises into place, in dp. */
    const val RISE_DP = 12f

    /**
     * Which turn the thing at [position] in the list takes, counting from the ring at [ringPosition]. The ring goes
     * first, and anything above it (the card asking for permissions) goes with it.
     */
    fun turn(position: Int, ringPosition: Int): Int = (position - ringPosition).coerceIn(0, TURNS - 1)

    /** When turn [turn] begins, in milliseconds on the clock: the first at once, the last so that it ends at [TOTAL_MS]. */
    fun startMs(turn: Int): Float =
        Stagger.delayMs(turn.coerceIn(0, TURNS - 1), TURNS, TOTAL_MS, ITEM_MS).toFloat()

    /**
     * How far along the piece taking [turn] is when the clock reads [elapsedMs]: 0 before its turn, 1 once it has
     * settled, and a smooth S-shaped ramp between. A clock that is not a number counts as finished, so a broken
     * clock can only ever leave things in place, never hidden.
     */
    fun progress(elapsedMs: Float, turn: Int): Float {
        if (elapsedMs.isNaN()) return 1f
        val start = startMs(turn)
        return RingCollapse.smoothStep(start, start + ITEM_MS, elapsedMs)
    }

    /** How much of its rise a piece has still to go: 1 at the start, 0 once it has settled. */
    fun remaining(progress: Float): Float = 1f - progress.coerceIn(0f, 1f)
}
