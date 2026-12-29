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
        "read_file", "write_file", "edit_file", "run_shell", "tool", "инструмент",
        // Запуск/открытие приложений и работа с системой/файлами/Git/Termux
        // всегда требуют полного набора инструментов, а не лёгкого режима.
        "открой", "откры", "запуст", "приложени", "приложение",
        "open ", "launch", "start ", "run ", "app ", "system",
        "termux", "термукс", "систем", "устройств", "настройк",
        "файл", "папк", "диск", "usb", "otg", "shell", "команд",
        "git", "коммит", "commit", "ветк", "branch", "push", "pull", "clone", "клон",
        "pull request", "read_file", "write_file", "edit_file",
        "run_shell", "run_termux"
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

/** Какие схемы инструментов уходят провайдеру в этом запросе. */
enum class ToolScope {
    /** Никаких инструментов: финальный ответ по уже собранным данным. */
    NONE,

    /** Только интернет: web_search и fetch_url. Файловые, Git, shell и офисные схемы не отправляются. */
    LIGHT,

    /** Полный набор инструментов. */
    FULL;

    val sendsWebSearch: Boolean get() = this != NONE
}

/**
 * Инструменты Быстрого режима. Фото уходят обычным image_url в сообщении, поэтому
 * мультимодальность от набора инструментов не зависит.
 */
val LIGHT_TOOL_NAMES: Set<String> = linkedSetOf("web_search", "fetch_url")

/** Решение на один запрос: что отправить модели помимо неизменного системного префикса. */
data class TurnPlan(
    val profile: RequestProfile,
    val toolScope: ToolScope,
    val reasoningEffort: String,
    /** Сложность запроса от локального роутера: простая, средняя или крупная. */
    val complexity: QueryComplexity = QueryComplexity.SIMPLE
) {
    val sendTools: Boolean get() = toolScope != ToolScope.NONE
}

/**
 * Планировщик запроса. Меняет только набор инструментов и reasoning_effort:
 * системный промпт и история сообщений собираются отдельно и не зависят
 * от режима, поэтому префикс остаётся прежним для Prefix Cache.
 *
 * В режиме Авто глубина выбирается локальным классификатором сложности:
 * простой вопрос → reasoning_effort = none, средняя задача → medium,
 * крупная задача → high (глубокое планирование без повторов).
 */
object TurnPlanner {
    fun plan(mode: ThinkingMode, text: String, attachmentCount: Int = 0): TurnPlan {
        val complexity = AdaptiveReasoningRouter.classify(text, attachmentCount)
        val profile = when (mode) {
            ThinkingMode.FAST -> RequestProfile.FAST
            ThinkingMode.DEEP -> RequestProfile.DEEP
            ThinkingMode.AUTO -> if (complexity == QueryComplexity.SIMPLE) {
                RequestProfile.FAST
            } else {
                RequestProfile.DEEP
            }
        }
        val effort = when (mode) {
            // Явные режимы сохраняют контракт Быстро/Глубокое: low / high.
            ThinkingMode.FAST -> RequestProfile.FAST.reasoningEffort
            ThinkingMode.DEEP -> RequestProfile.DEEP.reasoningEffort
            ThinkingMode.AUTO -> when (complexity) {
                QueryComplexity.SIMPLE -> QueryComplexity.SIMPLE.reasoningEffort
                QueryComplexity.MEDIUM -> QueryComplexity.MEDIUM.reasoningEffort
                QueryComplexity.HEAVY -> QueryComplexity.HEAVY.reasoningEffort
            }
        }
        return TurnPlan(
            profile = profile,
            toolScope = if (profile == RequestProfile.FAST) ToolScope.LIGHT else ToolScope.FULL,
            reasoningEffort = effort,
            complexity = complexity
        )
    }
}

/**
 * Приписка в конец системного промпта: статичный префикс остаётся нетронутым,
 * поэтому запрос по-прежнему попадает в Prefix Cache. Сообщает модели, какие
 * инструменты реально переданы, и запрещает печатать сырые XML-теги вызова.
 */
object ThinkingModePrompt {
    private const val RAW_TAG_RULE =
        "НИКОГДА не выводи сырые XML/HTML-теги вызова инструментов (<web_search>, <query>, <tool_call>) " +
            "обычным текстом ответа: инструмент вызывается только штатным механизмом. Если в истории " +
            "диалога такие теги уже есть, их оставила другая модель — не повторяй их."

    fun instruction(scope: ToolScope, complexity: QueryComplexity? = null): String {
        val base = when (scope) {
            ToolScope.LIGHT ->
                "Режим Быстрый: сейчас доступны только web_search (поиск в интернете) и fetch_url " +
                    "(чтение сайта); файловые, Git, shell и офисные инструменты отключены. " +
                    "На просьбу поискать в интернете вызывай web_search. $RAW_TAG_RULE"

            ToolScope.FULL ->
                "Режим Глубокое мышление: доступен полный набор инструментов (файлы, Git, терминал, " +
                    "интернет, офис). $RAW_TAG_RULE"

            ToolScope.NONE ->
                "Инструменты в этом запросе недоступны: отвечай готовым текстом по уже полученным " +
                    "результатам. $RAW_TAG_RULE"
        }
        val style = complexity?.let { "\n" + AdaptiveReasoningRouter.promptInstruction(it) } ?: ""
        return base + style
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
