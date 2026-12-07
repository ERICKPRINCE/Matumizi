package app.matumizi.core

/**
 * Spots a payment that arrives while the app is open, so its row can drop in with a highlight. Loading the list,
 * restoring a backup or reading old texts must never look like "something just came in", so a row only counts
 * when it is both new to the list and recent.
 */
object Arrivals {
    /** A payment older than this when it first appears is history being loaded, not something that just arrived. */
    const val RECENT_MS = 2L * 60 * 1000

    /** The phone's clock and the text's own time can disagree a little; a row this far ahead is still "just now". */
    const val CLOCK_SLACK_MS = 5L * 60 * 1000

    /** More new, recent payments than this at once is an import or a restore, not payments arriving. */
    const val MAX_AT_ONCE = 4

    /** What this needs to know about a saved payment. */
    class Row(val id: Long, val time: Long)

    /**
     * The ids of the payments that just arrived, in the order given.
     *
     * @param known the ids the list had last time, or null the first time (so loading the list never counts)
     * @param rows every saved payment now
     */
    fun fresh(known: Set<Long>?, rows: List<Row>, now: Long): List<Long> {
        if (known == null) return emptyList()
        val arrived = rows.filter { it.id !in known && it.time >= now - RECENT_MS && it.time <= now + CLOCK_SLACK_MS }
        return if (arrived.size > MAX_AT_ONCE) emptyList() else arrived.map { it.id }
    }

    /** Every id in [rows], to hand back as `known` on the next look. */
    fun ids(rows: List<Row>): Set<Long> = rows.mapTo(HashSet()) { it.id }
}

/**
 * Whether a payment has just carried today's spending over a line that deserves a small buzz in the hand:
 * three quarters of today's share, or all of it. Only spending that goes up can cross a line, and a line is only
 * crossed once: further payments after it stay quiet.
 */
object DayMilestone {
    enum class Level { NONE, THREE_QUARTERS, FULL }

    /**
     * @param allowance today's share in cents (0 or less means there is no share to measure against)
     * @param spentBefore today's spending before the payment
     * @param spentAfter today's spending after it
     */
    fun crossed(allowance: Long, spentBefore: Long, spentAfter: Long): Level {
        if (allowance <= 0L || spentAfter <= spentBefore) return Level.NONE
        return when {
            !reached(spentBefore, allowance, 100) && reached(spentAfter, allowance, 100) -> Level.FULL
            !reached(spentBefore, allowance, 75) && reached(spentAfter, allowance, 75) -> Level.THREE_QUARTERS
            else -> Level.NONE
        }
    }

    private fun reached(spent: Long, allowance: Long, percent: Int): Boolean = spent * 100L >= allowance * percent
}
