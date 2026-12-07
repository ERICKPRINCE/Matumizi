package app.matumizi.core

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDateTime
import java.time.ZoneId

data class ParsedTx(
    val receipt: String,
    val kind: Kind,
    val amountCents: Long,
    val feeCents: Long,
    val counterparty: String,
    val account: String,
    val timeMillis: Long?,
    val balanceCents: Long?
)

/**
 * Reads the text of an M-Pesa confirmation message.
 *
 * It is deliberately forgiving: any message that starts with a receipt code and "Confirmed" and
 * contains a Ksh amount becomes a payment, even when the wording is not recognised, so nothing a
 * person pays is silently dropped. The original text is always kept by the caller so a message can
 * be read again later.
 */
object MpesaParser {
    val ZONE: ZoneId = ZoneId.of("Africa/Nairobi")

    private const val CUR = "(?:ksh|kes)\\.?\\s?"
    private const val NUMBER = "[0-9][0-9,]*(?:\\.[0-9]{1,2})?"
    private const val ON_DATE = "\\s+on\\s+\\d{1,2}/\\d{1,2}/\\d{2,4}"

    // Every real M-Pesa receipt code is exactly 10 letters and digits.
    private val RECEIPT = Regex("^\\s*([A-Z0-9]{10})\\s+(?i:confirmed)")
    private val AMOUNT = Regex(CUR + "(" + NUMBER + ")", RegexOption.IGNORE_CASE)
    private val FEE = Regex("transaction cost,?\\s*" + CUR + "(" + NUMBER + ")", RegexOption.IGNORE_CASE)
    // Only the M-PESA balance: texts also carry "New business balance" and "New Pochi balance", which are other pots.
    // Some texts leave out a word: "New  balance is Ksh7,259.45." (no M-PESA) or "Your M-PESA balance is 1109.74." (no Ksh).
    private val BALANCE = Regex(
        "(?:new\\s+(?:m-?pesa\\s+)?|m-?pesa\\s+)balance\\s+(?:is|was)\\s*(?:" + CUR + ")?(" + NUMBER + ")",
        RegexOption.IGNORE_CASE
    )
    // "Your account balance was: ...", "Your M-PESA Pochi Account balance was ...", "Your KCB M-PESA balance is: ..."
    private val BALANCE_ENQUIRY = Regex("^your\\s+.{0,40}?balance\\s+(?:is|was)", RegexOption.IGNORE_CASE)
    private val DATE = Regex(
        "(\\d{1,2})/(\\d{1,2})/(\\d{2,4})\\s+at\\s+(\\d{1,2}):(\\d{2})\\s*([AP]M)",
        RegexOption.IGNORE_CASE
    )
    private val BALANCE_PHRASE = Regex("(?:new\\s+)?(?:m-?pesa\\s+)?balance\\s+(?:is|was)", RegexOption.IGNORE_CASE)

    private val FULIZA_PAYING = Regex("used to|repay|pay your outstanding|fully pay|partially pay")
    // "moved from your Pochi account to your M-PESA account", "... business account to your M-PESA account" and back.
    private val OWN_TRANSFER = Regex("(?:business|m-?pesa|pochi) account.*(?:business|m-?pesa|pochi) account")
    // Cash handed to an agent: "On 4/12/25 at 1:31 PM Give Ksh50.00 cash to AGENT NAME New M-PESA balance is ..."
    private val GIVE_CASH = Regex("give\\s+" + CUR + NUMBER + "\\s+cash\\s+to", RegexOption.IGNORE_CASE)

    private val RECEIVED_FROM = Regex(
        "received\\s+" + CUR + NUMBER + "\\s+from\\s+(.+?)(?:" + ON_DATE + "|$)", RegexOption.IGNORE_CASE
    )
    private val WITHDRAW_FROM = Regex(
        "withdraw\\s+" + CUR + NUMBER + "\\s+from\\s+(.+)$", RegexOption.IGNORE_CASE
    )
    private val PAID_TO = Regex("paid\\s+to\\s+(.+?)\\.?" + ON_DATE, RegexOption.IGNORE_CASE)
    private val PAID_TO_LOOSE = Regex("paid\\s+to\\s+(.+?)(?:\\.\\s|$)", RegexOption.IGNORE_CASE)
    private val SENT_TO = Regex("sent\\s+to\\s+(.+?)" + ON_DATE, RegexOption.IGNORE_CASE)
    // "You have sent Ksh50.00 to Hustler Fund on 30/6/26 at 5:45 PM."
    private val SENT_AMOUNT_TO = Regex(
        "sent\\s+" + CUR + NUMBER + "\\s+to\\s+(.+?)" + ON_DATE, RegexOption.IGNORE_CASE
    )
    private val SENT_TO_LOOSE = Regex("sent\\s+to\\s+(.+?)(?:\\.\\s|$)", RegexOption.IGNORE_CASE)

    // "acc" must not be the start of a longer word: "Equity Paybill Account for account 742744" is the payee
    // "Equity Paybill Account" with account 742744, not the account "ount for account 742744".
    private val ACCOUNT_WORD = Regex(
        "\\s+(?:for\\s+account(?:\\s+number)?|acc\\.?(?![a-z])|account\\s+number)\\s*[:\\-]?\\s*(.+)$",
        RegexOption.IGNORE_CASE
    )
    private val TRAILING_PHONE = Regex(
        "\\s+((?:\\+?254|0)[17][0-9]{8}|[0-9]{4,6}\\*+[0-9]{3}|\\*{3,}[0-9]{3})$"
    )
    private val LEADING_CODE = Regex("^[0-9]+\\s*-\\s*")

    /**
     * @param body the full text of the message
     * @param fallbackMillis used as the payment time when the message has no readable date
     * @return null when the message is not a payment confirmation
     */
    fun parse(body: String, fallbackMillis: Long = 0L): ParsedTx? {
        val text = body.replace(Regex("\\s+"), " ").trim()
        val rm = RECEIPT.find(text) ?: return null
        // Receipt codes are not guaranteed to contain a digit: some, such as UCMNRABCDE, are all letters.
        val receipt = rm.groupValues[1]

        val after = text.substring(rm.range.last + 1).trimStart(' ', '.', ',', ':')
        // A message that only announces a Fuliza loan is not a payment of its own.
        if (after.lowercase().startsWith("fuliza m-pesa amount")) return null
        // A balance check ("Your account balance was: ...") moves no money.
        if (BALANCE_ENQUIRY.containsMatchIn(after)) return null

        // Words after "New M-PESA balance" are advertising; ignore them when working out what happened.
        val cut = BALANCE_PHRASE.find(after)
        val head = (if (cut != null) after.substring(0, cut.range.first) else after).trim()
        val lc = head.lowercase()

        val amountCents = AMOUNT.find(head)?.groupValues?.get(1)?.let { toCents(it) } ?: return null

        fun grab(re: Regex): String? = re.find(head)?.groupValues?.get(1)?.trim()

        var kind = Kind.OTHER_OUT
        var rawName = ""
        var fixedName: String? = null
        when {
            lc.contains("fuliza") && FULIZA_PAYING.containsMatchIn(lc) -> {
                kind = Kind.FULIZA_REPAY
                fixedName = "Fuliza M-PESA"
            }
            lc.contains("reversal") || lc.contains("reversed") -> {
                kind = Kind.REVERSAL
                fixedName = "M-PESA reversal"
            }
            OWN_TRANSFER.containsMatchIn(lc) && !lc.contains("paid to") && !lc.contains("sent to") -> {
                kind = Kind.TRANSFER
                fixedName = "Own account"
            }
            lc.contains("you have received") || lc.startsWith("received") -> {
                kind = Kind.RECEIVED
                rawName = grab(RECEIVED_FROM) ?: ""
                // A card refund arrives as money "received" from M-PESA GlobalPay. It undoes the card payment,
                // so it takes that amount off your spending instead of counting as income.
                if (rawName.contains("globalpay", ignoreCase = true)) kind = Kind.REVERSAL
            }
            lc.contains("of airtime") -> {
                kind = Kind.AIRTIME
                fixedName = "Airtime"
            }
            lc.contains("withdraw") -> {
                kind = Kind.WITHDRAW
                rawName = (grab(WITHDRAW_FROM) ?: "").replace(LEADING_CODE, "")
            }
            lc.contains("deposit") || GIVE_CASH.containsMatchIn(lc) -> {
                kind = Kind.DEPOSIT
                fixedName = "Cash deposit"
            }
            lc.contains("paid to") -> {
                kind = Kind.TILL
                rawName = grab(PAID_TO) ?: grab(PAID_TO_LOOSE) ?: ""
            }
            lc.contains("sent to") || SENT_AMOUNT_TO.containsMatchIn(lc) -> {
                kind = Kind.SENT
                rawName = grab(SENT_TO) ?: grab(SENT_AMOUNT_TO) ?: grab(SENT_TO_LOOSE) ?: ""
            }
        }

        var name = fixedName ?: ""
        var account = ""
        if (fixedName == null) {
            val parts = splitName(rawName)
            name = parts.name
            account = parts.account
            // "sent to X for account Y" is a paybill; "sent to X 07..." is a person.
            if (kind == Kind.SENT && parts.viaAccountWord) kind = Kind.PAYBILL
            if (name.isEmpty()) name = kind.label
            // A card payment reads "sent to M-PESA CARD for account NETFLIX ...": the merchant is the useful
            // name, so Netflix and Google One are not lumped together as "M-Pesa Card". The text stays in account.
            if (kind == Kind.PAYBILL && name.equals("M-Pesa Card", ignoreCase = true)) {
                val merchant = cardMerchant(account)
                if (merchant.isNotEmpty()) name = merchant
            }
        }

        val fee = FEE.find(text)?.groupValues?.get(1)?.let { toCents(it) } ?: 0L
        val balance = BALANCE.find(text)?.groupValues?.get(1)?.let { toCents(it) }
        val time = DATE.find(text)?.let { toMillis(it) } ?: (if (fallbackMillis > 0) fallbackMillis else null)

        return ParsedTx(
            receipt = receipt,
            kind = kind,
            amountCents = amountCents,
            feeCents = if (kind.direction < 0) fee else 0L,
            counterparty = name,
            account = account,
            timeMillis = time,
            balanceCents = balance
        )
    }

    private data class NameParts(val name: String, val account: String, val viaAccountWord: Boolean)

    private fun splitName(raw: String): NameParts {
        var s = raw.trim().trimEnd('.', ',', ' ')
        var account = ""
        var viaWord = false
        val aw = ACCOUNT_WORD.find(s)
        if (aw != null) {
            account = aw.groupValues[1].trim().trimEnd('.', ',', ' ')
            s = s.substring(0, aw.range.first).trim()
            viaWord = true
        }
        val ph = TRAILING_PHONE.find(s)
        if (ph != null) {
            if (account.isEmpty()) account = ph.groupValues[1]
            s = s.substring(0, ph.range.first).trim()
        }
        s = s.trimEnd('.', ',', ' ', '-')
        return NameParts(prettify(s), account, viaWord)
    }

    // The card network adds the merchant's country code ("NL") and sometimes a phone number after its name.
    private val CARD_COUNTRY = Regex("\\s+[A-Z]{2}$")
    private val CARD_PHONE = Regex("\\s+[0-9][0-9\\-+() ]{5,}$")

    /**
     * "NETFLIX INTERNATIONAL BV Amsterdam NL" -> "Netflix International BV Amsterdam" and
     * "Google One 650-2530000 US" -> "Google One".
     */
    private fun cardMerchant(account: String): String {
        var s = account.trim()
        if (s.contains(' ')) s = CARD_COUNTRY.replace(s, "").trim()
        if (s.contains(' ')) s = CARD_PHONE.replace(s, "").trim()
        return s.split(' ').filter { it.isNotEmpty() }.joinToString(" ") { word ->
            // Shouting words become normal words; short ones such as BV and LLC stay in capitals.
            val shouting = word.length > 3 && word == word.uppercase() && word.any { it.isLetter() }
            if (shouting) word.lowercase().replaceFirstChar { it.uppercase() } else word
        }
    }

    /**
     * "ROSE EXAMPLE" -> "Rose Example"; names that already have lower-case letters are kept. Short
     * institution names such as KCB stay in capitals, and so do words with digits ("C2B").
     */
    private fun prettify(s: String): String {
        val letters = s.filter { it.isLetter() }
        if (letters.isEmpty() || letters != letters.uppercase()) return s
        return s.split(' ').joinToString(" ") { word ->
            if (word in KEEP_UPPER || word.any { it.isDigit() }) word
            else word.lowercase().replace(Regex("\\b[a-z]")) { it.value.uppercase() }
        }
    }

    private val KEEP_UPPER = setOf(
        "KCB", "NCBA", "HFCB", "HELB", "KPLC", "KRA", "NHIF", "NSSF", "SHA", "MTN", "IM", "ATM", "DSTV", "GOTV", "KWFT"
    )

    private fun toCents(s: String): Long =
        BigDecimal(s.replace(",", "")).multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_UP).toLong()

    private fun toMillis(m: MatchResult): Long? = try {
        val day = m.groupValues[1].toInt()
        val month = m.groupValues[2].toInt()
        var year = m.groupValues[3].toInt()
        if (year < 100) year += 2000
        val hour12 = m.groupValues[4].toInt()
        val minute = m.groupValues[5].toInt()
        val pm = m.groupValues[6].equals("PM", ignoreCase = true)
        val hour = (hour12 % 12) + (if (pm) 12 else 0)
        LocalDateTime.of(year, month, day, hour, minute).atZone(ZONE).toInstant().toEpochMilli()
    } catch (e: Exception) {
        null
    }
}
