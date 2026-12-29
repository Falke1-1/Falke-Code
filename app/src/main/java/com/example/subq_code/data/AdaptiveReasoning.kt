package com.example.subq_code.data

/**
 * Сложность запроса для адаптивного выбора глубины рассуждений.
 *
 * - [SIMPLE] — простой вопрос или болтовня: тяжёлое мышление отключается (reasoning_effort = none).
 * - [MEDIUM] — точечная правка, разбор кода: умеренное рассуждение (medium).
 * - [HEAVY] — создание приложения/сайта/проекта, крупный рефакторинг: глубокое планирование (high),
 *   но тезисно и структурированно, без цикличных повторов.
 */
enum class QueryComplexity(
    val id: String,
    val label: String,
    val reasoningEffort: String
) {
    SIMPLE("simple", "Простой вопрос", "none"),
    MEDIUM("medium", "Средняя задача", "medium"),
    HEAVY("heavy", "Крупная задача", "high");

    companion object {
        fun fromId(id: String?): QueryComplexity =
            entries.firstOrNull { it.id == id?.trim()?.lowercase() } ?: SIMPLE
    }
}

/**
 * Локальный роутер сложности запроса перед вызовом LLM.
 * Работает на обычных строковых проверках, без сети и без тяжёлых регулярок,
 * поэтому решение принимается заметно быстрее, чем за 1 мс.
 */
object AdaptiveReasoningRouter {

    /**
     * Крупные задачи: создание приложения, сайта, проекта, крупный рефакторинг.
     * Именно они включают глубокий режим планирования.
     */
    private val heavyPhrases = listOf(
        "собери приложение", "собери мне приложение", "собери сайт", "собери проект",
        "сделай сайт", "сделай приложение", "сделай проект",
        "создай проект", "создай приложение", "создай сайт",
        "создай сервис", "создай бота", "создай игру",
        "сделай бота", "сделай игру", "сделай сервис",
        "разработай", "полноценн", "с нуля", "с ноля",
        "архитектур", "рефактор", "перепиши проект", "многостраничн",
        "веб-приложени", "веб приложени", "android приложени", "android-приложени",
        "микросервис", "полный проект", "целый проект"
    )

    /** Средние задачи: точечные правки, работа с кодом и файлами. */
    private val mediumPhrases = listOf(
        "исправ", "почини", "добавь", "удали", "переимен", "вынеси",
        "объясни код", "ревью", "review", "разбери код", "оптимиз",
        "напиши функцию", "напиши класс", "напиши скрипт", "напиши тест",
        "сделай коммит", "сделай git", "прочитай файл", "измени файл",
        "допиши", "доработай", "добавь тест", "почини баг"
    )

    private val filePattern = Regex(
        """(?:^|[\s"'`(])(?:[\w.-]+/)*[\w.-]+\.(?:kt|kts|java|py|js|ts|tsx|jsx|json|xml|gradle|md|txt|csv|sql|sh|bat|ps1|c|cpp|h|rs|go|swift|php|rb|html|css|yml|yaml|toml|ini|docx|xlsx|pptx|pdf)\b"""
    )

    /** Является ли запрос крупной задачей (глубокое планирование). */
    fun isBigTask(text: String): Boolean {
        val lower = text.trim().lowercase()
        if (lower.isEmpty()) return false
        return heavyPhrases.any { lower.contains(it) }
    }

    /**
     * Классификация запроса: простой вопрос, средняя задача или крупная задача.
     * Вложения всегда поднимают сложность минимум до средней.
     */
    fun classify(text: String, attachmentCount: Int = 0): QueryComplexity {
        val trimmed = text.trim()
        val lower = trimmed.lowercase()
        if (lower.isEmpty()) {
            return if (attachmentCount > 0) QueryComplexity.MEDIUM else QueryComplexity.SIMPLE
        }
        if (isBigTask(trimmed)) return QueryComplexity.HEAVY
        if (attachmentCount > 0) return QueryComplexity.MEDIUM
        if (mediumPhrases.any { lower.contains(it) }) return QueryComplexity.MEDIUM
        if (filePattern.containsMatchIn(lower)) return QueryComplexity.MEDIUM
        if (ThinkingModeClassifier.needsDeep(trimmed, attachmentCount)) return QueryComplexity.MEDIUM
        return QueryComplexity.SIMPLE
    }

    /** Значение reasoning_effort для провайдера под данную сложность. */
    fun reasoningEffort(complexity: QueryComplexity): String = complexity.reasoningEffort

    /** Короткая приписка к системному промпту под выбранную сложность. */
    fun promptInstruction(complexity: QueryComplexity): String = when (complexity) {
        QueryComplexity.SIMPLE ->
            "Режим простого ответа: отвечай сразу и прямо, без длинных рассуждений и пересказа своих мыслей."
        QueryComplexity.MEDIUM ->
            "Режим средней задачи: рассуждай умеренно и по делу. Запрещены длинные самоповторы и вода — " +
                "только конкретные шаги, правки и выводы."
        QueryComplexity.HEAVY ->
            "Режим глубокого планирования: сначала продумай архитектуру, зависимости, подводные камни и " +
                "граничные случаи, затем действуй. Мысли тезисно и структурированно, без цикличных повторов " +
                "и без воды."
    }
}
