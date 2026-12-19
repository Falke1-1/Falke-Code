package com.example.subq_code.ui

import kotlin.math.ceil

/** Слои контекста в том порядке, в котором их показывает попап. */
enum class ContextLayerId(val labelRu: String, val labelEn: String) {
    MESSAGES("Сообщения", "Messages"),
    BUILTIN_TOOLS("Встроенные инструменты", "Built-in tools"),
    AUTO_MEMORY("Автопамять", "Auto memory"),
    SYSTEM_PROMPT("Системный промпт", "System prompt"),
    SKILLS_MODES("Skills / Режимы", "Skills / Modes"),
    STARTUP_CONTEXT("Стартовый контекст", "Startup context"),
    MCP_TOOLS("Инструменты MCP", "MCP tools"),
    INSTRUCTION_FILES("Файлы инструкций", "Instruction files")
}

data class ContextLayer(
    val id: ContextLayerId,
    val tokens: Int
) {
    val labelRu: String get() = id.labelRu
    val labelEn: String get() = id.labelEn
}

/** Длины (в символах) всех частей запроса; изображения считаются отдельно. */
data class ContextLayerInput(
    val messagesChars: Int = 0,
    val messageImages: Int = 0,
    val builtinToolsChars: Int = 0,
    val autoMemoryChars: Int = 0,
    val systemPromptChars: Int = 0,
    val skillsModesChars: Int = 0,
    val startupContextChars: Int = 0,
    val mcpToolsChars: Int = 0,
    val instructionFilesChars: Int = 0
)

data class ContextBreakdown(
    val layers: List<ContextLayer>,
    val usedTokens: Int
) {
    fun tokensOf(id: ContextLayerId): Int = layers.firstOrNull { it.id == id }?.tokens ?: 0

    fun shareOf(id: ContextLayerId): Float =
        if (usedTokens <= 0) 0f else tokensOf(id).toFloat() / usedTokens
}

/**
 * Оценка того, из чего складывается контекст запроса: та же формула, что и
 * в ChatViewModel (4 символа на токен + фиксированная цена изображения).
 */
object ContextLayers {
    const val IMAGE_TOKEN_ESTIMATE = 1200

    fun estimateTokens(chars: Int, images: Int = 0): Int =
        (chars.coerceAtLeast(0) / 4) + images.coerceAtLeast(0) * IMAGE_TOKEN_ESTIMATE

    fun breakdown(input: ContextLayerInput): ContextBreakdown {
        val layers = listOf(
            ContextLayer(ContextLayerId.MESSAGES, estimateTokens(input.messagesChars, input.messageImages)),
            ContextLayer(ContextLayerId.BUILTIN_TOOLS, estimateTokens(input.builtinToolsChars)),
            ContextLayer(ContextLayerId.AUTO_MEMORY, estimateTokens(input.autoMemoryChars)),
            ContextLayer(ContextLayerId.SYSTEM_PROMPT, estimateTokens(input.systemPromptChars)),
            ContextLayer(ContextLayerId.SKILLS_MODES, estimateTokens(input.skillsModesChars)),
            ContextLayer(ContextLayerId.STARTUP_CONTEXT, estimateTokens(input.startupContextChars)),
            ContextLayer(ContextLayerId.MCP_TOOLS, estimateTokens(input.mcpToolsChars)),
            ContextLayer(ContextLayerId.INSTRUCTION_FILES, estimateTokens(input.instructionFilesChars))
        )
        return ContextBreakdown(layers = layers, usedTokens = layers.sumOf { it.tokens })
    }

    /** Точное число токенов из API важнее оценки: раскладываем его по слоям пропорционально. */
    fun scaledTo(breakdown: ContextBreakdown, exactTokens: Int): ContextBreakdown {
        if (exactTokens <= 0 || breakdown.usedTokens <= 0) return breakdown
        val factor = exactTokens.toDouble() / breakdown.usedTokens
        val scaled = breakdown.layers.map { ContextLayer(it.id, ceil(it.tokens * factor).toInt()) }
        return ContextBreakdown(scaled, scaled.sumOf { it.tokens })
    }
}
