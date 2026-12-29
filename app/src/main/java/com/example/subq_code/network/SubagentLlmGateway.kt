package com.example.subq_code.network

import com.example.subq_code.data.ReasoningEffortPolicy
import com.example.subq_code.data.SubagentModelGateway
import com.example.subq_code.data.SubagentModelRequest
import com.example.subq_code.data.SubagentModelResponse
import com.example.subq_code.data.SubagentToolCall

/**
 * Шлюз субагентов к [LlmClient].
 * Использует тот же экземпляр клиента и единый пул соединений OkHttpClient,
 * собирает потоковый ответ и накопленные tool_calls в один [SubagentModelResponse].
 */
class SubagentLlmGateway(
    private val llm: LlmClient,
    private val baseUrl: String,
    private val apiKey: String,
    private val fastMode: Boolean = false
) : SubagentModelGateway {

    override suspend fun complete(request: SubagentModelRequest): SubagentModelResponse {
        val first = streamOnce(request, request.reasoningEffort)
        val http = first.exceptionOrNull() as? LlmHttpException
        if (first.isFailure && http != null &&
            ReasoningEffortPolicy.isUnsupported(http.code, http.message)
        ) {
            // Провайдер не понимает reasoning_effort: один повтор без этого поля.
            return streamOnce(request, null).getOrThrow()
        }
        if (first.isFailure) {
            val httpError = first.exceptionOrNull() as? LlmHttpException
            if (httpError != null && httpError.code == 400) {
                // Провайдер отверг разметку prompt cache: повтор без breakpoints.
                val retry = streamOnce(request, request.reasoningEffort, useCache = false)
                return retry.getOrThrow()
            }
            throw first.exceptionOrNull() ?: IllegalStateException("Ошибка запроса субагента")
        }
        return first.getOrThrow()
    }

    private suspend fun streamOnce(
        request: SubagentModelRequest,
        effort: String?,
        useCache: Boolean = true
    ): Result<SubagentModelResponse> {
        val content = StringBuilder()
        val toolAcc = sortedMapOf<Int, ToolAccumulator>()
        var promptTokens = 0
        var cachedTokens = 0
        var completionTokens = 0
        val result = llm.streamChat(
            baseUrl = baseUrl,
            apiKey = apiKey,
            model = request.model,
            messages = request.messages,
            tools = request.tools,
            reasoningEffort = effort,
            fastMode = fastMode,
            promptCacheKey = if (useCache) request.promptCacheKey else null,
            promptCacheBreakpoints = useCache,
            maxTokens = request.maxTokens
        ) { chunk ->
            chunk.content?.let { content.append(it) }
            chunk.toolCall?.let { delta ->
                val acc = toolAcc.getOrPut(delta.index) { ToolAccumulator() }
                delta.id?.let { acc.id = it }
                delta.name?.let { acc.name = it }
                delta.arguments?.let { acc.arguments.append(it) }
            }
            // Usage может прийти в финальном чанке; дубликаты не суммируем — берём максимум.
            chunk.promptTokens?.let { promptTokens = maxOf(promptTokens, it) }
            chunk.cachedTokens?.let { cachedTokens = maxOf(cachedTokens, it) }
            chunk.completionTokens?.let { completionTokens = maxOf(completionTokens, it) }
        }
        if (result.isFailure) {
            return Result.failure(result.exceptionOrNull() ?: Exception("Ошибка сети"))
        }
        val calls = toolAcc.values.mapNotNull { acc ->
            val name = acc.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val args = acc.arguments.toString().trim().ifBlank { "{}" }
            SubagentToolCall(
                id = acc.id?.takeIf { it.isNotBlank() } ?: "call_${name}_${acc.arguments.length}",
                name = name,
                arguments = args
            )
        }
        return Result.success(
            SubagentModelResponse(
                content = content.toString(),
                toolCalls = calls,
                promptTokens = promptTokens,
                cachedTokens = cachedTokens,
                completionTokens = completionTokens
            )
        )
    }

    private class ToolAccumulator {
        var id: String? = null
        var name: String? = null
        val arguments = StringBuilder()
    }
}
