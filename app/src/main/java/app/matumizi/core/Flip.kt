package app.matumizi.core

/**
 * The ring turning over. Tapping it spins it half a turn about its vertical middle, and what was the back of it,
 * facing away, comes round to face you with the sum behind the big number.
 *
 * Only one side is ever drawn: the front until the quarter turn, where the ring is edge-on and cannot be seen, and
 * the back after it. The two answers here are exact opposites for every angle, including one that is not a number, so
 * there is never a moment with both sides drawn on top of each other, and never one with neither, which would leave
 * the screen blank.
 */
object Flip {
    /** The angle at which the front faces you. */
    const val FRONT = 0f

    /** The angle at which the back faces you. */
    const val BACK = 180f

    /** The angle at which the ring is edge-on, so neither side can be seen. */
    private const val EDGE_ON = 90f

    /** Where the flip is heading: the back when [showBack], the front otherwise. */
    fun target(showBack: Boolean): Float = if (showBack) BACK else FRONT

    /** True while the front is the side to draw. An angle that is not a number counts as the front. */
    fun frontShows(angle: Float): Boolean = !(angle > EDGE_ON)

    /** True while the back is the side to draw. */
    fun backShows(angle: Float): Boolean = angle > EDGE_ON
}
