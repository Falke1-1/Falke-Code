package com.example.subq_code.ui

/**
 * Защита от зацикливания агента на одном и том же недоступном ресурсе.
 *
 * Ключ вызова — имя инструмента + нормализованные JSON-аргументы (порядок
 * ключей и пробелы не важны). После двух ошибок подряд повторный вызов
 * блокируется, а модели возвращается понятное объяснение.
 */
class ToolLoopGuard(
    private val maxConsecutiveFailures: Int = MAX_CONSECUTIVE_FAILURES
) {
    private val failures = mutableMapOf<String, Int>()

    fun key(name: String, arguments: String): String =
        "${name.trim().lowercase()}|${normalizeArguments(arguments)}"

    fun failureCount(name: String, arguments: String): Int =
        failures[key(name, arguments)] ?: 0

    fun isBlocked(name: String, arguments: String): Boolean =
        failureCount(name, arguments) >= maxConsecutiveFailures

    /**
     * Учитывает результат вызова. Возвращает true, если следующий такой же
     * вызов уже должен быть заблокирован.
     */
    fun record(name: String, arguments: String, result: String): Boolean {
        val callKey = key(name, arguments)
        if (isToolFailure(result)) {
            val count = (failures[callKey] ?: 0) + 1
            failures[callKey] = count
            return count >= maxConsecutiveFailures
        }
        failures.remove(callKey)
        return false
    }

    fun reset() = failures.clear()

    companion object {
        const val MAX_CONSECUTIVE_FAILURES = 2

        const val BLOCKED_MESSAGE =
            "ОШИБКА: Повторный вызов заблокирован (ссылка или ресурс недоступны). " +
                "Не пытайся открыть эту ссылку снова — решай задачу на основе уже имеющихся " +
                "данных и укажи в ответе, что внешняя ссылка не открылась."

        /** Ошибкой считаем результат, начинающийся с «Ошибка»/«Error» (в любом регистре). */
        fun isToolFailure(result: String): Boolean {
            val text = result.trimStart()
            return text.startsWith("Ошибка", ignoreCase = true) ||
                text.startsWith("Error", ignoreCase = true)
        }

        /** Стабильное представление аргументов: ключи объектов отсортированы, лишние пробелы убраны. */
        fun normalizeArguments(raw: String): String {
            val text = raw.trim()
            return runCatching { JsonCanonicalizer(text).canonical() }
                .getOrElse { text.replace(Regex("\\s+"), " ") }
        }
    }

    /** Минимальный канонизатор JSON без зависимости от org.json (работает и в JVM-тестах). */
    private class JsonCanonicalizer(private val text: String) {
        private var index = 0

        fun canonical(): String {
            val value = value()
            skipWhitespace()
            require(index == text.length) { "Лишние символы после JSON" }
            return value
        }

        private fun value(): String {
            skipWhitespace()
            require(index < text.length) { "Неожиданный конец JSON" }
            return when (val ch = text[index]) {
                '{' -> obj()
                '[' -> array()
                '"' -> string()
                't' -> literal("true", "true")
                'f' -> literal("false", "false")
                'n' -> literal("null", "null")
                '-', in '0'..'9' -> number()
                else -> throw IllegalArgumentException("Неожиданный символ $ch")
            }
        }

        private fun obj(): String {
            expect('{')
            skipWhitespace()
            val entries = mutableListOf<Pair<String, String>>()
            if (peek() == '}') {
                index++
                return "{}"
            }
            while (true) {
                skipWhitespace()
                val key = string()
                skipWhitespace()
                expect(':')
                val value = value()
                entries += key to value
                skipWhitespace()
                when (peek()) {
                    ',' -> index++
                    '}' -> { index++; break }
                    else -> throw IllegalArgumentException("Ожидалась , или }")
                }
            }
            return entries.sortedBy { it.first }
                .joinToString(",", "{", "}") { (key, value) -> "$key=$value" }
        }

        private fun array(): String {
            expect('[')
            skipWhitespace()
            if (peek() == ']') {
                index++
                return "[]"
            }
            val items = mutableListOf<String>()
            while (true) {
                items += value()
                skipWhitespace()
                when (peek()) {
                    ',' -> index++
                    ']' -> { index++; break }
                    else -> throw IllegalArgumentException("Ожидалась , или ]")
                }
            }
            return items.joinToString(",", "[", "]")
        }

        private fun string(): String {
            expect('"')
            val start = index
            var escaped = false
            while (index < text.length) {
                val ch = text[index]
                when {
                    escaped -> escaped = false
                    ch == '\\' -> escaped = true
                    ch == '"' -> {
                        index++
                        return text.substring(start, index)
                    }
                }
                index++
            }
            throw IllegalArgumentException("Незакрытая строка")
        }

        private fun number(): String {
            val start = index
            while (index < text.length && text[index] !in " \t\r\n,]}") index++
            return text.substring(start, index)
        }

        private fun literal(expected: String, value: String): String {
            require(text.startsWith(expected, index)) { "Ожидалось $expected" }
            index += expected.length
            return value
        }

        private fun expect(ch: Char) {
            skipWhitespace()
            require(index < text.length && text[index] == ch) { "Ожидался $ch" }
            index++
        }

        private fun peek(): Char {
            skipWhitespace()
            require(index < text.length) { "Неожиданный конец JSON" }
            return text[index]
        }

        private fun skipWhitespace() {
            while (index < text.length && text[index].isWhitespace()) index++
        }
    }
}
