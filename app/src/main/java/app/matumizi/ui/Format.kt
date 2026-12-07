package app.matumizi.ui

import app.matumizi.core.Money
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Small helpers for showing dates and amounts. */
object Fmt {
    /** The three date layouts for one language. Building one reads its pattern, so it is done once, not per row. */
    private class Formats(val locale: Locale) {
        val clock: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a", locale)
        val day: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM", locale)
        val dayAndTime: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM, h:mm a", locale)
        val weekday: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE", locale)
        val dayMonth: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM", locale)
    }

    @Volatile
    private var cached: Formats = Formats(Locale.getDefault())

    /** The layouts for the phone's current language; rebuilt only if the language is changed. */
    private fun formats(): Formats {
        val locale = Locale.getDefault()
        val current = cached
        if (current.locale == locale) return current
        val fresh = Formats(locale)
        cached = fresh
        return fresh
    }

    private fun zone(): ZoneId = ZoneId.systemDefault()

    fun clock(millis: Long): String = Instant.ofEpochMilli(millis).atZone(zone()).format(formats().clock)

    fun longDate(millis: Long): String = Instant.ofEpochMilli(millis).atZone(zone()).format(formats().dayAndTime)

    fun dayLabel(date: LocalDate, today: LocalDate): String = when (date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> date.format(formats().day)
    }

    /** "Saturday" */
    fun weekday(date: LocalDate): String = date.format(formats().weekday)

    /** "28 November" */
    fun dayMonth(date: LocalDate): String = date.format(formats().dayMonth)

    /**
     * What a screen reader says for a chart of daily spending, since the bars themselves say nothing:
     * "Spending by day: Fri 27 Nov Ksh 1,390; Sat 28 Nov Ksh 360."
     */
    fun daysSummary(days: List<Pair<LocalDate, Long>>): String =
        "Spending by day: " + days.joinToString("; ") { (date, cents) ->
            date.format(formats().day) + " " + (if (cents > 0L) Money.format(cents) else "nothing")
        } + "."

    /** 1000000 -> "10000", 123450 -> "1234.50": a plain number to put in a text box. */
    fun plain(cents: Long): String = Money.plain(cents)
}
