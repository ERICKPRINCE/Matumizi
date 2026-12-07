package app.matumizi.core

/**
 * A small JSON reader and writer, just enough for the backup file. It is written here rather than taken
 * from the platform so it behaves the same everywhere, including in the unit tests.
 *
 * Reading gives back objects as `Map<String, Any?>`, arrays as `List<Any?>`, whole numbers as `Long`,
 * other numbers as `Double`, and text, `true`, `false` and `null` as themselves.
 */
object Json {
    class ParseException(message: String) : Exception(message)

    private const val MAX_DEPTH = 32

    fun parse(text: String): Any? {
        val reader = Reader(text)
        reader.skipSpace()
        val value = reader.readValue(0)
        reader.skipSpace()
        if (!reader.atEnd()) throw ParseException("Unexpected text after the end of the data")
        return value
    }

    /** Writes a value built from maps, lists, text, numbers, booleans and null. */
    fun write(value: Any?): String {
        val out = StringBuilder()
        writeTo(out, value)
        return out.toString()
    }

    private fun writeTo(out: StringBuilder, value: Any?) {
        when (value) {
            null -> out.append("null")
            is Boolean -> out.append(if (value) "true" else "false")
            is Int -> out.append(value)
            is Long -> out.append(value)
            is Double -> {
                require(value.isFinite()) { "JSON cannot hold $value" }
                out.append(value)
            }
            is String -> writeString(out, value)
            is Map<*, *> -> {
                out.append('{')
                var first = true
                for ((key, item) in value) {
                    if (!first) out.append(',')
                    first = false
                    writeString(out, key as String)
                    out.append(':')
                    writeTo(out, item)
                }
                out.append('}')
            }
            is List<*> -> {
                out.append('[')
                value.forEachIndexed { index, item ->
                    if (index > 0) out.append(',')
                    writeTo(out, item)
                }
                out.append(']')
            }
            else -> throw IllegalArgumentException("JSON cannot hold a ${value::class.simpleName}")
        }
    }

    private fun writeString(out: StringBuilder, text: String) {
        out.append('"')
        for (ch in text) {
            when {
                ch == '"' -> out.append("\\\"")
                ch == '\\' -> out.append("\\\\")
                ch == '\n' -> out.append("\\n")
                ch == '\r' -> out.append("\\r")
                ch == '\t' -> out.append("\\t")
                ch < ' ' -> out.append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                else -> out.append(ch)
            }
        }
        out.append('"')
    }

    private class Reader(private val s: String) {
        private var pos = 0

        fun atEnd(): Boolean = pos >= s.length

        fun skipSpace() {
            while (pos < s.length && (s[pos] == ' ' || s[pos] == '\n' || s[pos] == '\r' || s[pos] == '\t')) pos++
        }

        private fun peek(): Char {
            if (pos >= s.length) throw ParseException("The data ends too early")
            return s[pos]
        }

        private fun expect(ch: Char) {
            if (peek() != ch) throw ParseException("Expected '$ch' at position $pos")
            pos++
        }

        fun readValue(depth: Int): Any? {
            if (depth > MAX_DEPTH) throw ParseException("The data is nested too deeply")
            val c = peek()
            return when {
                c == '{' -> readObject(depth)
                c == '[' -> readArray(depth)
                c == '"' -> readString()
                c == 't' -> literal("true", true)
                c == 'f' -> literal("false", false)
                c == 'n' -> literal("null", null)
                c == '-' || c in '0'..'9' -> readNumber()
                else -> throw ParseException("Unexpected character '$c' at position $pos")
            }
        }

        private fun literal(word: String, value: Any?): Any? {
            if (!s.startsWith(word, pos)) throw ParseException("Unexpected text at position $pos")
            pos += word.length
            return value
        }

        private fun readObject(depth: Int): Map<String, Any?> {
            pos++ // the {
            val map = LinkedHashMap<String, Any?>()
            skipSpace()
            if (peek() == '}') {
                pos++
                return map
            }
            while (true) {
                skipSpace()
                if (peek() != '"') throw ParseException("Expected a name in quotes at position $pos")
                val key = readString()
                skipSpace()
                expect(':')
                skipSpace()
                map[key] = readValue(depth + 1)
                skipSpace()
                when (peek()) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> throw ParseException("Expected ',' or '}' at position $pos")
                }
            }
        }

        private fun readArray(depth: Int): List<Any?> {
            pos++ // the [
            val list = ArrayList<Any?>()
            skipSpace()
            if (peek() == ']') {
                pos++
                return list
            }
            while (true) {
                skipSpace()
                list.add(readValue(depth + 1))
                skipSpace()
                when (peek()) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> throw ParseException("Expected ',' or ']' at position $pos")
                }
            }
        }

        private fun readString(): String {
            pos++ // the opening quote
            val out = StringBuilder()
            while (true) {
                if (pos >= s.length) throw ParseException("A piece of text is not closed")
                val c = s[pos++]
                when {
                    c == '"' -> return out.toString()
                    c == '\\' -> out.append(readEscape())
                    c < ' ' -> throw ParseException("Unexpected line break or control character in text")
                    else -> out.append(c)
                }
            }
        }

        private fun readEscape(): Char {
            if (pos >= s.length) throw ParseException("A piece of text is not closed")
            return when (val e = s[pos++]) {
                '"' -> '"'
                '\\' -> '\\'
                '/' -> '/'
                'b' -> '\b'
                'f' -> '\u000C'
                'n' -> '\n'
                'r' -> '\r'
                't' -> '\t'
                'u' -> {
                    if (pos + 4 > s.length) throw ParseException("A \\u code is cut short")
                    val code = s.substring(pos, pos + 4).toIntOrNull(16)
                        ?: throw ParseException("A \\u code is not valid at position $pos")
                    pos += 4
                    code.toChar()
                }
                else -> throw ParseException("Unknown escape \\$e at position ${pos - 1}")
            }
        }

        private fun readNumber(): Any {
            val start = pos
            if (s[pos] == '-') pos++
            if (pos >= s.length || s[pos] !in '0'..'9') throw ParseException("Not a valid number at position $start")
            if (s[pos] == '0') pos++ else digits()
            var fractional = false
            if (pos < s.length && s[pos] == '.') {
                fractional = true
                pos++
                if (pos >= s.length || s[pos] !in '0'..'9') throw ParseException("Not a valid number at position $start")
                digits()
            }
            if (pos < s.length && (s[pos] == 'e' || s[pos] == 'E')) {
                fractional = true
                pos++
                if (pos < s.length && (s[pos] == '+' || s[pos] == '-')) pos++
                if (pos >= s.length || s[pos] !in '0'..'9') throw ParseException("Not a valid number at position $start")
                digits()
            }
            val text = s.substring(start, pos)
            if (!fractional) return text.toLongOrNull() ?: text.toDouble()
            return text.toDouble()
        }

        private fun digits() {
            while (pos < s.length && s[pos] in '0'..'9') pos++
        }
    }
}
