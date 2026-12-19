package com.example.subq_code.ui

import java.security.MessageDigest

/** Один вызов инструмента в скользящем окне Loop Guard. */
data class LoopGuardEntry(
    val toolName: String,
    val argsHash: String,
    val errorSignature: String? = null
)

enum class LoopGuardReason { REPEATED_ARGS, REPEATED_ERROR }

/** Решение Loop Guard: продолжать или мягко приостановить агента. */
sealed class LoopGuardDecision {
    data object Continue : LoopGuardDecision()

    data class Pause(
        val reason: LoopGuardReason,
        val toolName: String,
        val errorText: String
    ) : LoopGuardDecision()
}

/**
 * Защита от зацикливания агента на одном и том же недоступном ресурсе.
 *
 * Ключ вызова — имя инструмента + нормализованные JSON-аргументы (порядок
 * ключей и пробелы не важны). После двух ошибок подряд повторный вызов
 * блокируется, а модели возвращается понятное объяснение.
 *
 * С v3.9.0 дополнительно ведётся скользящее окно последних вызовов хода:
 * одинаковый инструмент с одинаковыми аргументами (SHA-256 канонического JSON)
 * или одинаковая ошибка три раза подряд автоматически приостанавливают агента.
 */
class ToolLoopGuard(
    private val maxConsecutiveFailures: Int = MAX_CONSECUTIVE_FAILURES
) {
    private val failures = mutableMapOf<String, Int>()
    private val window = ArrayDeque<LoopGuardEntry>()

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

    fun reset() {
        failures.clear()
        window.clear()
    }

    /** Последние вызовы хода (не больше WINDOW_SIZE), старые первыми. */
    fun window(): List<LoopGuardEntry> = window.toList()

    /**
     * Регистрирует вызов в окне и решает, не пора ли приостановить агента.
     * Старая блокировка по счётчику ошибок продолжает работать отдельно.
     */
    fun observe(name: String, arguments: String, result: String): LoopGuardDecision {
        val entry = LoopGuardEntry(
            toolName = name.trim().lowercase(),
            argsHash = sha256(normalizeArguments(arguments)),
            errorSignature = if (isToolFailure(result)) errorSignature(result) else null
        )
        window.addLast(entry)
        while (window.size > WINDOW_SIZE) window.removeFirst()

        val lastThree = window.toList().takeLast(PAUSE_AFTER)
        if (lastThree.size == PAUSE_AFTER &&
            lastThree.all { it.toolName == entry.toolName && it.argsHash == entry.argsHash }
        ) {
            return LoopGuardDecision.Pause(
                reason = LoopGuardReason.REPEATED_ARGS,
                toolName = entry.toolName,
                errorText = result.trim()
            )
        }
        val signature = entry.errorSignature
        if (signature != null &&
            lastThree.size == PAUSE_AFTER &&
            lastThree.all { it.errorSignature == signature }
        ) {
            return LoopGuardDecision.Pause(
                reason = LoopGuardReason.REPEATED_ERROR,
                toolName = entry.toolName,
                errorText = result.trim()
            )
        }
        return LoopGuardDecision.Continue
    }

    companion object {
        const val MAX_CONSECUTIVE_FAILURES = 2

        /** Окно последних вызовов хода и порог одинаковых повторов для паузы. */
        const val WINDOW_SIZE = 5
        const val PAUSE_AFTER = 3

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

        /** Подпись ошибки: первая непустая строка без лишних пробелов, в нижнем регистре. */
        fun errorSignature(result: String): String =
            result.lineSequence()
                .map { it.trim() }
                .firstOrNull { it.isNotEmpty() }
                .orEmpty()
                .replace(Regex("\\s+"), " ")
                .lowercase()

        fun sha256(text: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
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
