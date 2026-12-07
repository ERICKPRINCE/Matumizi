package app.matumizi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

private data class ReasonRow(
    override val time: Long = 0L,
    override val amountCents: Long,
    override val kind: String = "TILL",
    override val direction: Int = -1,
    override val feeCents: Long = 0L,
    override val counterparty: String = "Someone",
    override val category: String = "",
    override val reason: String = "",
    override val counted: Boolean = true
) : Spendable

class SafeToSpendTest {
    // 28 November 2026: three days left in the month, today included.
    private val day28 = LocalDate.of(2026, 11, 28)

    @Test
    fun sharesWhatWasLeftAtTheStartOfTheDayOverTheRemainingDays() {
        // Budget 30,000; 27,480 spent in the month, of which 360 today. At the start of today 2,880 was left,
        // over 3 days (28th, 29th, 30th) = 960 a day. 360 spent today leaves 600.
        val r = SafeToSpend.compute(3_000_000L, 2_748_000L, 36_000L, day28)
        assertEquals(SafeToSpend.Status.ON_TRACK, r.status)
        assertEquals(96_000L, r.allowanceToday)
        assertEquals(60_000L, r.leftToday)
        assertEquals(252_000L, r.monthLeft)
        assertEquals(3, r.daysLeft)
        assertEquals(0.625f, r.fractionLeft, 0.0001f)
    }

    @Test
    fun dailyAmountsAreWholeShillingsRoundedDown() {
        // Budget 9,000; 8,771 spent in the month, 180 of it today. At the start of today 409 was left over
        // 3 days = 136.33 a day, shown as 136. Over today by 44, and 229 left over the last 2 days = 114.50,
        // shown as 114 a day from tomorrow.
        val r = SafeToSpend.compute(900_000L, 877_100L, 18_000L, day28)
        assertEquals(SafeToSpend.Status.OVER_TODAY, r.status)
        assertEquals(13_600L, r.allowanceToday)
        assertEquals(-4_400L, r.leftToday)
        assertEquals(22_900L, r.monthLeft)
        assertEquals(11_400L, r.perDayAfterToday)
    }

    @Test
    fun theAllowanceDoesNotShrinkAsTheDayGoesOn() {
        val early = SafeToSpend.compute(3_000_000L, 2_712_000L, 0L, day28)
        val late = SafeToSpend.compute(3_000_000L, 2_748_000L, 36_000L, day28)
        assertEquals(early.allowanceToday, late.allowanceToday)
        assertEquals(early.allowanceToday - 36_000L, late.leftToday)
    }

    @Test
    fun goingPastTodaysShareIsOverTodayWhileTheMonthIsStillInBudget() {
        // 100,000 spent today against a 96,000 allowance.
        val r = SafeToSpend.compute(3_000_000L, 2_712_000L + 100_000L, 100_000L, day28)
        assertEquals(SafeToSpend.Status.OVER_TODAY, r.status)
        assertEquals(-4_000L, r.leftToday)
        assertEquals(0f, r.fractionLeft, 0f)
        assertTrue(r.monthLeft > 0L)
        // What is left of the month (188,000) spread over the two days after today.
        assertEquals(94_000L, r.perDayAfterToday)
    }

    @Test
    fun overTheMonthBudgetIsReportedAsSuch() {
        val r = SafeToSpend.compute(3_000_000L, 3_100_000L, 50_000L, day28)
        assertEquals(SafeToSpend.Status.OVER_MONTH, r.status)
        assertEquals(-100_000L, r.monthLeft)
        assertEquals(0L, r.perDayAfterToday)
    }

    @Test
    fun noBudgetMeansNothingToMeasure() {
        val r = SafeToSpend.compute(0L, 500_000L, 10_000L, day28)
        assertEquals(SafeToSpend.Status.NO_BUDGET, r.status)
        assertEquals(0f, r.fractionLeft, 0f)
    }

    @Test
    fun lastDayOfTheMonthGetsTheWholeRemainder() {
        val r = SafeToSpend.compute(3_000_000L, 2_880_000L, 0L, LocalDate.of(2026, 11, 30))
        assertEquals(1, r.daysLeft)
        assertEquals(120_000L, r.allowanceToday)
        assertEquals(SafeToSpend.Status.ON_TRACK, r.status)
        assertEquals(0L, r.perDayAfterToday)
    }

    @Test
    fun firstDayOfTheMonthSplitsTheWholeBudget() {
        val r = SafeToSpend.compute(3_000_000L, 0L, 0L, LocalDate.of(2026, 11, 1))
        assertEquals(30, r.daysLeft)
        assertEquals(100_000L, r.allowanceToday)
    }

    @Test
    fun aBudgetUsedUpBeforeTodayLeavesNoAllowance() {
        // 30,000 already gone before today; nothing spent today: exactly on the line, no allowance.
        val r = SafeToSpend.compute(3_000_000L, 3_000_000L, 0L, day28)
        assertEquals(0L, r.allowanceToday)
        assertEquals(0L, r.leftToday)
        assertEquals(SafeToSpend.Status.ON_TRACK, r.status)
        assertEquals(0f, r.fractionLeft, 0f)
    }

    @Test
    fun aRefundTodayRaisesWhatIsLeft() {
        val r = SafeToSpend.compute(3_000_000L, 2_712_000L - 10_000L, -10_000L, day28)
        assertEquals(106_000L, r.leftToday)
    }

    @Test
    fun leapDayCountsInFebruary() {
        val r = SafeToSpend.compute(2_900_000L, 0L, 0L, LocalDate.of(2028, 2, 1))
        assertEquals(29, r.daysLeft)
        assertEquals(100_000L, r.allowanceToday)
    }
}

class WordsTest {
    @Test
    fun theBiggestReasonGetsTheBiggestSizeAndSmallOnesStayReadable() {
        assertEquals(Words.MAX_SP, Words.sizeSp(790_000L, 790_000L), 0.001f)
        // A quarter of the biggest: square root is a half, so halfway between the two sizes.
        assertEquals((Words.MIN_SP + Words.MAX_SP) / 2f, Words.sizeSp(197_500L, 790_000L), 0.001f)
        assertTrue(Words.sizeSp(100L, 790_000L) >= Words.MIN_SP)
        assertEquals(Words.MIN_SP, Words.sizeSp(0L, 790_000L), 0f)
        assertEquals(Words.MIN_SP, Words.sizeSp(500L, 0L), 0f)
    }

    @Test
    fun sizesNeverLeaveTheirRange() {
        // A group member bigger than the stated biggest is clamped rather than overflowing the card.
        assertEquals(Words.MAX_SP, Words.sizeSp(2_000_000L, 1_000_000L), 0.001f)
    }

    @Test
    fun compactAmountsRoundDownToShillings() {
        assertEquals("430", Words.compact(43_000L))
        assertEquals("999", Words.compact(99_999L))
        assertEquals("1k", Words.compact(100_000L))
        assertEquals("7.9k", Words.compact(790_000L))
        assertEquals("8k", Words.compact(800_000L))
        assertEquals("9.9k", Words.compact(999_999L))
        assertEquals("10k", Words.compact(1_000_000L))
        assertEquals("27k", Words.compact(2_748_000L))
        assertEquals("999k", Words.compact(99_999_999L))
        assertEquals("1M", Words.compact(100_000_000L))
        assertEquals("1.2M", Words.compact(120_000_000L))
        assertEquals("0", Words.compact(0L))
        assertEquals("-1.5k", Words.compact(-150_000L))
    }

    @Test
    fun displayCapitalisesTheFirstLetterOnly() {
        assertEquals("Lunch", Words.display("lunch"))
        assertEquals("Matatu to work", Words.display("  matatu to work "))
        assertEquals("KPLC tokens", Words.display("KPLC tokens"))
        assertEquals("", Words.display("   "))
    }
}

class ReasonStatsTest {
    @Test
    fun byReasonGroupsCaseInsensitivelyAndSkipsPaymentsWithNoReason() {
        val rows = listOf(
            ReasonRow(amountCents = 10_000L, reason = "Lunch"),
            ReasonRow(amountCents = 20_000L, feeCents = 500L, reason = "lunch "),
            ReasonRow(amountCents = 5_000L, reason = "Airtime"),
            ReasonRow(amountCents = 99_000L, reason = ""),
            ReasonRow(amountCents = 7_000L, reason = "Not counted", counted = false)
        )
        val out = Stats.byReason(rows)
        assertEquals(listOf("Lunch", "Airtime"), out.map { it.first })
        assertEquals(30_500L, out[0].second)
        assertEquals(2, out[0].third)
        assertEquals(5_000L, out[1].second)
    }

    @Test
    fun aRefundWithAReasonCanCancelItsGroupOut() {
        val rows = listOf(
            ReasonRow(amountCents = 10_000L, reason = "Netflix"),
            ReasonRow(amountCents = 10_000L, kind = "REVERSAL", direction = 1, reason = "Netflix")
        )
        assertTrue(Stats.byReason(rows).isEmpty())
    }

    @Test
    fun unexplainedAddsUpOnlyPaymentsStillWaitingForAReason() {
        val rows = listOf(
            ReasonRow(amountCents = 18_000L),
            ReasonRow(amountCents = 3_000L, feeCents = 700L),
            ReasonRow(amountCents = 50_000L, reason = "Rent"),
            ReasonRow(amountCents = 40_000L, counted = false),
            ReasonRow(amountCents = 9_000L, kind = "RECEIVED", direction = 1)
        )
        assertEquals(21_700L, Stats.unexplained(rows))
    }
}
