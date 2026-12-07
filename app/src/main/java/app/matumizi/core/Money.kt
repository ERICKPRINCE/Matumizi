package app.matumizi.core

import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.math.abs
import kotlin.math.roundToLong

object Money {
    /** 1000000 -> "10000", 123450 -> "1234.50", -150 -> "-1.50": a plain number to put in a text box. */
    fun plain(cents: Long): String {
        val c = abs(cents)
        val whole = (c / 100).toString()
        val frac = (c % 100).toInt()
        val body = if (frac == 0) whole else whole + "." + frac.toString().padStart(2, '0')
        return if (cents < 0) "-$body" else body
    }

    /** 123450 -> "Ksh 1,234.50", 100000 -> "Ksh 1,000", -500 -> "-Ksh 5". */
    fun format(cents: Long): String {
        val neg = cents < 0
        val c = abs(cents)
        val whole = (c / 100).toString()
        val grouped = whole.reversed().chunked(3).joinToString(",").reversed()
        val frac = (c % 100).toInt()
        val fracText = if (frac == 0) "" else "." + frac.toString().padStart(2, '0')
        return (if (neg) "-" else "") + "Ksh " + grouped + fracText
    }

    /**
     * Cents rounded to a whole shilling, down unless [roundUp]: 13633 -> 13600, or 13700 when rounding up.
     * Amounts below zero are treated as zero.
     */
    fun whole(cents: Long, roundUp: Boolean = false): Long {
        val c = cents.coerceAtLeast(0L)
        return if (roundUp) (c + 99L) / 100L * 100L else c / 100L * 100L
    }

    /** "1,200.50" -> 120050, "Ksh 120" -> 12000. Returns null when the text is not an amount. */
    fun parseCents(text: String): Long? {
        val cleaned = text.trim()
            .replace(",", "")
            .replace(Regex("^(?i:ksh|kes)\\.?\\s*"), "")
            .trim()
        if (!Regex("^[0-9]+(\\.[0-9]{1,2})?$").matches(cleaned)) return null
        return BigDecimal(cleaned).multiply(BigDecimal(100)).setScale(0, RoundingMode.HALF_UP).toLong()
    }
}

object Describe {
    /** "12% of spending"; a share under one percent says "<1%" instead of a misleading "0%". */
    fun share(cents: Long, total: Long): String {
        if (cents <= 0L || total <= 0L) return "0% of spending"
        val percent = (cents * 100.0 / total).roundToLong()
        return if (percent < 1L) "<1% of spending" else "$percent% of spending"
    }

    /** One-line headline for a payment, used as the notification title. */
    fun title(kind: Kind, amountCents: Long, counterparty: String): String {
        val amt = Money.format(amountCents)
        val who = counterparty.trim()
        return when (kind) {
            Kind.AIRTIME -> "Airtime $amt"
            Kind.WITHDRAW -> "Withdrew $amt"
            Kind.RECEIVED, Kind.DEPOSIT, Kind.OTHER_IN ->
                if (who.isEmpty()) "Received $amt" else "Received $amt from $who"
            Kind.FULIZA_REPAY -> "Fuliza repayment $amt"
            Kind.TRANSFER -> "Own transfer $amt"
            Kind.REVERSAL -> "Reversal $amt"
            else -> if (who.isEmpty()) "Paid $amt" else "Paid $amt to $who"
        }
    }
}

object Csv {
    fun escape(v: String): String {
        val needsQuote = v.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuote) "\"" + v.replace("\"", "\"\"") + "\"" else v
    }

    /** Stops spreadsheets from running text that starts with = + @ as a formula. */
    fun safe(v: String): String {
        if (v.isEmpty()) return v
        val c = v[0]
        val risky = c == '=' || c == '+' || c == '@' || (c == '-' && v.length > 1 && !v[1].isDigit())
        return if (risky) "'$v" else v
    }

    fun line(values: List<String>): String = values.joinToString(",") { escape(it) }
}
