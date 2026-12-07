package app.matumizi.core

import java.time.LocalDate
import java.time.format.DateTimeParseException
import kotlin.math.floor

/** The keys of the day headings in Home's list, so the screen can tell which day an item on screen belongs to. */
object DayKeys {
    private const val PREFIX = "day-"

    /** The key of the heading that starts a day. */
    fun header(date: LocalDate): String = PREFIX + date.toString()

    /** The day a heading key stands for, or null for any other key (a payment's id, the ring, the week card...). */
    fun dateOf(key: Any?): LocalDate? {
        if (key !is String || !key.startsWith(PREFIX)) return null
        return try {
            LocalDate.parse(key.substring(PREFIX.length))
        } catch (e: DateTimeParseException) {
            null
        }
    }
}

/** Which day each payment in the list belongs to, built from the groups Home shows. */
class DayIndex(groups: List<Pair<LocalDate, List<Long>>>) {
    private val dayOfRow: Map<Long, LocalDate> = HashMap<Long, LocalDate>().also { map ->
        for ((date, ids) in groups) {
            for (id in ids) map[id] = date
        }
    }

    /** The days that have a heading in the list. */
    val days: Set<LocalDate> = groups.mapTo(LinkedHashSet()) { it.first }

    /** The day of a key from the list: a payment's id or a day heading's key. Null for anything else. */
    fun dayOf(key: Any?): LocalDate? = if (key is Long) dayOfRow[key] else DayKeys.dateOf(key)
}

/** Works out which day is "at the top" of a scrolling list, so the week card can light the matching bar. */
object ScrollSpy {
    /** An item on screen: its key and where its top edge is, in the list's own pixels. */
    class Visible(val key: Any?, val top: Int)

    /**
     * The day that owns the spot at [line]. The last item whose top is at or above the line decides; anything
     * that is not part of a day (the ring, the week card, the period chips) means "no day yet".
     *
     * @param items the items on screen, from the top of the list downwards
     * @param dayOf turns an item's key into its day, or null (see [DayIndex.dayOf])
     */
    fun dayAt(items: List<Visible>, line: Int, dayOf: (Any?) -> LocalDate?): LocalDate? {
        var owner: Visible? = null
        for (item in items) {
            if (item.top > line) break
            owner = item
        }
        return if (owner == null) null else dayOf(owner.key)
    }
}

/** Turns a finger dragging across the week card into the day to scroll to. */
object Scrub {
    /**
     * Which of [count] equal columns the finger at [x] is over, on a card [width] pixels wide. A finger past
     * either end counts as the first or last column. Returns -1 when there is nothing to be over.
     */
    fun columnAt(x: Float, width: Float, count: Int): Int {
        if (count <= 0 || width <= 0f) return -1
        return floor(x / width * count).toInt().coerceIn(0, count - 1)
    }

    /**
     * The day to jump to for a column, but only when the list below has a heading for it. A day with no
     * payments, or one outside the chosen period, gives null and the list stays where it is.
     */
    fun targetDay(days: List<LocalDate>, column: Int, listed: Set<LocalDate>): LocalDate? {
        val day = days.getOrNull(column) ?: return null
        return if (day in listed) day else null
    }

    /** A tick is due when the finger arrives on a different day that the list can show. */
    fun tickDue(previous: LocalDate?, target: LocalDate?): Boolean = target != null && target != previous

    /**
     * How far a day heading has to be scrolled past the start of the list's content for it to sit at [line]
     * (both in pixels from the top of the list). Never negative: a heading is never asked to sit lower than
     * the content's own start.
     */
    fun landingOffset(contentTop: Int, line: Int): Int = (contentTop - line).coerceAtLeast(0)
}
