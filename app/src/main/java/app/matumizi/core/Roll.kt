package app.matumizi.core

/**
 * The plan for an odometer-style number: which characters stay where they are, which roll to a new digit, and
 * which appear or go. The screen draws one small column per character from this plan. The plan is only about
 * how the change looks; the number itself is always the true amount.
 */
object Roll {
    /** How long one digit takes to roll. */
    const val ROLL_MS = 360

    /** Each column further left starts this much later than the one to its right, up to [MAX_DELAY_MS]. */
    const val STEP_MS = 28
    const val MAX_DELAY_MS = 140

    enum class Change {
        /** The same character as before: nothing moves. */
        SAME,

        /** One digit becomes another: it rolls. */
        ROLL,

        /** Something that is not a pair of digits changes: it cross-fades. */
        FADE,

        /** There was nothing in this column before. */
        ENTER,

        /** There is nothing in this column any more. */
        LEAVE
    }

    /**
     * One column of the number. [rank] counts the changing columns from the right (0 is the right-most one that
     * changes) and is 0 for columns that do not change.
     */
    data class Column(val before: Char?, val now: Char?, val rank: Int = 0) {
        val change: Change
            get() = when {
                before == null -> Change.ENTER
                now == null -> Change.LEAVE
                before == now -> Change.SAME
                before in '0'..'9' && now in '0'..'9' -> Change.ROLL
                else -> Change.FADE
            }
    }

    /**
     * Lines [before] up against [now], left to right. The whole part of the amount is lined up on its right-hand
     * end, so thousands stay over thousands whatever the length; the part after a decimal point is lined up on
     * its left-hand end, so a ".50" appearing does not shove every digit sideways.
     */
    fun plan(before: String, now: String): List<Column> {
        val (beforeWhole, beforeFraction) = split(before)
        val (nowWhole, nowFraction) = split(now)
        val columns = ArrayList<Column>()

        val wholeCount = maxOf(beforeWhole.length, nowWhole.length)
        for (fromRight in wholeCount - 1 downTo 0) {
            columns.add(Column(beforeWhole.getOrNull(beforeWhole.length - 1 - fromRight), nowWhole.getOrNull(nowWhole.length - 1 - fromRight)))
        }
        if (beforeFraction != null || nowFraction != null) {
            columns.add(Column(if (beforeFraction != null) '.' else null, if (nowFraction != null) '.' else null))
            val before2 = beforeFraction.orEmpty()
            val now2 = nowFraction.orEmpty()
            for (i in 0 until maxOf(before2.length, now2.length)) {
                columns.add(Column(before2.getOrNull(i), now2.getOrNull(i)))
            }
        }

        var rank = 0
        for (i in columns.indices.reversed()) {
            if (columns[i].change != Change.SAME) {
                columns[i] = columns[i].copy(rank = rank)
                rank++
            }
        }
        return columns
    }

    /** 1 when the number went up, -1 when it went down, 0 when it did not change. */
    fun direction(before: Long, now: Long): Int = when {
        now > before -> 1
        now < before -> -1
        else -> 0
    }

    /** How long a column of this [rank] waits before it starts, so the right-most digit leads. */
    fun delayMs(rank: Int): Int = (rank.coerceAtLeast(0) * STEP_MS).coerceAtMost(MAX_DELAY_MS)

    /** The time until the last column of [plan] has settled; 0 when nothing changes. */
    fun totalMs(plan: List<Column>): Int {
        var longest = 0
        for (column in plan) {
            if (column.change == Change.SAME) continue
            longest = maxOf(longest, delayMs(column.rank) + ROLL_MS)
        }
        return longest
    }

    /** "1,234.50" -> ("1,234", "50"); a text without a decimal point or with no digits after it has no fraction. */
    private fun split(text: String): Pair<String, String?> {
        val point = text.indexOf('.')
        if (point < 0 || point == text.length - 1) return text to null
        val after = text.substring(point + 1)
        if (!after.all { it in '0'..'9' }) return text to null
        return text.substring(0, point) to after
    }
}
