package io.github.patrikstar.plaza.designtokens.json

/**
 * Minimal JSON reader for token files.
 *
 * Why not kotlinx.serialization / Gson? build-logic is on the classpath of every Gradle build script;
 * each extra dependency slows configuration and risks version clashes with other plugins.
 * Token files are small and strict, so ~150 lines of tested code are the cheaper option here.
 */
sealed interface JsonValue {
    data class Obj(val members: Map<String, JsonValue>) : JsonValue
    data class Arr(val items: List<JsonValue>) : JsonValue
    data class Str(val value: String) : JsonValue
    data class Num(val value: Double) : JsonValue
    data class Bool(val value: Boolean) : JsonValue
    data object Null : JsonValue
}

class JsonParseException(message: String) : RuntimeException(message)

object Json {
    fun parse(text: String, sourceName: String = "<json>"): JsonValue {
        val reader = Reader(text, sourceName)
        val value = reader.readValue()
        reader.skipWhitespace()
        if (!reader.isAtEnd()) reader.fail("Unexpected trailing content")
        return value
    }

    private class Reader(private val text: String, private val sourceName: String) {
        private var pos = 0

        fun isAtEnd(): Boolean = pos >= text.length

        fun fail(message: String): Nothing {
            val line = text.substring(0, pos.coerceAtMost(text.length)).count { it == '\n' } + 1
            throw JsonParseException("$sourceName:$line: $message")
        }

        fun skipWhitespace() {
            while (!isAtEnd() && text[pos].isWhitespace()) pos++
        }

        fun readValue(): JsonValue {
            skipWhitespace()
            if (isAtEnd()) fail("Unexpected end of input")
            return when (val c = text[pos]) {
                '{' -> readObject()
                '[' -> readArray()
                '"' -> JsonValue.Str(readString())
                't' -> readLiteral("true", JsonValue.Bool(true))
                'f' -> readLiteral("false", JsonValue.Bool(false))
                'n' -> readLiteral("null", JsonValue.Null)
                else -> if (c == '-' || c.isDigit()) readNumber() else fail("Unexpected character '$c'")
            }
        }

        private fun readObject(): JsonValue.Obj {
            expect('{')
            val members = LinkedHashMap<String, JsonValue>()
            skipWhitespace()
            if (peek() == '}') {
                pos++
                return JsonValue.Obj(members)
            }
            while (true) {
                skipWhitespace()
                if (peek() != '"') fail("Expected a quoted key")
                val key = readString()
                if (key in members) fail("Duplicate key '$key'")
                skipWhitespace()
                expect(':')
                members[key] = readValue()
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return JsonValue.Obj(members)
                    }
                    else -> fail("Expected ',' or '}'")
                }
            }
        }

        private fun readArray(): JsonValue.Arr {
            expect('[')
            val items = ArrayList<JsonValue>()
            skipWhitespace()
            if (peek() == ']') {
                pos++
                return JsonValue.Arr(items)
            }
            while (true) {
                items += readValue()
                skipWhitespace()
                when (peek()) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return JsonValue.Arr(items)
                    }
                    else -> fail("Expected ',' or ']'")
                }
            }
        }

        private fun readString(): String {
            expect('"')
            val sb = StringBuilder()
            while (true) {
                if (isAtEnd()) fail("Unterminated string")
                when (val c = text[pos++]) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (isAtEnd()) fail("Unterminated escape")
                        when (val e = text[pos++]) {
                            '"', '\\', '/' -> sb.append(e)
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > text.length) fail("Invalid unicode escape")
                                sb.append(text.substring(pos, pos + 4).toInt(16).toChar())
                                pos += 4
                            }
                            else -> fail("Invalid escape '\\$e'")
                        }
                    }
                    else -> sb.append(c)
                }
            }
        }

        private fun readNumber(): JsonValue.Num {
            val start = pos
            if (peek() == '-') pos++
            while (!isAtEnd() && (text[pos].isDigit() || text[pos] in ".eE+-")) pos++
            val raw = text.substring(start, pos)
            return JsonValue.Num(raw.toDoubleOrNull() ?: fail("Invalid number '$raw'"))
        }

        private fun readLiteral(literal: String, value: JsonValue): JsonValue {
            if (!text.startsWith(literal, pos)) fail("Invalid literal")
            pos += literal.length
            return value
        }

        private fun peek(): Char = if (isAtEnd()) fail("Unexpected end of input") else text[pos]

        private fun expect(c: Char) {
            if (peek() != c) fail("Expected '$c'")
            pos++
        }
    }
}
