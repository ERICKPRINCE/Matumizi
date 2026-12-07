package app.matumizi.core

/** Spreads a group of small movements out so they ripple one after another inside a fixed total time. */
object Stagger {
    /**
     * When item [index] of [count] should start, so that the last one has finished by [totalMs] if each takes
     * [itemMs]. The first starts at once; the rest are spaced evenly.
     */
    fun delayMs(index: Int, count: Int, totalMs: Int, itemMs: Int): Int {
        if (count <= 1 || totalMs <= itemMs) return 0
        val span = totalMs - itemMs
        val position = index.coerceIn(0, count - 1)
        return span * position / (count - 1)
    }
}
