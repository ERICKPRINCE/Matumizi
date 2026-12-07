package app.matumizi.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

private data class Row(
    override val time: Long,
    override val amountCents: Long = 100L,
    override val kind: String = "TILL",
    override val direction: Int = -1,
    override val feeCents: Long = 0L,
    override val counterparty: String = "Someone",
    override val category: String = "",
    override val reason: String = "",
    override val counted: Boolean = true
) : Spendable

class RulesTest {
    private val zone: ZoneId = ZoneId.of("Africa/Nairobi")
    private fun at(day: Int, hour: Int): Long =
        LocalDateTime.of(2026, 11, day, hour, 0).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun sendersMatchLooselyAndAnEmptyListMeansEveryone() {
        assertEquals(true, Senders.allowed("MPESA, M-PESA", "MPESA"))
        assertEquals(true, Senders.allowed("MPESA", "M-PESA"))
        assertEquals(true, Senders.allowed("mpesa", "Mpesa"))
        assertEquals(true, Senders.allowed(Senders.DEFAULT, "M-PESA"))
        assertEquals(false, Senders.allowed("MPESA", "+254712345678"))
        assertEquals(false, Senders.allowed("MPESA", ""))
        assertEquals(true, Senders.allowed("", "anyone"))
        assertEquals(true, Senders.allowed(" , ; ", "anyone"))
    }

    @Test
    fun reasonsAreTidied() {
        assertEquals("Lunch at campus", Reasons.clean("  Lunch   at\ncampus "))
        assertEquals("", Reasons.clean("   "))
        assertEquals(Reasons.MAX_LENGTH, Reasons.clean("x".repeat(200)).length)
    }

    @Test
    fun onlyPaymentsOutAreAskedAbout() {
        assertEquals(true, AskPolicy.shouldAsk(Kind.TILL, counted = true, askIncoming = false))
        assertEquals(true, AskPolicy.shouldAsk(Kind.SENT, counted = true, askIncoming = false))
        // The person switched counting off for this payment.
        assertEquals(false, AskPolicy.shouldAsk(Kind.TILL, counted = false, askIncoming = false))
        assertEquals(false, AskPolicy.shouldAsk(Kind.FULIZA_REPAY, counted = false, askIncoming = true))
        assertEquals(false, AskPolicy.shouldAsk(Kind.TRANSFER, counted = false, askIncoming = true))
        assertEquals(false, AskPolicy.shouldAsk(Kind.RECEIVED, counted = false, askIncoming = false))
        assertEquals(true, AskPolicy.shouldAsk(Kind.RECEIVED, counted = false, askIncoming = true))
        assertEquals(false, AskPolicy.shouldAsk(Kind.REVERSAL, counted = true, askIncoming = true))
        assertEquals(true, AskPolicy.shouldAsk(Kind.TRANSFER, counted = false, askIncoming = false, force = true))
    }

    @Test
    fun needsReasonMeansACountedPaymentOutWithNoReason() {
        assertEquals(true, Stats.needsReason(Row(at(20, 9))))
        assertEquals(true, Stats.needsReason(Row(at(20, 9), reason = "   ")))
        assertEquals(false, Stats.needsReason(Row(at(20, 9), reason = "Lunch")))
        assertEquals(false, Stats.needsReason(Row(at(20, 9), counted = false)))
        assertEquals(false, Stats.needsReason(Row(at(20, 9), direction = 1, kind = "RECEIVED")))
    }

    @Test
    fun groupsByDayNewestFirstAndKeepsTheOrderInsideADay() {
        val a = Row(at(20, 9))
        val b = Row(at(22, 8))
        val c = Row(at(22, 20))
        val d = Row(at(21, 12))
        val groups = Stats.groupByDay(listOf(c, b, d, a), zone)
        assertEquals(
            listOf(LocalDate.of(2026, 11, 22), LocalDate.of(2026, 11, 21), LocalDate.of(2026, 11, 20)),
            groups.map { it.first }
        )
        assertEquals(listOf(c, b), groups[0].second)
    }

    @Test
    fun rangeIncludesTheStartAndExcludesTheEnd() {
        val rows = listOf(Row(at(20, 0)), Row(at(21, 0)), Row(at(22, 0)))
        val picked = Stats.inRange(rows, at(21, 0), at(22, 0))
        assertEquals(listOf(rows[1]), picked)
    }
}
