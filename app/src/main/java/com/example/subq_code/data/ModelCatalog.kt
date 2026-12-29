package com.example.subq_code.data

enum class ModelCategory(val label: String) {
    CODE("Код"),
    CHAT("Общение / Быстрые")
}

const val CONTEXT_WINDOW_200K = 200_000
const val CONTEXT_WINDOW_128K = 128_000
const val CONTEXT_WINDOW_131K = 131_072
const val CONTEXT_WINDOW_262K = 262_144
const val CONTEXT_WINDOW_1M = 1_000_000
const val CONTEXT_WINDOW_4M = 4_000_000

/** Лимит контекста неизвестен: провайдер не прислал его в JSON, а в каталоге модели нет. */
const val UNKNOWN_CONTEXT_WINDOW = 0
const val DEFAULT_CONTEXT_WINDOW = UNKNOWN_CONTEXT_WINDOW

data class ModelOption(
    val id: String,
    val label: String,
    val description: String,
    val category: ModelCategory,
    val contextWindow: Int = UNKNOWN_CONTEXT_WINDOW,
    /** Модель принимает изображения (vision / multimodal). */
    val vision: Boolean = false
)

/**
 * Проверенный каталог моделей с реальными лимитами контекста. Список с API
 * (/v1/models) дополняет его и приносит точные значения, каталог доступен офлайн.
 */
object ModelCatalog {

    /**
     * SubQ (Subquadratic): актуальная линейка Savant с 4M контекстом.
     * subq-savant-1.5 — модель по умолчанию для провайдера SubQ.
     */
    private val subq = listOf(
        ModelOption(
            "subq-savant-1.5",
            "SubQ Savant 1.5",
            "Флагман · код и рассуждения",
            ModelCategory.CODE,
            contextWindow = CONTEXT_WINDOW_4M
        ),
        ModelOption(
            "subq-savant-latest",
            "SubQ Savant Latest",
            "Всегда актуальная версия Savant",
            ModelCategory.CODE,
            contextWindow = CONTEXT_WINDOW_4M
        ),
        ModelOption(
            "subq-savant-1.4",
            "SubQ Savant 1.4",
            "Предыдущее поколение Savant",
            ModelCategory.CODE,
            contextWindow = CONTEXT_WINDOW_4M
        )
    )

    private val general = listOf(
        ModelOption(
            "deepseek/deepseek-v4.1-flash-1017",
            "DeepSeek V4.1 Flash",
            "Быстрая универсальная",
            ModelCategory.CHAT,
            contextWindow = CONTEXT_WINDOW_1M
        ),
        ModelOption(
            "deepseek/deepseek-chat",
            "DeepSeek Chat",
            "Общение и тексты",
            ModelCategory.CHAT,
            contextWindow = CONTEXT_WINDOW_128K
        ),
        ModelOption(
            "deepseek/deepseek-reasoner",
            "DeepSeek Reasoner",
            "Глубокие рассуждения",
            ModelCategory.CODE,
            contextWindow = CONTEXT_WINDOW_128K
        ),
        ModelOption(
            "qwen/qwen-max",
            "Qwen Max",
            "Флагман Qwen",
            ModelCategory.CODE,
            contextWindow = CONTEXT_WINDOW_262K
        ),
        ModelOption(
            "qwen/qwen-plus",
            "Qwen Plus",
            "Баланс скорости и качества",
            ModelCategory.CHAT,
            contextWindow = CONTEXT_WINDOW_262K
        ),
        ModelOption(
            "qwen/qwen2.5-coder-32b-instruct",
            "Qwen 2.5 Coder 32B",
            "Специализация на коде",
            ModelCategory.CODE,
            contextWindow = CONTEXT_WINDOW_131K
        ),
        ModelOption(
            "qwen/qwen-turbo",
            "Qwen Turbo",
            "Самая лёгкая и быстрая",
            ModelCategory.CHAT,
            contextWindow = CONTEXT_WINDOW_1M
        ),
        ModelOption(
            "moonshotai/kimi-k2",
            "Kimi K2",
            "Мощная универсальная",
            ModelCategory.CODE,
            contextWindow = CONTEXT_WINDOW_262K
        ),
        ModelOption(
            "moonshotai/kimi-k2-instruct",
            "Kimi K2 Instruct",
            "Инструкции и код",
            ModelCategory.CODE,
            contextWindow = CONTEXT_WINDOW_262K
        ),
        ModelOption(
            "moonshotai/moonshot-v1-auto",
            "Moonshot v1 Auto",
            "Автовыбор под задачу",
            ModelCategory.CHAT,
            contextWindow = CONTEXT_WINDOW_128K
        )
    )

    /** Старые быстрые модели SubQ, убранные из актуальной линейки: чистятся из кэша. */
    val LEGACY_SUBQ_MODEL_IDS = setOf("subq-savant-1.4-fast", "subq-chat")

    /** Мёртвые :free ID прошлых версий: при загрузке мягко заменяются на openrouter/free. */
    val LEGACY_OPENROUTER_FREE_IDS = setOf(
        "deepseek/deepseek-r1:free",
        "qwen/qwen-2.5-coder-32b-instruct:free",
        "meta-llama/llama-3.3-70b-instruct:free",
        "google/gemini-2.0-flash-exp:free"
    )

    /**
     * OpenRouter: вечный бесплатный роутер первым, актуальные бесплатные модели
     * подтягиваются из /v1/models динамически, ниже популярные платные и любой
     * свой ID вручную. Устаревшие :free ID в коде не зашиты.
     */
    private val openRouter = listOf(
        ModelOption(
            "openrouter/free",
            "OpenRouter Free · авто",
            "Автовыбор доступной бесплатной модели",
            ModelCategory.CHAT
        ),
        ModelOption(
            "anthropic/claude-sonnet-4",
            "Claude Sonnet 4",
            "Платно · сильный код",
            ModelCategory.CODE,
            contextWindow = CONTEXT_WINDOW_200K,
            vision = true
        ),
        ModelOption(
            "openai/gpt-4o",
            "GPT-4o",
            "Платно · мультимодальная",
            ModelCategory.CHAT,
            contextWindow = CONTEXT_WINDOW_128K,
            vision = true
        ),
        ModelOption(
            "deepseek/deepseek-chat",
            "DeepSeek Chat",
            "Платно · дешёвая",
            ModelCategory.CHAT,
            contextWindow = CONTEXT_WINDOW_128K
        )
    )

    /** RouterAI: реальные модели каталога routerai.ru (резервный пресет до GET /models). */
    private val routerAi = listOf(
        ModelOption(
            "deepseek/deepseek-v4.1-flash-1214",
            "DeepSeek V4.1 Flash",
            "Быстрая универсальная",
            ModelCategory.CHAT,
            contextWindow = CONTEXT_WINDOW_1M
        ),
        ModelOption(
            "openai/gpt-4o-mini",
            "GPT-4o mini",
            "Лёгкая и быстрая",
            ModelCategory.CHAT,
            contextWindow = CONTEXT_WINDOW_128K
        ),
        ModelOption(
            "anthropic/claude-sonnet-4.5",
            "Claude Sonnet 4.5",
            "Код и рассуждения",
            ModelCategory.CODE,
            contextWindow = CONTEXT_WINDOW_200K
        )
    )

    fun forProvider(provider: ProviderProfile): List<ModelOption> = when (provider) {
        ProviderProfile.SUBQ -> subq
        ProviderProfile.OPENROUTER -> openRouter
        ProviderProfile.POLZA, ProviderProfile.CUSTOM -> general
        ProviderProfile.ROUTERAI -> routerAi
        ProviderProfile.KOSAREVA -> KosarevaCloud.STARTER_MODELS
    }

    /**
     * Признаки мультимодальной модели в id. Каталог не знает всех моделей
     * провайдера, поэтому список с /models проверяется этой же эвристикой.
     */
    private val visionMarkers = listOf(
        "vision", "-vl", "vl-", "/vl", "qwen-vl", "qwen2.5-vl", "qwen3-vl",
        "gemini", "gpt-4o", "gpt-4.1", "gpt-5", "claude-3", "claude-4",
        "claude-sonnet", "claude-opus", "pixtral", "llava", "internvl",
        "minicpm-v", "glm-4v", "qvq", "omni", "maverick", "llama-4",
        "phi-4-multimodal", "moondream", "deepseek-vl"
    )

    /** Может ли модель принимать изображения: флаг каталога или известное имя. */
    fun supportsVision(provider: ProviderProfile, id: String): Boolean =
        find(provider, id)?.vision == true || isVisionModelId(id)

    fun isVisionModelId(id: String): Boolean {
        val lower = id.lowercase()
        return visionMarkers.any { lower.contains(it) }
    }

    /**
     * Все vision-модели из списка id (живой /models, кэш или каталог), кроме
     * текущей текстовой модели. Порядок списка сохраняется: провайдер сам
     * решает, какая модель у него основная.
     */
    fun visionModels(
        provider: ProviderProfile,
        available: List<String>,
        exclude: String = ""
    ): List<String> = available
        .map { it.trim() }
        .filter { it.isNotEmpty() && it != exclude }
        .distinct()
        .filter { supportsVision(provider, it) }

    /**
     * Первая доступная vision-модель для разбора фото, когда выбрана текстовая
     * модель: сначала из живого списка /models, затем из офлайн-каталога.
     */
    fun firstVisionModel(provider: ProviderProfile, available: List<String>): String? =
        visionModels(provider, available + forProvider(provider).map { it.id }).firstOrNull()

    /**
     * Лимит контекста модели: значение каталога, иначе эвристика по семейству
     * (Gemini/Claude/DeepSeek/Qwen), иначе [UNKNOWN_CONTEXT_WINDOW] («Авто»).
     */
    fun contextWindowFor(provider: ProviderProfile, id: String): Int {
        find(provider, id)?.contextWindow?.takeIf { it > 0 }?.let { return it }
        return heuristicContextWindow(id)
    }

    fun heuristicContextWindow(id: String): Int {
        val lower = id.lowercase()
        return when {
            "subq-savant" in lower -> CONTEXT_WINDOW_4M
            "gemini" in lower -> CONTEXT_WINDOW_1M
            "claude" in lower -> CONTEXT_WINDOW_200K
            "deepseek-v4" in lower -> CONTEXT_WINDOW_1M
            "deepseek" in lower -> CONTEXT_WINDOW_128K
            "qwen" in lower && "coder" in lower -> CONTEXT_WINDOW_131K
            "qwen" in lower -> CONTEXT_WINDOW_262K
            "kimi" in lower -> CONTEXT_WINDOW_262K
            "moonshot" in lower -> CONTEXT_WINDOW_128K
            else -> UNKNOWN_CONTEXT_WINDOW
        }
    }

    fun find(provider: ProviderProfile, id: String): ModelOption? =
        forProvider(provider).firstOrNull { it.id == id }

    /** Опция модели с реальным лимитом из API ([contextWindow]), если он известен. */
    fun toOption(
        provider: ProviderProfile,
        id: String,
        contextWindow: Int = UNKNOWN_CONTEXT_WINDOW
    ): ModelOption {
        val known = find(provider, id)
        val limit = contextWindow.takeIf { it > 0 }
            ?: known?.contextWindow?.takeIf { it > 0 }
            ?: heuristicContextWindow(id)
        return known?.copy(contextWindow = limit) ?: ModelOption(
            id = id,
            label = id.substringAfterLast('/').ifBlank { id },
            description = id,
            category = ModelCategory.CHAT,
            contextWindow = limit
        )
    }
}
