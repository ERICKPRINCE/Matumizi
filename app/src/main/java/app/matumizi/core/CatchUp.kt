package app.matumizi.core

/**
 * When the app opens it quietly reads the inbox again, so a text that arrived while Samsung had the
 * app asleep is not lost. Payments already saved are skipped by receipt code, so reading some of the
 * same texts twice is harmless; this only decides how far back to look and how often.
 */
object CatchUp {
    private const val HOUR_MS = 60L * 60 * 1000
    private const val DAY_MS = 24L * HOUR_MS

    /** Look this far before the newest saved payment, in case texts arrived out of order. */
    const val OVERLAP_MS = DAY_MS

    /** Never look further back than this; the Import buttons in Settings cover anything older. */
    const val LOOKBACK_LIMIT_MS = 60L * DAY_MS

    /** Do not scan again within this time of the last scan. */
    const val MIN_GAP_MS = 5L * 60 * 1000

    /**
     * The time to read the inbox from, or null when there is nothing to catch up from (no text-based
     * payment saved yet, so the first import is left to the person).
     *
     * @param latestSmsTime the time of the newest payment that came from a text; hand-added cash
     *   payments do not count, because they are stamped with the moment they were typed
     */
    fun since(latestSmsTime: Long?, now: Long): Long? {
        if (latestSmsTime == null) return null
        val from = maxOf(latestSmsTime - OVERLAP_MS, now - LOOKBACK_LIMIT_MS)
        return minOf(from, now)
    }

    /** True when enough time has passed since the last scan (or the phone's clock was moved back). */
    fun due(lastRunAt: Long, now: Long): Boolean = now < lastRunAt || now - lastRunAt >= MIN_GAP_MS

    /** What the quiet scan on app open says: nothing at all unless it found something. */
    fun openMessage(added: Int): String? = when {
        added <= 0 -> null
        added == 1 -> "Caught up on 1 missed payment."
        else -> "Caught up on $added missed payments."
    }

    /** What a pull on Home says. Someone who pulled asked a question, so it always answers. */
    fun pullMessage(added: Int): String = openMessage(added) ?: "Nothing new. You are all caught up."

    /** A pull before any payment came from a text has nothing to catch up from, and must not claim "all caught up". */
    const val NOTHING_SAVED_MESSAGE = "Nothing saved from your texts yet. Use Import in Settings to bring in older payments."

    /** The inbox did not answer in time, or failed in some other way. */
    const val TOO_SLOW_MESSAGE = "Could not finish looking just now. Pull again in a moment."
}
