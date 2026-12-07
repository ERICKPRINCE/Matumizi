package app.matumizi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

private data class T(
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

class MoneyTest {
    @Test
    fun formatsAmounts() {
        assertEquals("Ksh 1,000", Money.format(100000))
        assertEquals("Ksh 1,234.50", Money.format(123450))
        assertEquals("Ksh 0.05", Money.format(5))
        assertEquals("Ksh 1", Money.format(100))
        assertEquals("-Ksh 5", Money.format(-500))
        assertEquals("Ksh 1,234,567", Money.format(123456700))
    }

    @Test
    fun parsesTypedAmounts() {
        assertEquals(120050L, Money.parseCents("1,200.50"))
        assertEquals(12000L, Money.parseCents("Ksh 120"))
        assertEquals(12000L, Money.parseCents(" 120 "))
        assertEquals(50L, Money.parseCents("0.5"))
        assertNull(Money.parseCents("abc"))
        assertNull(Money.parseCents(""))
        assertNull(Money.parseCents("12.345"))
        assertNull(Money.parseCents("-5"))
    }

    @Test
    fun csvEscapingAndFormulaGuard() {
        assertEquals("plain", Csv.escape("plain"))
        assertEquals("\"a,b\"", Csv.escape("a,b"))
        assertEquals("\"he said \"\"hi\"\"\"", Csv.escape("he said \"hi\""))
        assertEquals("'=1+1", Csv.safe("=1+1"))
        assertEquals("-5", Csv.safe("-5"))
        assertEquals("'-x", Csv.safe("-x"))
        assertEquals("a,\"b,c\"", Csv.line(listOf("a", "b,c")))
    }

    @Test
    fun notificationTitles() {
        assertEquals("Paid Ksh 120 to Rose Example", Describe.title(Kind.TILL, 12000, "Rose Example"))
        assertEquals("Airtime Ksh 20", Describe.title(Kind.AIRTIME, 2000, "Airtime"))
        assertEquals("Received Ksh 200 from Mary Example", Describe.title(Kind.RECEIVED, 20000, "Mary Example"))
        assertEquals("Paid Ksh 5", Describe.title(Kind.OTHER_OUT, 500, ""))
    }

    @Test
    fun plainNumbersForTextBoxes() {
        assertEquals("10000", Money.plain(1000000))
        assertEquals("1234.50", Money.plain(123450))
        assertEquals("0.05", Money.plain(5))
        assertEquals("0", Money.plain(0))
        // A negative amount must not come out as "-1.-50".
        assertEquals("-1.50", Money.plain(-150))
        assertEquals("-0.05", Money.plain(-5))
        assertEquals(12345L, Money.parseCents(Money.plain(12345)))
    }

    @Test
    fun shareOfSpendingNeverShowsAMisleadingZero() {
        assertEquals("50% of spending", Describe.share(5000, 10000))
        assertEquals("100% of spending", Describe.share(10000, 10000))
        assertEquals("<1% of spending", Describe.share(10, 100000))
        assertEquals("<1% of spending", Describe.share(499, 100000))
        assertEquals("1% of spending", Describe.share(500, 100000))
        assertEquals("0% of spending", Describe.share(0, 100000))
        assertEquals("0% of spending", Describe.share(100, 0))
    }
}

class CategorizerTest {
    @Test
    fun readsTheReason() {
        assertEquals("Food", Categorizer.fromText("lunch at campus"))
        assertEquals("Food", Categorizer.fromText("Team lunches"))
        assertEquals("Transport", Categorizer.fromText("Matatu fare home"))
        assertEquals("Phone & loans", Categorizer.fromText("M-KOPA daily"))
        assertEquals("School", Categorizer.fromText("tuition fees"))
        assertEquals("School", Categorizer.fromText("printing notes"))
        assertEquals("Airtime & data", Categorizer.fromText("bundles"))
        assertEquals("Bills", Categorizer.fromText("Netflix"))
        assertEquals("Savings", Categorizer.fromText("saving for laptop"))
    }

    @Test
    fun wholeWordsOnly() {
        assertNull(Categorizer.fromText("teacher"))
        assertNull(Categorizer.fromText("blab"))
        assertNull(Categorizer.fromText(""))
    }

    @Test
    fun payeeNamesSeenInRealMessages() {
        // Matatu tills are named after the vehicle's number plate.
        assertEquals("Transport", Categorizer.fromText("Raj KDW 924T"))
        assertEquals("Transport", Categorizer.fromText("MCA KDV 517F"))
        assertEquals("Transport", Categorizer.fromText("Nicco Movers- Kdn 024V"))
        assertEquals("Transport", Categorizer.fromText("Super Metro"))
        assertEquals("Transport", Categorizer.fromText("Githima Filling Station"))
        assertEquals("Food", Categorizer.fromText("Breeze Hotel"))
        assertEquals("Phone & loans", Categorizer.fromText("Watu Credit Paybill"))
        assertEquals("Bills", Categorizer.fromText("E-Citizen"))
        assertNull(Categorizer.fromText("Kenya 123 Traders"))
    }

    @Test
    fun resolvePrefersTheChosenCategory() {
        assertEquals("Health", Categorizer.resolve("Health", "lunch", "Naivas", Kind.TILL))
    }

    @Test
    fun resolveFallsBackToReasonThenPayeeThenKind() {
        assertEquals("Food", Categorizer.resolve("", "lunch", "Anyone", Kind.TILL))
        assertEquals("Food", Categorizer.resolve("", "", "Naivas Prestige", Kind.TILL))
        assertEquals("Phone & loans", Categorizer.resolve("", "", "M-KOPA Kenya Ltd", Kind.PAYBILL))
        assertEquals("Airtime & data", Categorizer.resolve("", "", "Airtel Money", Kind.PAYBILL))
        assertEquals("Savings", Categorizer.resolve("", "", "Equity Paybill Account", Kind.PAYBILL))
        assertEquals("People", Categorizer.resolve("", "", "John Doe", Kind.SENT))
        assertEquals("Airtime & data", Categorizer.resolve("", "", "Airtime", Kind.AIRTIME))
        assertEquals("Cash", Categorizer.resolve("", "", "Agent", Kind.WITHDRAW))
        assertEquals("Other", Categorizer.resolve("", "", "Rose Example", Kind.TILL))
    }

    @Test
    fun personNamesAreNotMatchedAgainstKeywords() {
        // A person called "Shop" or "Bus" should not turn a transfer into shopping or transport.
        assertEquals("People", Categorizer.resolve("", "", "Bus Mwangi", Kind.SENT))
    }
}

class StatsTest {
    private val zone: ZoneId = ZoneId.of("Africa/Nairobi")
    private fun at(y: Int, mo: Int, d: Int, h: Int = 12): Long =
        LocalDateTime.of(y, mo, d, h, 0).atZone(zone).toInstant().toEpochMilli()

    private val now = at(2026, 11, 22, 14)

    @Test
    fun totalsCountFeesRefundsAndSkipUncountedRows() {
        val list = listOf(
            T(at(2026, 11, 20), 100000),
            T(at(2026, 11, 20), 50000, feeCents = 700),
            T(at(2026, 11, 20), 23464, kind = "FULIZA_REPAY", counted = false),
            T(at(2026, 11, 21), 20000, kind = "RECEIVED", direction = 1, counted = false),
            T(at(2026, 11, 21), 8280, kind = "REVERSAL", direction = 1)
        )
        assertEquals(100000L + 50700L - 8280L, Stats.total(list))
        assertEquals(20000L, Stats.totalIn(list))
    }

    @Test
    fun userCanSwitchCountingOff() {
        assertEquals(0L, Stats.spentCents(T(at(2026, 11, 20), 5000, counted = false)))
    }

    @Test
    fun categoriesAreRankedAndExcludeZeroRows() {
        val list = listOf(
            T(at(2026, 11, 20), 30000, reason = "lunch"),
            T(at(2026, 11, 20), 20000, reason = "Lunch again"),
            T(at(2026, 11, 20), 60000, counterparty = "M-KOPA Kenya Ltd", kind = "PAYBILL"),
            T(at(2026, 11, 20), 9999, kind = "TRANSFER", counted = false)
        )
        val cats = Stats.byCategory(list)
        assertEquals(listOf("Phone & loans" to 60000L, "Food" to 50000L), cats)
    }

    @Test
    fun labelsGroupByReasonOtherwisePayeeIgnoringCase() {
        val list = listOf(
            T(at(2026, 11, 20), 10000, reason = "Lunch"),
            T(at(2026, 11, 21), 15000, reason = "lunch"),
            T(at(2026, 11, 21), 40000, counterparty = "Naivas")
        )
        val labels = Stats.byLabel(list)
        assertEquals(Triple("Naivas", 40000L, 1), labels[0])
        assertEquals(Triple("Lunch", 25000L, 2), labels[1])
    }

    @Test
    fun lastDaysFillsEmptyDays() {
        val list = listOf(T(at(2026, 11, 22), 1000), T(at(2026, 11, 20), 2500), T(at(2026, 11, 20), 500))
        val days = Stats.lastDays(list, 3, now, zone)
        assertEquals(
            listOf(
                LocalDate.of(2026, 11, 20) to 3000L,
                LocalDate.of(2026, 11, 21) to 0L,
                LocalDate.of(2026, 11, 22) to 1000L
            ),
            days
        )
    }

    @Test
    fun periodRanges() {
        val (todayFrom, todayTo) = Stats.rangeMillis(Period.TODAY, now, zone)
        assertEquals(at(2026, 11, 22, 0), todayFrom)
        assertEquals(at(2026, 11, 23, 0), todayTo)
        assertEquals(at(2026, 11, 16, 0), Stats.rangeMillis(Period.WEEK, now, zone).first)
        assertEquals(at(2026, 11, 1, 0), Stats.rangeMillis(Period.MONTH, now, zone).first)
        assertEquals(Long.MIN_VALUE, Stats.rangeMillis(Period.ALL, now, zone).first)
    }

    @Test
    fun dayCounts() {
        assertEquals(1, Stats.dayCount(Period.TODAY, now, zone, null))
        assertEquals(7, Stats.dayCount(Period.WEEK, now, zone, null))
        assertEquals(22, Stats.dayCount(Period.MONTH, now, zone, null))
        assertEquals(15, Stats.dayCount(Period.ALL, now, zone, at(2026, 11, 8)))
        assertEquals(1, Stats.dayCount(Period.ALL, now, zone, null))
    }

    @Test
    fun matatuTillsAreOneLabelNotOnePerVehicle() {
        val list = listOf(
            T(at(2026, 11, 20), 5000, counterparty = "Nicco Movers - Kdv 119X"),
            T(at(2026, 11, 20), 3000, counterparty = "Nicco Movers- Kdn 024V"),
            T(at(2026, 11, 21), 4000, counterparty = "NICCO MOVERS-KDP 106U"),
            T(at(2026, 11, 21), 2000, counterparty = "Naivas")
        )
        assertEquals(
            listOf(Triple("Nicco Movers", 12000L, 3), Triple("Naivas", 2000L, 1)),
            Stats.byLabel(list)
        )
    }

    @Test
    fun aReasonStillBeatsThePayeeAsTheLabel() {
        val list = listOf(
            T(at(2026, 11, 20), 5000, counterparty = "Nicco Movers - Kdv 119X", reason = "Fare home"),
            T(at(2026, 11, 21), 3000, counterparty = "Raj KDW 924T", reason = "fare home")
        )
        assertEquals(listOf(Triple("Fare home", 8000L, 2)), Stats.byLabel(list))
    }
}

class MemoryTest {
    @Test
    fun payeeKeyIgnoresCaseAndPunctuation() {
        assertEquals("mkopakenyaltd", Payee.key("M-KOPA Kenya Ltd"))
        assertEquals(Payee.key("rose example"), Payee.key("ROSE  Example."))
    }

    @Test
    fun autoFillNeedsTheSameReasonTwiceInARow() {
        assertEquals(1, AutoFill.nextStreak(null, 0, "Phone installment"))
        assertEquals(2, AutoFill.nextStreak("Phone installment", 1, " phone installment "))
        assertEquals(1, AutoFill.nextStreak("Phone installment", 2, "Lunch"))
        assertEquals(false, AutoFill.shouldFill(1, "Lunch"))
        assertEquals(true, AutoFill.shouldFill(2, "Lunch"))
        assertEquals(false, AutoFill.shouldFill(5, ""))
    }

    @Test
    fun suggestionsPreferThePayeesOwnReasons() {
        assertEquals(listOf("Lunch", "Snacks"), Suggestions.pick(listOf("Lunch", "Snacks"), listOf("Fare"), 2))
        assertEquals(listOf("Lunch", "Fare"), Suggestions.pick(listOf("Lunch"), listOf("lunch", "Fare"), 2))
        assertEquals(listOf("Food", "Transport"), Suggestions.pick(emptyList(), emptyList(), 2))
        assertEquals(listOf("Rent"), Suggestions.pick(listOf("Rent"), emptyList(), 1))
    }

    @Test
    fun payeeGroupDropsTheNumberPlateAndNothingElse() {
        assertEquals("Nicco Movers", Payee.group("Nicco Movers - Kdv 119X"))
        assertEquals("NICCO MOVERS", Payee.group("NICCO MOVERS-KDP 106U"))
        assertEquals("Nicco Movers", Payee.group("Nicco Movers- Kdn 024V"))
        assertEquals("Raj Safaris Ltd", Payee.group("Raj Safaris Ltd KDK 125R"))
        assertEquals("Raj", Payee.group("Raj KDW 924T"))
        assertEquals("Nicco Movers", Payee.group("  Nicco Movers kdv119x "))
        // A till that is only a plate keeps it, and ordinary names are left alone.
        assertEquals("KDV 119X", Payee.group("KDV 119X"))
        assertEquals("Naivas Prestige", Payee.group("Naivas Prestige"))
        assertEquals("Kenya 123 Traders", Payee.group("Kenya 123 Traders"))
        assertEquals("Equity Paybill Account", Payee.group("Equity Paybill Account"))
        assertEquals("", Payee.group(""))
    }

    @Test
    fun everyVehicleOfASaccoSharesOnePayeeKey() {
        assertEquals(Payee.key("Nicco Movers - Kdv 119X"), Payee.key("NICCO MOVERS-KDP 106U"))
        assertEquals("niccomovers", Payee.key("Nicco Movers- Kdn 024V"))
        assertEquals("kdv119x", Payee.key("KDV 119X"))
        assertEquals("mkopakenyaltd", Payee.key("M-KOPA Kenya Ltd"))
    }
}

class SearchTest {
    private val fields = listOf("Naivas Prestige", "weekly shopping", "Food", "TL1N6BO7K9", "Ksh 1,250", "1250")

    @Test
    fun aBlankSearchMatchesEverything() {
        assertTrue(Search.matches("", fields))
        assertTrue(Search.matches("   ", fields))
        assertTrue(Search.matches("", emptyList()))
    }

    @Test
    fun caseDoesNotMatter() {
        assertTrue(Search.matches("NAIVAS", fields))
        assertTrue(Search.matches("food", fields))
    }

    @Test
    fun everyWordMustBeFoundButInAnyOrder() {
        assertTrue(Search.matches("shopping naivas", fields))
        assertTrue(Search.matches("  naivas   food ", fields))
        assertFalse(Search.matches("naivas kfc", fields))
        assertFalse(Search.matches("kfc", fields))
    }

    @Test
    fun findsReceiptCodesAndAmounts() {
        assertTrue(Search.matches("tl1n6bo7k9", fields))
        assertTrue(Search.matches("1,250", fields))
        assertTrue(Search.matches("1250", fields))
        assertFalse(Search.matches("999", fields))
    }
}
