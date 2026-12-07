package app.matumizi.core

/** Finds payments from what the person types in the search box on Home. */
object Search {
    /**
     * True when every word typed appears somewhere in [fields]. Case and word order do not matter, and
     * a blank [query] matches everything. The fields are whatever text describes a payment: payee,
     * reason, category, receipt code, amount.
     */
    fun matches(query: String, fields: List<String>): Boolean {
        val words = query.lowercase().split(' ', '\t', '\n').filter { it.isNotEmpty() }
        if (words.isEmpty()) return true
        val haystack = fields.joinToString("\n").lowercase()
        return words.all { haystack.contains(it) }
    }
}
