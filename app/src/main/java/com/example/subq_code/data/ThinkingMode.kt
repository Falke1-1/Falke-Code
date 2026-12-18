package com.example.subq_code.data

/** Режим ответа в панели ввода: Авто, Быстро или Глубокое мышление. */
enum class ThinkingMode(val id: String) {
    AUTO("auto"),
    FAST("fast"),
    DEEP("deep");

    companion object {
        fun fromId(id: String?): ThinkingMode =
            entries.firstOrNull { it.id == id?.trim()?.lowercase() } ?: AUTO
    }
}

/** Разрешённый профиль одного запроса: набор инструментов и глубина рассуждений. */
enum class RequestProfile(val reasoningEffort: String) {
    FAST("low"),
    DEEP("high")
}

/**
 * Классификатор режима Авто. Работает на обычных строковых проверках, без сети
 * и регулярных выражений на каждый токен: решение принимается меньше чем за 1 мс.
 */
object ThinkingModeClassifier {

    private val deepMarkers = listOf(
        "код", "code", "```", "файл", "file", "git", "проект", "project",
        "ошибк", "error", "exception", "stacktrace", "stack trace", "стек",
        "функци", "function", "класс", "class ", "compile", "компил",
        "gradle", "android", "kotlin", "java", "python", "javascript", "typescript",
        "xml", "json", "sql", "bash", "shell", "терминал", "terminal", "рефактор",
        "исправ", "debug", "api", "http", "base url", "docx", "xlsx", "pptx",
        "read_file", "write_file", "edit_file", "run_shell", "tool", "инструмент"
    )

    private val codeFilePattern = Regex(
        """(?:^|[\s"'`(])(?:[\w.-]+/)*[\w.-]+\.(?:kt|kts|java|py|js|ts|tsx|jsx|json|xml|gradle|md|txt|csv|sql|sh|bat|ps1|c|cpp|h|rs|go|swift|php|rb|html|css|yml|yaml|toml|ini|docx|xlsx|pptx|pdf)\b"""
    )

    fun resolve(
        mode: ThinkingMode,
        text: String,
        attachmentCount: Int = 0
    ): RequestProfile = when (mode) {
        ThinkingMode.FAST -> RequestProfile.FAST
        ThinkingMode.DEEP -> RequestProfile.DEEP
        ThinkingMode.AUTO -> if (needsDeep(text, attachmentCount)) {
            RequestProfile.DEEP
        } else {
            RequestProfile.FAST
        }
    }

    /** Авто: простой диалог и переводы идут в Быстро, код/файлы/Git/фото — в Глубокое. */
    fun needsDeep(text: String, attachmentCount: Int = 0): Boolean {
        if (attachmentCount > 0) return true
        val lower = text.lowercase()
        if (lower.isBlank()) return false
        if (deepMarkers.any { lower.contains(it) }) return true
        return codeFilePattern.containsMatchIn(lower)
    }
}

/** Решение на один запрос: что отправить модели помимо неизменного системного префикса. */
data class TurnPlan(
    val profile: RequestProfile,
    val sendTools: Boolean,
    val reasoningEffort: String
)

/**
 * Планировщик запроса. Меняет только набор инструментов и reasoning_effort:
 * системный промпт и история сообщений собираются отдельно и не зависят
 * от режима, поэтому префикс остаётся прежним для Prefix Cache.
 */
object TurnPlanner {
    fun plan(mode: ThinkingMode, text: String, attachmentCount: Int = 0): TurnPlan {
        val profile = ThinkingModeClassifier.resolve(mode, text, attachmentCount)
        return TurnPlan(
            profile = profile,
            sendTools = profile != RequestProfile.FAST,
            reasoningEffort = profile.reasoningEffort
        )
    }
}

/** 400 от провайдера на reasoning_effort: запрос повторяется без этого поля. */
object ReasoningEffortPolicy {
    fun isUnsupported(code: Int, message: String?): Boolean {
        if (code != 400) return false
        val text = message.orEmpty().lowercase()
        if ("reasoning_effort" in text) return true
        return "reasoning" in text &&
            listOf("unsupported", "not support", "does not support", "invalid", "unrecognized")
                .any { it in text }
    }
}

/** Офлайн OCR включается только при HTTP 400, где провайдер явно отверг изображение. */
object ImageFallbackPolicy {
    private val imageHints = listOf(
        "image", "image_url", "vision", "multimodal", "content type",
        "изображ", "картин", "фото"
    )
    private val unsupportedHints = listOf(
        "unsupported", "not support", "does not support", "invalid", "unknown",
        "не поддерж", "неподдерж", "некоррект"
    )

    fun shouldUseOcr(code: Int, message: String?): Boolean {
        if (code != 400) return false
        val text = message.orEmpty().lowercase()
        return imageHints.any { it in text } && unsupportedHints.any { it in text }
    }
}
