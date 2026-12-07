package app.matumizi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class CatchUpTest {
    private val day = 24L * 60 * 60 * 1000
    private val now = 1_800_000_000_000L

    @Test
    fun hasNothingToCatchUpFromBeforeTheFirstSavedPayment() {
        assertNull(CatchUp.since(null, now))
    }

    @Test
    fun startsADayBeforeTheNewestPaymentFromATextAsASafetyMargin() {
        assertEquals(now - 3 * day - CatchUp.OVERLAP_MS, CatchUp.since(now - 3 * day, now))
    }

    @Test
    fun neverLooksBackFurtherThanTheLimit() {
        assertEquals(now - CatchUp.LOOKBACK_LIMIT_MS, CatchUp.since(now - 200 * day, now))
    }

    @Test
    fun neverStartsInTheFuture() {
        assertEquals(now, CatchUp.since(now + 5 * day, now))
    }

    @Test
    fun doesNotScanAgainWithinTheMinimumGap() {
        assertFalse(CatchUp.due(now - 1_000L, now))
        assertFalse(CatchUp.due(now - CatchUp.MIN_GAP_MS + 1, now))
        assertTrue(CatchUp.due(now - CatchUp.MIN_GAP_MS, now))
        assertTrue(CatchUp.due(0L, now))
    }

    @Test
    fun scansAgainIfThePhonesClockWasMovedBack() {
        assertTrue(CatchUp.due(now + day, now))
    }

    @Test
    fun theQuietScanOnlyTalksWhenItFoundSomething() {
        assertNull(CatchUp.openMessage(0))
        assertNull(CatchUp.openMessage(-1))
        assertEquals("Caught up on 1 missed payment.", CatchUp.openMessage(1))
        assertEquals("Caught up on 3 missed payments.", CatchUp.openMessage(3))
    }

    @Test
    fun aPullAlwaysAnswers() {
        assertEquals("Nothing new. You are all caught up.", CatchUp.pullMessage(0))
        assertEquals("Caught up on 1 missed payment.", CatchUp.pullMessage(1))
        assertEquals("Caught up on 2 missed payments.", CatchUp.pullMessage(2))
    }

    @Test
    fun aPullThatCannotLookNeverClaimsToBeCaughtUp() {
        // With no payment saved from a text there is nothing to catch up from, and a slow inbox proves nothing.
        assertTrue(CatchUp.NOTHING_SAVED_MESSAGE.contains("Import"))
        assertFalse(CatchUp.NOTHING_SAVED_MESSAGE.contains("caught up", ignoreCase = true))
        assertFalse(CatchUp.TOO_SLOW_MESSAGE.contains("caught up", ignoreCase = true))
    }
}

class BackupNudgeTest {
    private val day = 24L * 60 * 60 * 1000
    private val now = 1_800_000_000_000L

    @Test
    fun waitsUntilThereAreReasonsWorthLosing() {
        assertFalse(BackupNudge.due(BackupNudge.MIN_REASONS - 1, 0L, 0L, now))
        assertTrue(BackupNudge.due(BackupNudge.MIN_REASONS, 0L, 0L, now))
    }

    @Test
    fun suggestsABackupWhenThereIsNoneOrItIsOld() {
        assertTrue(BackupNudge.due(50, 0L, 0L, now))
        assertTrue(BackupNudge.due(50, now - 31 * day, 0L, now))
        assertFalse(BackupNudge.due(50, now - 29 * day, 0L, now))
        assertFalse(BackupNudge.due(50, now - 1_000L, 0L, now))
    }

    @Test
    fun notNowHidesItUntilTheSnoozeEnds() {
        assertFalse(BackupNudge.due(50, 0L, now + 3 * day, now))
        assertTrue(BackupNudge.due(50, 0L, now - 1L, now))
    }
}

private data class LeftTodayRow(
    override val time: Long,
    override val amountCents: Long,
    override val kind: String = "TILL",
    override val direction: Int = -1,
    override val feeCents: Long = 0L,
    override val counterparty: String = "Someone",
    override val category: String = "",
    override val reason: String = "",
    override val counted: Boolean = true
) : Spendable

class LeftTodayTest {
    private val zone = ZoneId.of("Africa/Nairobi")

    private fun at(day: Int, hour: Int): Long =
        ZonedDateTime.of(2026, 11, day, hour, 0, 0, 0, zone).toInstant().toEpochMilli()

    private val now = at(28, 14)

    @Test
    fun saysHowMuchIsLeftToday() {
        // Budget 9,000. 5,000 spent earlier in the month and 10 today. 4,000 was left at the start of today,
        // over 3 days = 1,333.33, shown as 1,333; 10 spent leaves 1,323.
        val rows = listOf(LeftTodayRow(at(10, 9), 500_000L), LeftTodayRow(at(28, 8), 1_000L))
        assertEquals("Ksh 1,323 left today", LeftToday.line(900_000L, rows, now, zone))
    }

    @Test
    fun saysHowFarOverTodaysShareYouAre() {
        // The numbers from the phone: 8,591 spent before today, 180 today, budget 9,000.
        val rows = listOf(LeftTodayRow(at(10, 9), 859_100L), LeftTodayRow(at(28, 8), 18_000L))
        assertEquals("Ksh 44 over today's share", LeftToday.line(900_000L, rows, now, zone))
    }

    @Test
    fun saysWhenTheWholeMonthIsOver() {
        val rows = listOf(LeftTodayRow(at(10, 9), 150_000L))
        assertEquals("Ksh 500 over this month's budget", LeftToday.line(100_000L, rows, now, zone))
    }

    @Test
    fun saysNothingWithoutABudget() {
        assertNull(LeftToday.line(0L, listOf(LeftTodayRow(at(28, 8), 1_000L)), now, zone))
    }

    @Test
    fun paymentsThatDoNotCountAreLeftOut() {
        val rows = listOf(
            LeftTodayRow(at(28, 8), 1_000L),
            LeftTodayRow(at(28, 9), 500_000L, counted = false),
            LeftTodayRow(at(28, 10), 70_000L, kind = "RECEIVED", direction = 1)
        )
        // Only the 10 spent today counts: 9,000 over 3 days = 3,000, minus 10.
        assertEquals("Ksh 2,990 left today", LeftToday.line(900_000L, rows, now, zone))
    }

    @Test
    fun theSlimBarSaysTheSameAsThePopUpWhenThereIsABudget() {
        val today = LocalDate.of(2026, 11, 28)
        // The same numbers as the tests above, worked out straight from the budget.
        val onTrack = SafeToSpend.compute(900_000L, 501_000L, 1_000L, today)
        assertEquals("Ksh 1,323 left today", LeftToday.pinned(onTrack, 1_000L))
        val overToday = SafeToSpend.compute(900_000L, 877_100L, 18_000L, today)
        assertEquals("Ksh 44 over today's share", LeftToday.pinned(overToday, 18_000L))
        val overMonth = SafeToSpend.compute(100_000L, 150_000L, 0L, today)
        assertEquals("Ksh 500 over this month's budget", LeftToday.pinned(overMonth, 0L))
    }

    @Test
    fun theSlimBarReportsWhatWasSpentWhenThereIsNoBudget() {
        val none = SafeToSpend.compute(0L, 0L, 123_450L, LocalDate.of(2026, 11, 28))
        // Spent money rounds up, as on the ring.
        assertEquals("Ksh 1,235 spent today", LeftToday.pinned(none, 123_450L))
        assertEquals("Ksh 0 spent today", LeftToday.pinned(none, 0L))
    }

    @Test
    fun roundsAmountsStillToSpendDownAndAmountsOverspentUp() {
        assertEquals(13_600L, Money.whole(13_633L))
        assertEquals(13_700L, Money.whole(13_633L, roundUp = true))
        assertEquals(13_600L, Money.whole(13_600L, roundUp = true))
        assertEquals(0L, Money.whole(-50L))
    }
}
