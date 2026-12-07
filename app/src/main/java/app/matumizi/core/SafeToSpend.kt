package app.matumizi.core

import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * What is safe to spend today, worked out from the monthly budget.
 *
 * Today's allowance is what was left of the budget when today began, shared evenly over the days still
 * to go this month (today included). It stays fixed all day: spending more uses up more of it, it does
 * not move the goalposts. Amounts are in cents, like everywhere else in the core.
 */
object SafeToSpend {
    enum class Status {
        /** No monthly budget is set, so there is nothing to measure against. */
        NO_BUDGET,

        /** Today's spending is within today's allowance. */
        ON_TRACK,

        /** Today went past its share, but the month is still inside the budget. */
        OVER_TODAY,

        /** The whole month's budget is used up. */
        OVER_MONTH
    }

    data class Result(
        val status: Status,
        /** Today's share of the budget, fixed at the start of the day. */
        val allowanceToday: Long,
        /** The allowance minus what was spent today; negative once today is over its share. */
        val leftToday: Long,
        /** The budget minus the month's spending; negative once the month is over. */
        val monthLeft: Long,
        /** Days left in the month, today included. */
        val daysLeft: Int,
        /** What each day after today can average to stay inside the budget (0 on the last day). */
        val perDayAfterToday: Long
    ) {
        /** How much of today's allowance is still unspent, from 0 to 1, for drawing the ring. */
        val fractionLeft: Float
            get() = if (allowanceToday <= 0L) 0f else (leftToday.toFloat() / allowanceToday.toFloat()).coerceIn(0f, 1f)
    }

    /**
     * [monthSpent] is everything counted since the 1st, today included; [todaySpent] is today's part of it.
     */
    fun compute(budgetCents: Long, monthSpent: Long, todaySpent: Long, today: LocalDate): Result {
        val daysLeft = today.lengthOfMonth() - today.dayOfMonth + 1
        if (budgetCents <= 0L) {
            return Result(Status.NO_BUDGET, 0L, 0L, 0L, daysLeft, 0L)
        }
        val monthLeft = budgetCents - monthSpent
        val remainingAtStartOfDay = budgetCents - (monthSpent - todaySpent)
        // Both daily amounts are rounded down to whole shillings: a daily allowance of "136.33" says more
        // than the maths can promise, and rounding down never tells you that you can spend more than you can.
        val allowance = if (remainingAtStartOfDay <= 0L) 0L else wholeShillings(remainingAtStartOfDay / daysLeft)
        val leftToday = allowance - todaySpent
        val perDayAfterToday =
            if (daysLeft > 1 && monthLeft > 0L) wholeShillings(monthLeft / (daysLeft - 1)) else 0L
        val status = when {
            monthLeft < 0L -> Status.OVER_MONTH
            leftToday < 0L -> Status.OVER_TODAY
            else -> Status.ON_TRACK
        }
        return Result(status, allowance, leftToday, monthLeft, daysLeft, perDayAfterToday)
    }

    /** 13633 -> 13600: cents rounded down to a whole shilling (for amounts that are not negative). */
    private fun wholeShillings(cents: Long): Long = cents / 100L * 100L
}

/** Sizing and wording for the "in your words" card on Insights. */
object Words {
    const val MIN_SP = 19f
    const val MAX_SP = 32f

    /**
     * The text size for a reason that took [cents] of spending when the biggest reason in the group took
     * [biggest]. The square root keeps small reasons readable instead of shrinking them to nothing.
     */
    fun sizeSp(cents: Long, biggest: Long): Float {
        if (biggest <= 0L || cents <= 0L) return MIN_SP
        val share = (cents.toDouble() / biggest.toDouble()).coerceIn(0.0, 1.0)
        return (MIN_SP + (MAX_SP - MIN_SP) * sqrt(share)).toFloat()
    }

    /**
     * A short amount in whole shillings, rounded down: 43000 -> "430", 790000 -> "7.9k",
     * 2748000 -> "27k", 120000000 -> "1.2M". A negative amount keeps its minus sign.
     */
    fun compact(cents: Long): String {
        val sign = if (cents < 0L) "-" else ""
        val shillings = abs(cents) / 100
        val text = when {
            shillings < 1_000L -> shillings.toString()
            shillings < 10_000L -> tenths(shillings / 100, "k")
            shillings < 1_000_000L -> (shillings / 1_000).toString() + "k"
            else -> tenths(shillings / 100_000, "M")
        }
        return sign + text
    }

    /** 79 tenths -> "7.9k", 80 tenths -> "8k". */
    private fun tenths(tenths: Long, unit: String): String {
        val whole = tenths / 10
        val part = tenths % 10
        return if (part == 0L) "$whole$unit" else "$whole.$part$unit"
    }

    /** A reason as it should read in the card: trimmed, with the first letter capitalised. */
    fun display(reason: String): String = reason.trim().replaceFirstChar { it.uppercase() }
}
