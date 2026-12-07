package app.matumizi.core

import java.time.Instant
import java.time.ZoneId

/** The one short line about today's budget that goes into the payment pop-up. */
object LeftToday {
    /**
     * @param all every saved payment, including the one the pop-up is about
     * @return the line, or null when no monthly budget is set
     */
    fun line(budgetCents: Long, all: List<Spendable>, now: Long, zone: ZoneId): String? {
        if (budgetCents <= 0L) return null
        val (monthFrom, monthTo) = Stats.rangeMillis(Period.MONTH, now, zone)
        val (todayFrom, todayTo) = Stats.rangeMillis(Period.TODAY, now, zone)
        val monthSpent = Stats.total(Stats.inRange(all, monthFrom, monthTo))
        val todaySpent = Stats.total(Stats.inRange(all, todayFrom, todayTo))
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return describe(SafeToSpend.compute(budgetCents, monthSpent, todaySpent, today))
    }

    /** Money still to spend rounds down and money overspent rounds up, as on the Home ring. */
    fun describe(result: SafeToSpend.Result): String? = when (result.status) {
        SafeToSpend.Status.NO_BUDGET -> null
        SafeToSpend.Status.ON_TRACK -> Money.format(Money.whole(result.leftToday)) + " left today"
        SafeToSpend.Status.OVER_TODAY ->
            Money.format(Money.whole(-result.leftToday, roundUp = true)) + " over today's share"
        SafeToSpend.Status.OVER_MONTH ->
            Money.format(Money.whole(-result.monthLeft, roundUp = true)) + " over this month's budget"
    }

    /**
     * The line in the slim bar that takes the ring's place once the ring has scrolled away. Unlike [describe] it
     * always has something to say: with no budget set it reports what was spent today, as the ring does.
     */
    fun pinned(result: SafeToSpend.Result, todaySpentCents: Long): String =
        describe(result) ?: (Money.format(Money.whole(todaySpentCents, roundUp = true)) + " spent today")
}
