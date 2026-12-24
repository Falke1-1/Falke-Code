package com.example.subq_code.data

/**
 * Нестандартные модели (сторонний шлюз deepseek-v4.1-flash и подобные) иногда
 * печатают вызов поиска сырым XML вместо штатного JSON tool_calls:
 *
 *     <web_search>query: DeepSeek V4.1 Flash</web_search>
 *     <web_search"><query>DeepSeek V4.1 Flash</query></web_search>
 *
 * Парсер вынимает запросы, чтобы клиент выполнил их настоящим инструментом
 * web_search, и вырезает теги из текста ответа: пользователь не должен видеть
 * сырой XML в пузыре.
 */
object WebSearchTagParser {

    data class Parsed(val text: String, val queries: List<String>)

    private const val OPEN_TAG = "<web_search"
    private const val TOOL_CALL_TAG = "<tool_call"

    private val blockRegex = Regex(
        """<\s*web_search\s*"?\s*>(.*?)<\s*/\s*web_search\s*>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val queryTagRegex = Regex(
        """<\s*query\s*>(.*?)<\s*/\s*query\s*>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val queryLineRegex = Regex("""(?im)^\s*query\s*:\s*(.+)$""")
    private val toolCallTagRegex = Regex("""<\s*/?\s*tool_call[^>]*>""", RegexOption.IGNORE_CASE)

    /** Текст без тегов и найденные запросы в порядке появления, без повторов. */
    fun parse(raw: String): Parsed {
        if (raw.isEmpty()) return Parsed("", emptyList())
        // Обычный текст без '<' не прогоняем через регэкспы на каждом SSE-чанке.
        if (raw.indexOf('<') < 0) return Parsed(raw, emptyList())
        val queries = mutableListOf<String>()
        var text = blockRegex.replace(raw) { match ->
            extractQuery(match.groupValues[1])?.let(queries::add)
            ""
        }
        // Незакрытый блок (поток оборвался или тег битый): запрос всё равно вынимаем.
        val open = text.indexOf(OPEN_TAG, ignoreCase = true)
        if (open >= 0) {
            val tail = text.substring(open)
            extractQuery(tail.substringAfter('>', ""))?.let(queries::add)
            text = text.substring(0, open)
        }
        text = toolCallTagRegex.replace(text, "")
        return Parsed(
            text = text,
            queries = queries.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }
        )
    }

    /** Текст для живого стрима: без завершённых блоков и без недописанного открывающего тега. */
    fun stripForDisplay(raw: String): String {
        if (raw.indexOf('<') < 0) return raw
        var text = parse(raw).text
        val lastOpen = text.lastIndexOf('<')
        if (lastOpen >= 0) {
            val tail = text.substring(lastOpen).lowercase()
            if (OPEN_TAG.startsWith(tail) || TOOL_CALL_TAG.startsWith(tail)) {
                text = text.substring(0, lastOpen)
            }
        }
        return text
    }

    /** Только очистка: история диалога не должна подсказывать модели сырой XML. */
    fun stripOnly(raw: String): String = parse(raw).text

    private fun extractQuery(inner: String): String? {
        queryTagRegex.find(inner)?.let { return it.groupValues[1] }
        queryLineRegex.find(inner)?.let { return it.groupValues[1] }
        val trimmed = inner.trim().removePrefix("query:").trim()
        return trimmed.takeIf { it.isNotEmpty() && !it.contains('<') }
    }
}
