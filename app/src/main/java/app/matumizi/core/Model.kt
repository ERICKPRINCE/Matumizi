package app.matumizi.core

/**
 * What kind of money movement a message describes.
 * [counted] is the default for "does this count as spending"; the user can override it per payment.
 */
enum class Kind(val label: String, val direction: Int, val counted: Boolean) {
    SENT("Sent to a person", -1, true),
    TILL("Till payment", -1, true),
    PAYBILL("Paybill payment", -1, true),
    AIRTIME("Airtime", -1, true),
    WITHDRAW("Cash withdrawal", -1, true),
    MANUAL("Cash spending", -1, true),
    OTHER_OUT("Other payment", -1, true),
    FULIZA_REPAY("Fuliza repayment", -1, false),
    TRANSFER("Own transfer", -1, false),
    RECEIVED("Money received", 1, false),
    DEPOSIT("Cash deposit", 1, false),
    OTHER_IN("Other credit", 1, false),
    REVERSAL("Reversal", 1, true);

    companion object {
        fun fromName(name: String): Kind = values().firstOrNull { it.name == name } ?: OTHER_OUT
    }
}

object Categories {
    val ALL: List<String> = listOf(
        "Food", "Transport", "Airtime & data", "Phone & loans", "Bills", "School",
        "Shopping", "Health", "Entertainment", "Savings", "People", "Cash", "Other"
    )
}

/** The fields the totals and charts need. The Room entity implements this. */
interface Spendable {
    val time: Long
    val kind: String
    val direction: Int
    val amountCents: Long
    val feeCents: Long
    val counterparty: String
    val category: String
    val reason: String
    val counted: Boolean
}

enum class Period(val label: String) {
    TODAY("Today"),
    WEEK("7 days"),
    MONTH("This month"),
    ALL("All time")
}
