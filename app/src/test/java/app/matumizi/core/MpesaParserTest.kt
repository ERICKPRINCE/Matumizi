package app.matumizi.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

class MpesaParserTest {
    private fun eat(y: Int, mo: Int, d: Int, h: Int, mi: Int): Long =
        LocalDateTime.of(y, mo, d, h, mi).atZone(MpesaParser.ZONE).toInstant().toEpochMilli()

    private fun parse(body: String) = MpesaParser.parse(body)

    @Test
    fun sendMoneyToAPerson() {
        val p = parse(
            "TKQ1ABC2DE Confirmed. Ksh500.00 sent to JOHN DOE 0712345678 on 26/11/24 at 3:15 PM. " +
                "New M-PESA balance is Ksh1,234.56. Transaction cost, Ksh7.00. " +
                "Amount you can transact within the day is 498,500.00. " +
                "Sign up for Lipa Na M-PESA Till online https://m-pesaforbusiness.co.ke"
        )!!
        assertEquals("TKQ1ABC2DE", p.receipt)
        assertEquals(Kind.SENT, p.kind)
        assertEquals(50000L, p.amountCents)
        assertEquals(700L, p.feeCents)
        assertEquals("John Doe", p.counterparty)
        assertEquals("0712345678", p.account)
        assertEquals(123456L, p.balanceCents)
        assertEquals(eat(2024, 11, 26, 15, 15), p.timeMillis)
    }

    @Test
    fun tillPayment() {
        val p = parse(
            "UKTTT1AB23 Confirmed. Ksh250.00 paid to NAIVAS PRESTIGE. on 21/11/26 at 7:11 PM.New M-PESA balance is " +
                "Ksh984.56. Transaction cost, Ksh0.00. Amount you can transact within the day is 499,750.00. " +
                "Save frequent Tills for quick payment on M-PESA app https://bit.ly/mpesalnk"
        )!!
        assertEquals(Kind.TILL, p.kind)
        assertEquals(25000L, p.amountCents)
        assertEquals(0L, p.feeCents)
        assertEquals("Naivas Prestige", p.counterparty)
        assertEquals(98456L, p.balanceCents)
        assertEquals(eat(2026, 11, 21, 19, 11), p.timeMillis)
    }

    @Test
    fun paybillKeepsMixedCaseNameAndAccount() {
        val p = parse(
            "UKTTT2CD34 Confirmed. Ksh100.00 sent to M-KOPA Kenya Ltd for account 10000001-2 on 18/11/26 at 7:10 PM " +
                "New M-PESA balance is Ksh245.36. Transaction cost, Ksh0.00. Amount you can transact within the day is 499,900.00."
        )!!
        assertEquals(Kind.PAYBILL, p.kind)
        assertEquals("M-KOPA Kenya Ltd", p.counterparty)
        assertEquals("10000001-2", p.account)
        assertEquals(10000L, p.amountCents)
    }

    @Test
    fun paybillToAnAirtelMoneyNumberIsStillAPaybill() {
        val p = parse(
            "UKTTT3EF45 Confirmed. Ksh10.00 sent to AIRTEL MONEY for account 254700000001 on 19/11/26 at 3:44 PM " +
                "New M-PESA balance is Ksh185.36. Transaction cost, Ksh0.00."
        )!!
        assertEquals(Kind.PAYBILL, p.kind)
        assertEquals("Airtel Money", p.counterparty)
        assertEquals("254700000001", p.account)
    }

    @Test
    fun receivedMoneyIgnoresTheBusinessAdvertAtTheEnd() {
        val p = parse(
            "UKTTT4GH56 Confirmed.You have received Ksh200.00 from MARY EXAMPLE 0700000002 on 15/11/26 at 10:35 AM  " +
                "New M-PESA balance is Ksh912.82.  Separate personal and business funds through Pochi la Biashara on *334#."
        )!!
        assertEquals(Kind.RECEIVED, p.kind)
        assertEquals(1, p.kind.direction)
        assertEquals(false, p.kind.counted)
        assertEquals(20000L, p.amountCents)
        assertEquals("Mary Example", p.counterparty)
        assertEquals(eat(2026, 11, 15, 10, 35), p.timeMillis)
    }

    @Test
    fun airtimeWithLowercaseConfirmed() {
        val p = parse(
            "UKTTT5IJ67 confirmed. You bought Ksh20.00 of airtime on 10/11/26 at 11:15 PM.New M-PESA balance is Ksh187.85. " +
                "Transaction cost, Ksh0.00. Amount you can transact within the day is 499,980.00."
        )!!
        assertEquals(Kind.AIRTIME, p.kind)
        assertEquals(2000L, p.amountCents)
        assertEquals("Airtime", p.counterparty)
        assertEquals(eat(2026, 11, 10, 23, 15), p.timeMillis)
    }

    @Test
    fun cashWithdrawalAtAnAgent() {
        val p = parse(
            "UKXNR1ABCD Confirmed. on 12/11/26 at 2:05 PM Withdraw Ksh2,000.00 from 285039 - New Dynamics Technology Ltd " +
                "New M-PESA balance is Ksh500.00. Transaction cost, Ksh29.00. Amount you can transact within the day is 497,000.00."
        )!!
        assertEquals(Kind.WITHDRAW, p.kind)
        assertEquals(200000L, p.amountCents)
        assertEquals(2900L, p.feeCents)
        assertEquals("New Dynamics Technology Ltd", p.counterparty)
        assertEquals(eat(2026, 11, 12, 14, 5), p.timeMillis)
    }

    @Test
    fun fulizaAnnouncementIsNotAPayment() {
        assertNull(
            parse(
                "UKTTT1AB23 Confirmed. Fuliza M-PESA amount is Ksh 100.00. Access Fee charged Ksh 1.00. " +
                    "Total Fuliza M-PESA outstanding amount is Ksh 101.00 due on 21/12/26. To check daily charges, Dial *234*0#"
            )
        )
    }

    @Test
    fun fulizaRepaymentIsNotCounted() {
        val p = parse(
            "UKTTT6KL78 Confirmed. Ksh234.64 from your M-PESA has been used to fully pay your outstanding Fuliza M-PESA. " +
                "Available Fuliza M-PESA limit is Ksh 1,500.00. M-PESA balance is Ksh365.36."
        )!!
        assertEquals(Kind.FULIZA_REPAY, p.kind)
        assertEquals(false, p.kind.counted)
        assertEquals(23464L, p.amountCents)
    }

    @Test
    fun paymentWithFulizaNoticeAppendedIsStillAPayment() {
        val p = parse(
            "UKTTT1AB23 Confirmed. Ksh100.00 sent to M-KOPA Kenya Ltd for account 10000001-2 on 21/11/26 at 7:11 PM " +
                "New M-PESA balance is Ksh0.00. Transaction cost, Ksh0.00. Amount you can transact within the day is 499,900.00. " +
                "Fuliza M-PESA amount is Ksh 100.00."
        )!!
        assertEquals(Kind.PAYBILL, p.kind)
        assertEquals(10000L, p.amountCents)
    }

    @Test
    fun transferBetweenYourOwnAccountsIsNotCounted() {
        val p = parse(
            "UKTTT7MN89 Confirmed. Ksh1,000.00 transferred from your Business Account to your M-PESA account on " +
                "8/11/26 at 12:23 PM. New M-PESA balance is Ksh1,098.85."
        )!!
        assertEquals(Kind.TRANSFER, p.kind)
        assertEquals(false, p.kind.counted)
        assertEquals(100000L, p.amountCents)
    }

    @Test
    fun reversalCountsAsMoneyBack() {
        val p = parse(
            "UKTTT8OP90 Confirmed. Reversal of transaction UKTTT9QR01 has been successfully reversed on 9/11/26 at 10:55 PM " +
                "and Ksh82.80 is credited to your account. New M-PESA balance is Ksh407.85."
        )!!
        assertEquals(Kind.REVERSAL, p.kind)
        assertEquals(true, p.kind.counted)
        assertEquals(8280L, p.amountCents)
    }

    @Test
    fun cardRefundFromGlobalPayTakesMoneyOffSpending() {
        val p = parse(
            "UKQQQ7RRR8 Confirmed.You have received Ksh82.80 from M-PESA GlobalPay 903470 on 9/11/26 at 10:55 PM " +
                "New M-PESA balance is Ksh407.85.  See all your balances now https://example.test/x."
        )!!
        assertEquals(Kind.REVERSAL, p.kind)
        assertEquals(true, p.kind.counted)
        assertEquals(8280L, p.amountCents)
        assertEquals(0L, p.feeCents)
        assertEquals(40785L, p.balanceCents)
        assertEquals(eat(2026, 11, 9, 22, 55), p.timeMillis)
    }

    @Test
    fun messageWithLineBreaksAndExtraSpaces() {
        val p = parse(
            "UKTTT0ST12   Confirmed.\nKsh40.00   sent to\nGRACE EXAMPLE 0700000003\non 20/11/26 at 8:17 AM.\n" +
                "New M-PESA balance is Ksh145.36.\nTransaction cost, Ksh0.00."
        )!!
        assertEquals(Kind.SENT, p.kind)
        assertEquals("Grace Example", p.counterparty)
        assertEquals(4000L, p.amountCents)
        assertEquals(eat(2026, 11, 20, 8, 17), p.timeMillis)
    }

    @Test
    fun unrecognisedWordingStillBecomesAPayment() {
        val p = parse("UKZZ9ABCDE Confirmed. Ksh75.00 charged for something on 8/11/26 at 1:00 PM.")!!
        assertEquals(Kind.OTHER_OUT, p.kind)
        assertEquals(7500L, p.amountCents)
        assertEquals(eat(2026, 11, 8, 13, 0), p.timeMillis)
    }

    @Test
    fun midnightAndNoonAreReadCorrectly() {
        val am = parse("UKAAA1BBB2 Confirmed. Ksh10.00 paid to SHOP. on 8/11/26 at 12:05 AM.New M-PESA balance is Ksh1.00.")!!
        val pm = parse("UKAAA1BBB3 Confirmed. Ksh10.00 paid to SHOP. on 8/11/26 at 12:30 PM.New M-PESA balance is Ksh1.00.")!!
        assertEquals(eat(2026, 11, 8, 0, 5), am.timeMillis)
        assertEquals(eat(2026, 11, 8, 12, 30), pm.timeMillis)
    }

    @Test
    fun fallbackTimeIsUsedWhenTheMessageHasNoDate() {
        val p = MpesaParser.parse("UKBBB2CCC3 Confirmed. Ksh15.00 paid to KIOSK.", 12345L)!!
        assertEquals(12345L, p.timeMillis)
    }

    @Test
    fun otherMessagesAreIgnored() {
        assertNull(parse("Dear customer, your M-PESA PIN has been changed."))
        assertNull(parse("Your M-PESA balance is Ksh1,234.56 as at 21/11/26 at 7:11 PM."))
        assertNull(parse("Transaction confirmed. Ksh50 sent."))
        assertNull(parse(""))
    }

    @Test
    fun receiptCodeIsRequired() {
        assertNotNull(parse("UKTTT1AB23 Confirmed. Ksh5.00 paid to X. on 1/1/26 at 1:00 PM."))
        assertNull(parse("Confirmed. Ksh5.00 paid to X. on 1/1/26 at 1:00 PM."))
        // Exactly 10 characters, no more and no fewer.
        assertNull(parse("UKTTT1AB2 Confirmed. Ksh5.00 paid to X. on 1/1/26 at 1:00 PM."))
        assertNull(parse("UKTTT1AB235 Confirmed. Ksh5.00 paid to X. on 1/1/26 at 1:00 PM."))
    }

    // ---- Wordings seen in a real year of messages (names, numbers and codes below are made up or public business codes) ----

    @Test
    fun receiptCodeCanBeAllLetters() {
        val p = parse(
            "UCMNRABCDE Confirmed. Ksh30.00 paid to EXAMPLE SHOP. on 28/3/26 at 7:11 PM.New M-PESA balance is Ksh100.00. " +
                "Transaction cost, Ksh0.00."
        )!!
        assertEquals("UCMNRABCDE", p.receipt)
        assertEquals(Kind.TILL, p.kind)
        assertEquals(3000L, p.amountCents)
    }

    @Test
    fun cashHandedToAnAgentIsMoneyIn() {
        val p = parse(
            "UKAAA1BBB2 Confirmed. On 4/12/25 at 1:31 PM Give Ksh500.00 cash to ACME SHOP Example Town " +
                "New M-PESA balance is Ksh539.05. You can now access M-PESA via *334#"
        )!!
        assertEquals(Kind.DEPOSIT, p.kind)
        assertEquals(false, p.kind.counted)
        assertEquals(1, p.kind.direction)
        assertEquals(50000L, p.amountCents)
        assertEquals(0L, p.feeCents)
        assertEquals(53905L, p.balanceCents)
        assertEquals(eat(2025, 12, 4, 13, 31), p.timeMillis)
    }

    @Test
    fun pochiMovesAreNotSpendingAndKeepTheMpesaBalance() {
        val toMpesa = parse(
            "UKBBB2CCC3 Confirmed, Ksh1,000.00 has been moved from your Pochi account to your M-PESA account on " +
                "20/9/26 at 8:34 PM.. New Pochi balance is Ksh27,500.00. New M-PESA balance is Ksh1,595.92. Transaction cost, Ksh0.00."
        )!!
        assertEquals(Kind.TRANSFER, toMpesa.kind)
        assertEquals(false, toMpesa.kind.counted)
        assertEquals(100000L, toMpesa.amountCents)
        assertEquals(159592L, toMpesa.balanceCents)
        assertEquals(eat(2026, 9, 20, 20, 34), toMpesa.timeMillis)

        val toPochi = parse(
            "UKCCC3DDD4 Confirmed, Ksh4,000.00 has been moved from your M-PESA account to your Pochi account on " +
                "6/11/26 at 7:46 PM.. New Pochi balance is Ksh4,000.00. New M-PESA balance is Ksh458.85. Transaction cost, Ksh0.00."
        )!!
        assertEquals(Kind.TRANSFER, toPochi.kind)
        assertEquals(45885L, toPochi.balanceCents)
    }

    @Test
    fun businessMoveKeepsTheMpesaBalance() {
        val p = parse(
            "UKDDD4EEE5 Confirmed, Ksh9.00 has been moved from your business account to your M-PESA account on " +
                "2/12/25 at 7:44 AM.. New business balance is Ksh73.00. New M-PESA balance is Ksh18.05. Transaction cost, Ksh0.00."
        )!!
        assertEquals(Kind.TRANSFER, p.kind)
        assertEquals(900L, p.amountCents)
        assertEquals(1805L, p.balanceCents)
    }

    @Test
    fun balanceChecksAreNotPayments() {
        assertNull(
            parse("UKEEE5FFF6 Confirmed.Your M-PESA Pochi Account balance was Ksh24,587.00 on 25/9/26 at 7:56 PM. Transaction cost, Ksh0.00.")
        )
        assertNull(
            parse(
                "UKFFF6GGG7 Confirmed. Your account balance was: M-PESA Account : Ksh36,975.92 M-PESA Pochi Account : Ksh0.00 " +
                    "on 6/9/26 at 5:44 PM. Transaction cost, Ksh0.00. Buy & sell shares NOW on https://example.test/x"
            )
        )
        assertNull(
            parse(
                "UKGGG7HHH8 Confirmed. Your account balance was: M-PESA Account : Ksh143.05 Business Account : Ksh70.00 " +
                    "on 8/12/25 at 10:24 AM. Transaction cost, Ksh0.00."
            )
        )
        assertNull(parse("UKGGG7HHH9 confirmed. Your KCB M-PESA balance is: 120.50. KCB M-PESA Account; 20 at 3:00 PM."))
    }

    @Test
    fun youHaveSentWording() {
        val a = parse("UKHHH8III9 Confirmed. You have sent Ksh50.00 to Example Fund on 30/6/26 at 5:45 PM. New M-PESA balance is Ksh0.00.")!!
        assertEquals(Kind.SENT, a.kind)
        assertEquals("Example Fund", a.counterparty)
        assertEquals(5000L, a.amountCents)
        assertEquals(0L, a.balanceCents)
        assertEquals(eat(2026, 6, 30, 17, 45), a.timeMillis)

        // Four-digit year, two spaces, a two-digit hour and "MPESA" without the hyphen.
        val b = parse("UKIII9JJJ0 Confirmed. You have sent Ksh51.31 to Example Fund on 21/07/2026  at 07:37 PM. New MPESA balance is Ksh4,027.45.")!!
        assertEquals(Kind.SENT, b.kind)
        assertEquals(5131L, b.amountCents)
        assertEquals(402745L, b.balanceCents)
        assertEquals(eat(2026, 7, 21, 19, 37), b.timeMillis)
    }

    @Test
    fun payeeNamedAccountKeepsItsWordAndTheAccountNumber() {
        val p = parse(
            "UKJJJ0KKK1 Confirmed. Ksh50.00 sent to Equity Paybill Account for account 123456 on 3/1/26 at 9:44 AM " +
                "New M-PESA balance is Ksh0.00. Transaction cost, Ksh0.00."
        )!!
        assertEquals(Kind.PAYBILL, p.kind)
        assertEquals("Equity Paybill Account", p.counterparty)
        assertEquals("123456", p.account)
    }

    @Test
    fun bankInitialsStayCapitalAndPeopleAreStillTitleCased() {
        val bank = parse(
            "UKKKK1LLL2 Confirmed.You have received Ksh999.00 from KCB 1 501901 on 10/2/26 at 8:05 PM New M-PESA balance is Ksh999.00."
        )!!
        assertEquals(Kind.RECEIVED, bank.kind)
        assertEquals("KCB 1 501901", bank.counterparty)

        val person = parse(
            "UKKKK1LLL3 Confirmed. Ksh100.00 sent to JANE  WANJIKU MWANGI 0700000000 on 10/2/26 at 8:05 PM. " +
                "New M-PESA balance is Ksh99.00. Transaction cost, Ksh0.00."
        )!!
        assertEquals("Jane Wanjiku Mwangi", person.counterparty)
    }

    @Test
    fun balanceWordingVariants() {
        // "M-PESA" missing from the balance phrase (airtime bought for another number).
        val airtime = parse(
            "UKLLL2MMM3 confirmed.You bought Ksh200.00 of airtime for +254700000000 on 1/8/26 at 1:53 PM.New  balance is Ksh7,259.45. " +
                "Transaction cost, Ksh0.00. Amount you can transact within the day is 499,780.00."
        )!!
        assertEquals(Kind.AIRTIME, airtime.kind)
        assertEquals(20000L, airtime.amountCents)
        assertEquals(725945L, airtime.balanceCents)

        // "Ksh" missing from the balance amount.
        val repay = parse(
            "UKMMM3NNN4 Confirmed. Ksh 390.26 from your M-PESA has been used to fully pay your outstanding Fuliza M-PESA. " +
                "Available Fuliza M-PESA limit is Ksh 800.00. Your M-PESA balance is 1109.74."
        )!!
        assertEquals(Kind.FULIZA_REPAY, repay.kind)
        assertEquals(39026L, repay.amountCents)
        assertEquals(110974L, repay.balanceCents)
    }

    @Test
    fun paymentFromPochiHasNoMpesaBalanceButStillCountsWithItsFee() {
        val p = parse(
            "UKNNN4OOO5 Confirmed. Ksh800.00 sent to EXAMPLE PERSON on 21/9/26 at 9:07 PM. New Pochi balance is Ksh26,687.00. " +
                "Transaction cost, Ksh13.00. Amount you can transact within the day is 498,551.00."
        )!!
        assertEquals(Kind.SENT, p.kind)
        assertEquals(true, p.kind.counted)
        assertEquals(80000L, p.amountCents)
        assertEquals(1300L, p.feeCents)
        assertNull(p.balanceCents)
    }

    @Test
    fun moneyReceivedIntoTheBusinessAccountHasNoMpesaBalance() {
        val p = parse(
            "UKOOO5PPP6 Confirmed.You have received Ksh80.00 from example person on 1/12/25 at 5:35 PM  New business balance is Ksh82.00. " +
                "To access your funds, Dial *334#,select Pochi la Biashara & Withdraw funds."
        )!!
        assertEquals(Kind.RECEIVED, p.kind)
        assertEquals(8000L, p.amountCents)
        assertNull(p.balanceCents)
    }

    @Test
    fun withdrawWithNoSpaceBeforeTheWord() {
        val p = parse(
            "UKPPP6QQQ7 Confirmed.on 10/12/25 at 12:08 PMWithdraw Ksh270.00 from 2319639 - EXAMPLE AGENT TOWN " +
                "New M-PESA balance is Ksh16.05. Transaction cost, Ksh29.00. Amount you can transact within the day is 499,647.00."
        )!!
        assertEquals(Kind.WITHDRAW, p.kind)
        assertEquals(27000L, p.amountCents)
        assertEquals(2900L, p.feeCents)
        assertEquals("Example Agent Town", p.counterparty)
        assertEquals(eat(2025, 12, 10, 12, 8), p.timeMillis)
    }

    @Test
    fun cardPaymentsNameTheMerchantInsteadOfTheCard() {
        val netflix = parse(
            "UKQQQ7RRR8 Confirmed. Ksh207.00 sent to M-PESA CARD for account NETFLIX INTERNATIONAL BV Amsterdam    NL " +
                "on 16/1/26 at 7:59 PM New M-PESA balance is Ksh37.80. Transaction cost, Ksh0.00." +
                "Amount you can transact within the day is 499,330.00."
        )!!
        assertEquals(Kind.PAYBILL, netflix.kind)
        assertEquals(20700L, netflix.amountCents)
        assertEquals("Netflix International BV Amsterdam", netflix.counterparty)
        // The full text from the message is kept as the account.
        assertEquals("NETFLIX INTERNATIONAL BV Amsterdam NL", netflix.account)
        assertEquals("Bills", Categorizer.resolve("", "", netflix.counterparty, netflix.kind))

        val google = parse(
            "UKRRR8SSS9 Confirmed. Ksh82.80 sent to M-PESA CARD for account Google One               650-2530000  US " +
                "on 9/11/26 at 10:49 PM New M-PESA balance is Ksh325.05. Transaction cost, Ksh0.00."
        )!!
        assertEquals("Google One", google.counterparty)
        assertEquals("Google One 650-2530000 US", google.account)
        assertEquals("Bills", Categorizer.resolve("", "", google.counterparty, google.kind))

        // Two merchants are two payees, so a reason given for one is never filled in for the other.
        assertEquals(false, Payee.key(netflix.counterparty) == Payee.key(google.counterparty))
    }

    @Test
    fun aCardPaymentWithNoMerchantTextKeepsTheCardName() {
        val p = parse(
            "UKSSS9TTT0 Confirmed. Ksh50.00 sent to M-PESA CARD on 9/11/26 at 10:49 PM New M-PESA balance is Ksh10.00. " +
                "Transaction cost, Ksh0.00."
        )!!
        assertEquals("M-Pesa Card", p.counterparty)
    }
}
