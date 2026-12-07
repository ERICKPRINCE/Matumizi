package app.matumizi.core

/**
 * Guesses a category from the words in a reason ("lunch", "matatu fare") or a payee name.
 * Keywords match whole words (a trailing "s" or "es" is allowed); a keyword ending in * matches any
 * word that starts with it. The first category that matches wins, so the order below matters.
 */
object Categorizer {
    private val RULES: List<Pair<String, List<String>>> = listOf(
        "Phone & loans" to listOf(
            "m-kopa", "mkopa", "kopa", "loan", "instalment", "installment", "fuliza", "okoa", "shwari", "watu", "hustler"
        ),
        "Transport" to listOf(
            "fare", "matatu", "boda", "uber", "bolt", "taxi", "transport*", "ride", "fuel", "petrol", "diesel",
            "parking", "shuttle", "train", "sgr", "bus", "cab", "lift", "metro", "movers", "filling station", "petrol station"
        ),
        "Food" to listOf(
            "food", "lunch*", "supper", "dinner", "breakfast", "snack*", "chips", "mandazi", "chapo", "chapati",
            "tea", "coffee", "juice", "meal", "eat*", "restaurant", "cafe", "kibanda", "mboga", "vegetable",
            "fruit", "grocer*", "milk", "bread", "egg", "rice", "unga", "maize", "naivas", "quickmart",
            "carrefour", "supermarket", "pizza", "burger", "kfc", "chicken", "nyama", "ugali", "githeri",
            "butchery", "bakery", "minimart", "mini market", "hotel"
        ),
        "Airtime & data" to listOf("airtime", "data", "bundle", "safaricom", "airtel", "wifi", "internet"),
        "Bills" to listOf(
            "rent", "electricity", "kplc", "kenya power", "token", "water", "netflix", "showmax", "dstv", "gotv",
            "zuku", "subscription", "bill", "insurance", "nhif", "sha", "tax", "spotify", "google one", "e-citizen", "ecitizen", "kra"
        ),
        "School" to listOf(
            "school", "fee", "tuition", "book", "stationery", "print*", "photocop*", "notes", "exam", "course",
            "helb", "class", "project", "lab", "library", "assignment", "university"
        ),
        "Health" to listOf(
            "hospital", "clinic", "pharmacy", "chemist", "medicine", "drug", "doctor", "health", "dentist", "dental"
        ),
        "Entertainment" to listOf(
            "movie", "cinema", "game", "bet", "sportpesa", "odibets", "betika", "mozzart", "music", "party",
            "drinks", "beer", "club", "outing", "concert"
        ),
        "Savings" to listOf(
            "saving*", "save", "invest*", "equity", "chama", "sacco", "ziidi", "stanbic", "ncba", "hfc", "hfcb",
            "kcb", "co-op", "cooperative", "bank"
        ),
        "Shopping" to listOf(
            "shopping", "shop", "cloth*", "shoe", "shirt", "gift", "charger", "electronics", "hardware", "jumia",
            "kilimall"
        ),
        "Cash" to listOf("withdraw*", "cash", "atm"),
        "People" to listOf("mum", "mom", "mother", "dad", "father", "sister", "brother", "family", "friend", "pocket money", "upkeep")
    )

    private val WORD = Regex("[a-z0-9&'-]+")
    // A Kenyan number plate such as KDW 924T: tills named after one are matatu fares.
    private val PLATE = Regex("\\bk[a-z]{2}\\s?[0-9]{3}[a-z]\\b")

    private fun matches(token: String, keyword: String): Boolean =
        if (keyword.endsWith("*")) token.startsWith(keyword.dropLast(1))
        else token == keyword || token == keyword + "s" || token == keyword + "es"

    /** The category suggested by the words in [text], or null when nothing matches. */
    fun fromText(text: String): String? {
        val lc = text.lowercase()
        if (lc.isBlank()) return null
        val tokens = WORD.findAll(lc).map { it.value }.toList()
        for ((category, keywords) in RULES) {
            for (kw in keywords) {
                if (kw.contains(' ')) {
                    if (lc.contains(kw)) return category
                } else if (tokens.any { matches(it, kw) }) {
                    return category
                }
            }
        }
        if (PLATE.containsMatchIn(lc)) return "Transport"
        return null
    }

    /**
     * The category to show for a payment: the one the person picked, else one guessed from their
     * reason, else one guessed from the payee, else a default for the kind of payment.
     */
    fun resolve(category: String, reason: String, payee: String, kind: Kind): String {
        if (category.isNotBlank()) return category
        fromText(reason)?.let { return it }
        if (kind != Kind.SENT) fromText(payee)?.let { return it }
        return when (kind) {
            Kind.AIRTIME -> "Airtime & data"
            Kind.WITHDRAW -> "Cash"
            Kind.SENT -> "People"
            Kind.FULIZA_REPAY -> "Phone & loans"
            else -> "Other"
        }
    }
}
