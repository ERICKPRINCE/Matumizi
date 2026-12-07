package app.matumizi.core

/**
 * The sum behind the big number on Home, for when you ask "why this much?". Tapping the ring turns it over to these
 * lines, which are the same steps [SafeToSpend] takes, in the same order, with the same rounding, so each line follows
 * from the one before it and the last one is exactly what the ring said.
 *
 * Money still to spend is rounded down to a whole shilling and money already spent is rounded up, as on the ring
 * itself, so the sum never flatters you and the displayed lines always add up.
 */
object WhyAmount {
    /** How one line's amount is rounded to whole shillings for show: money still to spend down, money spent up. */
    enum class Rounding { DOWN, UP }

    /**
     * One line of the sum.
     *
     * @param minus true when the amount is taken away from the line above it
     * @param strong true for the line that is the answer
     */
    data class Line(
        val label: String,
        val cents: Long,
        val rounding: Rounding,
        val minus: Boolean = false,
        val strong: Boolean = false
    )

    /** The small heading over the lines. */
    const val TITLE = "HOW IT ADDS UP"

    /**
     * The lines for the ring as it stands. Empty when no monthly budget is set, because then there is no sum.
     *
     * @param monthSpent everything counted since the 1st, today included, as given to [SafeToSpend.compute]
     * @param todaySpent today's part of it
     */
    fun lines(safe: SafeToSpend.Result, monthSpent: Long, todaySpent: Long): List<Line> = when (safe.status) {
        SafeToSpend.Status.NO_BUDGET -> emptyList()
        SafeToSpend.Status.ON_TRACK -> listOf(
            // What was left of the budget when today began: the month's money left now, plus today's spending.
            Line("Left this month, from today's start", safe.monthLeft + todaySpent, Rounding.DOWN),
            Line(sharedOver(safe.daysLeft), safe.allowanceToday, Rounding.DOWN),
            Line("Spent today", todaySpent, Rounding.UP, minus = true),
            Line("Safe to spend", safe.leftToday, Rounding.DOWN, strong = true)
        )
        SafeToSpend.Status.OVER_TODAY -> listOf(
            Line("Today's share", safe.allowanceToday, Rounding.DOWN),
            Line("Spent today", todaySpent, Rounding.UP, minus = true),
            Line("Over today by", -safe.leftToday, Rounding.UP, strong = true),
            Line("Left for the month", safe.monthLeft, Rounding.DOWN)
        )
        SafeToSpend.Status.OVER_MONTH -> listOf(
            Line("Budget", safe.monthLeft + monthSpent, Rounding.DOWN),
            Line("Spent this month", monthSpent, Rounding.UP, minus = true),
            Line("Over budget by", -safe.monthLeft, Rounding.UP, strong = true)
        )
    }

    /** "Shared over 5 days", or "Shared over 1 day" on the last day of the month. */
    fun sharedOver(daysLeft: Int): String = "Shared over $daysLeft " + if (daysLeft == 1) "day" else "days"
}
