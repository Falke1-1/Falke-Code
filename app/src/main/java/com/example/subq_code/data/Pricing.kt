package com.example.subq_code.data

/**
 * Тариф модели в долларах США за 1M токенов. Схема повторяет OpenCode/models.dev:
 * отдельные ставки на input, output, cache read и cache write. Prefix Cache
 * читается дешевле обычного ввода, а запись в кэш — дороже.
 */
data class ModelPricing(
    val inputPerMillion: Double = 0.0,
    val outputPerMillion: Double = 0.0,
    val cacheReadPerMillion: Double = 0.0,
    val cacheWritePerMillion: Double = 0.0,
    val free: Boolean = false
)

/** Пользовательский тариф и курс валюты из настроек (хранится в SharedPreferences). */
data class PricingSettings(
    val useCustom: Boolean = false,
    val inputPerMillion: Double = 0.5,
    val outputPerMillion: Double = 1.5,
    val cacheReadPerMillion: Double = 0.05,
    val cacheWritePerMillion: Double = 0.6,
    val usdRubRate: Double = 90.0
) {
    fun toPricing(): ModelPricing = ModelPricing(
        inputPerMillion = inputPerMillion.coerceAtLeast(0.0),
        outputPerMillion = outputPerMillion.coerceAtLeast(0.0),
        cacheReadPerMillion = cacheReadPerMillion.coerceAtLeast(0.0),
        cacheWritePerMillion = cacheWritePerMillion.coerceAtLeast(0.0)
    )
}

/** Разложенная по статьям стоимость одного запроса или чата. */
data class CostLine(
    val inputUsd: Double = 0.0,
    val cacheReadUsd: Double = 0.0,
    val cacheWriteUsd: Double = 0.0,
    val outputUsd: Double = 0.0,
    /** Точная стоимость от провайдера (usage.cost): приоритетнее расчёта по ставкам. */
    val apiUsd: Double = 0.0,
    /** Сколько сэкономил Prefix Cache против обычной ставки ввода. */
    val savedUsd: Double = 0.0
) {
    val totalUsd: Double get() = apiUsd + inputUsd + cacheReadUsd + cacheWriteUsd + outputUsd
    val fromApi: Boolean get() = apiUsd > 0.0

    operator fun plus(other: CostLine): CostLine = CostLine(
        inputUsd = inputUsd + other.inputUsd,
        cacheReadUsd = cacheReadUsd + other.cacheReadUsd,
        cacheWriteUsd = cacheWriteUsd + other.cacheWriteUsd,
        outputUsd = outputUsd + other.outputUsd,
        apiUsd = apiUsd + other.apiUsd,
        savedUsd = savedUsd + other.savedUsd
    )
}

/**
 * Каталог тарифов. Ставки в USD за 1M токенов; значения можно переопределить
 * своим тарифом в «Расход и время». subq-savant-1.4 и subq-chat входят в
 * бесплатный тестовый тариф SubQ ($0.00), остальные модели считаются по ставкам.
 */
/**
 * Бесплатная ли модель: ID с суффиксом :free или явно нулевые цены ввода и вывода
 * из /v1/models (провайдер прислал pricing, но оба тарифа 0).
 */
fun isFreeModel(id: String, pricing: ModelPricing?): Boolean {
    val lower = id.lowercase()
    // :free-слоты и вечный роутер openrouter/free.
    if (lower.endsWith(":free") || lower.endsWith("/free")) return true
    if (pricing == null) return false
    return pricing.inputPerMillion == 0.0 && pricing.outputPerMillion == 0.0
}

/**
 * Годится ли модель для чата: в каталоге OpenRouter есть бесплатные аудио-,
 * TTS- и image-модели, которые не примут /chat/completions.
 */
fun isChatCapableModel(id: String): Boolean {
    val lower = id.lowercase()
    val excluded = listOf(
        "lyria", "whisper", "tts", "embed", "dall-e", "stable-diffusion",
        "sora", "veo", "image", "audio", "moderation"
    )
    return excluded.none { lower.contains(it) }
}

object PricingCatalog {

    fun pricingFor(
        providerId: String,
        model: String,
        settings: PricingSettings = PricingSettings(),
        /** Цены из /v1/models, кэшированные по "$providerId|$model": приоритет 2. */
        apiPricing: Map<String, ModelPricing> = emptyMap()
    ): ModelPricing {
        apiPricing["${providerId.trim()}|${model.trim()}"]
            ?.takeIf { it.inputPerMillion > 0 || it.outputPerMillion > 0 }
            ?.let { return it }
        if (settings.useCustom) return settings.toPricing()
        val id = model.lowercase().trim()
        // Приоритет 3: локальные тарифы SubQ (обновляются вручную).
        if (id.startsWith("subq-snap")) return ModelPricing(0.02, 0.0, 0.002, 0.02)
        if (id.startsWith("subq-savant-1.4")) return ModelPricing(0.05, 0.25, 0.005, 0.05)
        if (id == "subq-chat") return ModelPricing(free = true)
        return when {
            "deepseek-v4.1-flash" in id -> ModelPricing(0.20, 0.80, 0.02, 0.25)
            "deepseek-reasoner" in id || "deepseek-r" in id -> ModelPricing(0.55, 2.19, 0.055, 0.69)
            "deepseek-chat" in id || "deepseek" in id -> ModelPricing(0.27, 1.10, 0.027, 0.34)
            "qwen-max" in id -> ModelPricing(1.60, 6.40, 0.16, 2.00)
            "qwen-plus" in id -> ModelPricing(0.40, 1.20, 0.04, 0.50)
            "qwen-turbo" in id -> ModelPricing(0.05, 0.20, 0.005, 0.06)
            "qwen" in id && "coder" in id -> ModelPricing(0.30, 1.20, 0.03, 0.38)
            "qwen" in id -> ModelPricing(0.40, 1.20, 0.04, 0.50)
            "kimi-k2" in id -> ModelPricing(0.60, 2.50, 0.06, 0.75)
            "moonshot" in id -> ModelPricing(1.00, 3.00, 0.10, 1.25)
            "claude" in id -> ModelPricing(3.00, 15.00, 0.30, 3.75)
            "gpt-4o" in id -> ModelPricing(2.50, 10.00, 1.25, 3.13)
            "gpt-4.1" in id -> ModelPricing(2.00, 8.00, 0.50, 2.50)
            "gpt-5" in id -> ModelPricing(1.25, 10.00, 0.125, 1.56)
            "gemini" in id -> ModelPricing(0.30, 2.50, 0.075, 0.38)
            "mistral" in id -> ModelPricing(0.40, 2.00, 0.04, 0.50)
            // Неизвестный провайдер/модель: осторожная средняя ставка, её видно и можно заменить.
            else -> ModelPricing(0.50, 1.50, 0.05, 0.60)
        }
    }

    fun pricingFor(
        sample: TelemetrySample,
        settings: PricingSettings,
        apiPricing: Map<String, ModelPricing> = emptyMap()
    ): ModelPricing = pricingFor(sample.providerId, sample.model, settings, apiPricing)

    /** Стоимость запроса по фактическим токенам: каждая статья считается отдельно. */
    fun costOf(
        inputTokens: Int,
        cachedTokens: Int,
        cacheWriteTokens: Int,
        outputTokens: Int,
        pricing: ModelPricing
    ): CostLine {
        if (pricing.free) return CostLine()
        val cached = cachedTokens.coerceIn(0, inputTokens.coerceAtLeast(0))
        val cacheWrite = cacheWriteTokens.coerceAtLeast(0)
        val uncached = (inputTokens - cached - cacheWrite).coerceAtLeast(0)
        val output = outputTokens.coerceAtLeast(0)
        val inputUsd = uncached / 1_000_000.0 * pricing.inputPerMillion
        val cacheReadUsd = cached / 1_000_000.0 * pricing.cacheReadPerMillion
        val cacheWriteUsd = cacheWrite / 1_000_000.0 * pricing.cacheWritePerMillion
        val outputUsd = output / 1_000_000.0 * pricing.outputPerMillion
        val saved = (cached / 1_000_000.0 * (pricing.inputPerMillion - pricing.cacheReadPerMillion))
            .coerceAtLeast(0.0)
        return CostLine(
            inputUsd = inputUsd,
            cacheReadUsd = cacheReadUsd,
            cacheWriteUsd = cacheWriteUsd,
            outputUsd = outputUsd,
            savedUsd = saved
        )
    }

    /**
     * Стоимость запроса: приоритет 1 — точное usage.cost от провайдера,
     * иначе расчёт по ставкам (из /v1/models, своего тарифа или каталога).
     */
    fun costOf(sample: TelemetrySample, pricing: ModelPricing): CostLine {
        val byRates = costOf(
            inputTokens = sample.inputTokens,
            cachedTokens = sample.cachedTokens,
            cacheWriteTokens = sample.cacheWriteTokens,
            outputTokens = sample.outputTokens,
            pricing = pricing
        )
        return if (sample.apiCostUsd > 0.0) {
            CostLine(apiUsd = sample.apiCostUsd, savedUsd = byRates.savedUsd)
        } else {
            byRates
        }
    }

    /** Компактный формат денег: $0.0000 для сверхдешёвых запросов, $1.23 для крупных. */
    fun formatUsd(value: Double): String {
        val v = value.coerceAtLeast(0.0)
        return when {
            v == 0.0 -> "$0.00"
            v < 0.01 -> String.format(java.util.Locale.US, "$%.4f", v)
            v < 1.0 -> String.format(java.util.Locale.US, "$%.3f", v)
            else -> String.format(java.util.Locale.US, "$%.2f", v)
        }
    }

    fun formatRub(valueUsd: Double, usdRubRate: Double): String {
        val rub = valueUsd.coerceAtLeast(0.0) * usdRubRate.coerceAtLeast(0.0)
        return when {
            rub == 0.0 -> "0 ₽"
            rub < 1.0 -> String.format(java.util.Locale.US, "%.2f ₽", rub)
            rub < 100.0 -> String.format(java.util.Locale.US, "%.1f ₽", rub)
            else -> String.format(java.util.Locale.US, "%.0f ₽", rub)
        }
    }
}
