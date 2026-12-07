package app.matumizi.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

object Stats {
    /** What this payment adds to spending: amount plus fee for payments out, a refund counts as negative. */
    fun spentCents(t: Spendable): Long {
        if (!t.counted) return 0L
        return when {
            t.direction < 0 -> t.amountCents + t.feeCents
            t.kind == Kind.REVERSAL.name -> -t.amountCents
            else -> 0L
        }
    }

    fun moneyInCents(t: Spendable): Long {
        val k = Kind.fromName(t.kind)
        val isIncome = k == Kind.RECEIVED || k == Kind.DEPOSIT || k == Kind.OTHER_IN
        return if (t.direction > 0 && isIncome) t.amountCents else 0L
    }

    fun total(list: List<Spendable>): Long = list.sumOf { spentCents(it) }

    fun totalIn(list: List<Spendable>): Long = list.sumOf { moneyInCents(it) }

    /** A payment out that counts as spending but has no reason yet. */
    fun needsReason(t: Spendable): Boolean = t.direction < 0 && t.counted && t.reason.isBlank()

    /** The rows whose time is in [from, to): the start is included, the end is not. */
    fun <T : Spendable> inRange(list: List<T>, from: Long, to: Long): List<T> =
        list.filter { it.time >= from && it.time < to }

    /** Rows grouped by calendar day, newest day first; the order inside a day is kept. */
    fun <T : Spendable> groupByDay(list: List<T>, zone: ZoneId): List<Pair<LocalDate, List<T>>> =
        list.groupBy { Instant.ofEpochMilli(it.time).atZone(zone).toLocalDate() }
            .entries
            .sortedByDescending { it.key.toEpochDay() }
            .map { it.key to it.value }

    fun categoryOf(t: Spendable): String =
        Categorizer.resolve(t.category, t.reason, t.counterparty, Kind.fromName(t.kind))

    /** Spending per category, biggest first. */
    fun byCategory(list: List<Spendable>): List<Pair<String, Long>> =
        list.filter { spentCents(it) != 0L }
            .groupBy { categoryOf(it) }
            .map { (category, items) -> category to items.sumOf { spentCents(it) } }
            .filter { it.second > 0L }
            .sortedByDescending { it.second }

    /** The reason if there is one, otherwise the payee (a matatu till without its number plate). */
    fun labelOf(t: Spendable): String {
        val reason = t.reason.trim()
        if (reason.isNotEmpty()) return reason
        val payee = Payee.group(t.counterparty)
        return if (payee.isNotEmpty()) payee else "Unknown"
    }

    /** Spending grouped by what it was for: (label, total, number of payments), biggest first. */
    fun byLabel(list: List<Spendable>): List<Triple<String, Long, Int>> {
        val groups = LinkedHashMap<String, MutableList<Spendable>>()
        for (t in list) {
            if (spentCents(t) == 0L) continue
            groups.getOrPut(labelOf(t).lowercase()) { mutableListOf() }.add(t)
        }
        return groups.values
            .map { g -> Triple(labelOf(g.first()), g.sumOf { spentCents(it) }, g.size) }
            .filter { it.second > 0L }
            .sortedByDescending { it.second }
    }

    /**
     * Spending grouped by the reason the person gave, ignoring payments that have none:
     * (reason as first typed, total, number of payments), biggest first.
     */
    fun byReason(list: List<Spendable>): List<Triple<String, Long, Int>> {
        val groups = LinkedHashMap<String, MutableList<Spendable>>()
        for (t in list) {
            if (spentCents(t) == 0L) continue
            val reason = t.reason.trim()
            if (reason.isEmpty()) continue
            groups.getOrPut(reason.lowercase()) { mutableListOf() }.add(t)
        }
        return groups.values
            .map { g -> Triple(g.first().reason.trim(), g.sumOf { spentCents(it) }, g.size) }
            .filter { it.second > 0L }
            .sortedByDescending { it.second }
    }

    /** What was spent on payments that still have no reason. */
    fun unexplained(list: List<Spendable>): Long = list.filter { needsReason(it) }.sumOf { spentCents(it) }

    /** Spending for each of the last [days] days, oldest first, including days with nothing spent. */
    fun lastDays(list: List<Spendable>, days: Int, now: Long, zone: ZoneId): List<Pair<LocalDate, Long>> {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val sums = HashMap<LocalDate, Long>()
        for (t in list) {
            val s = spentCents(t)
            if (s == 0L) continue
            val d = Instant.ofEpochMilli(t.time).atZone(zone).toLocalDate()
            sums[d] = (sums[d] ?: 0L) + s
        }
        return (days - 1 downTo 0).map { offset ->
            val d = today.minusDays(offset.toLong())
            d to (sums[d] ?: 0L)
        }
    }

    /** Start (inclusive) and end (exclusive) of a period, in epoch milliseconds. */
    fun rangeMillis(p: Period, now: Long, zone: ZoneId): Pair<Long, Long> {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        fun start(d: LocalDate): Long = d.atStartOfDay(zone).toInstant().toEpochMilli()
        return when (p) {
            Period.TODAY -> start(today) to start(today.plusDays(1))
            Period.WEEK -> start(today.minusDays(6)) to start(today.plusDays(1))
            Period.MONTH -> start(today.withDayOfMonth(1)) to start(today.plusDays(1))
            Period.ALL -> Long.MIN_VALUE to Long.MAX_VALUE
        }
    }

    /** How many days the period has run so far, for a per-day average. */
    fun dayCount(p: Period, now: Long, zone: ZoneId, earliest: Long?): Int {
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return when (p) {
            Period.TODAY -> 1
            Period.WEEK -> 7
            Period.MONTH -> today.dayOfMonth
            Period.ALL -> {
                if (earliest == null) 1
                else {
                    val first = Instant.ofEpochMilli(earliest).atZone(zone).toLocalDate()
                    (ChronoUnit.DAYS.between(first, today) + 1).toInt().coerceAtLeast(1)
                }
            }
        }
    }
}

object Payee {
    // A Kenyan number plate such as KDV 119X at the end of a name. Matatu tills are named "<sacco> <plate>",
    // so without this one SACCO looks like a different payee for every vehicle you have ridden.
    private val PLATE_TAIL = Regex(
        "[\\s\\-–—,.]*\\bk[a-z]{2}\\s?[0-9]{3}[a-z]\\s*$", RegexOption.IGNORE_CASE
    )

    /**
     * The payee without a number plate on the end: "Nicco Movers - Kdv 119X" -> "Nicco Movers". A name
     * that is nothing but a plate, and every other name, comes back as it is (trimmed).
     */
    fun group(name: String): String {
        val trimmed = name.trim()
        val stripped = PLATE_TAIL.replace(trimmed, "").trim()
        return if (stripped.isEmpty()) trimmed else stripped
    }

    /**
     * A stable key for matching the same payee across messages: lower-case letters and digits only.
     * Every vehicle of one matatu SACCO shares a key, so a reason given for one is remembered for all.
     */
    fun key(name: String): String = group(name).lowercase().filter { it.isLetterOrDigit() }
}

/** Fills in a reason by itself once the same reason has been given for a payee twice in a row. */
object AutoFill {
    const val THRESHOLD = 2

    fun shouldFill(streak: Int, lastReason: String): Boolean =
        lastReason.isNotBlank() && streak >= THRESHOLD

    fun nextStreak(prevReason: String?, prevStreak: Int, newReason: String): Int =
        if (prevReason != null && prevReason.trim().equals(newReason.trim(), ignoreCase = true)) prevStreak + 1 else 1
}

/** The one-tap reasons shown as buttons on the notification. */
object Suggestions {
    val DEFAULTS: List<String> = listOf("Food", "Transport")

    fun pick(forPayee: List<String>, global: List<String>, n: Int = 2): List<String> {
        val seen = LinkedHashMap<String, String>()
        for (s in forPayee + global + DEFAULTS) {
            val t = s.trim()
            if (t.isEmpty()) continue
            if (!seen.containsKey(t.lowercase())) seen[t.lowercase()] = t
            if (seen.size >= n) break
        }
        return seen.values.toList()
    }
}
