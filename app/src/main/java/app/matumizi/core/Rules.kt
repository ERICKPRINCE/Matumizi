package app.matumizi.core

/** Decides which message senders Matumizi listens to. */
object Senders {
    const val DEFAULT = "MPESA, M-PESA"

    private fun norm(s: String): String = s.lowercase().filter { it.isLetterOrDigit() }

    /**
     * An empty list means "listen to every sender". Names are compared without case or punctuation,
     * so "M-PESA" and "MPESA" are the same sender.
     */
    fun allowed(list: String, sender: String): Boolean {
        val tokens = list.split(',', ';', '\n').map { norm(it) }.filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return true
        val s = norm(sender)
        if (s.isEmpty()) return false
        return tokens.any { s.contains(it) }
    }
}

/** Tidies the reason a person types, whether in the notification or in the app. */
object Reasons {
    const val MAX_LENGTH = 80

    fun clean(text: String): String = text.replace(Regex("\\s+"), " ").trim().take(MAX_LENGTH).trim()
}

/** Decides whether a new payment should pop up and ask "what was this for?". */
object AskPolicy {
    /**
     * @param counted whether the payment counts as spending (payments that do not, such as Fuliza
     *   repayments and moves between your own accounts, are never asked about)
     * @param askIncoming the setting "also ask about money I receive"
     * @param force used by the test button in Settings
     */
    fun shouldAsk(kind: Kind, counted: Boolean, askIncoming: Boolean, force: Boolean = false): Boolean {
        if (force) return true
        if (kind.direction < 0) return counted
        return when (kind) {
            Kind.RECEIVED, Kind.DEPOSIT, Kind.OTHER_IN -> askIncoming
            else -> false
        }
    }
}
