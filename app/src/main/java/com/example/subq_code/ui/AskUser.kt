package com.example.subq_code.ui

/** Вариант ответа в карточке ask_user. */
data class AskUserOption(
    val label: String,
    val description: String = ""
)

/** Один вопрос карточки: 1–4 варианта, одиночный или множественный выбор. */
data class AskUserQuestion(
    val question: String,
    val header: String = "",
    val options: List<AskUserOption>,
    val multiSelect: Boolean = false
)

data class AskUserRequest(
    val callId: String,
    val questions: List<AskUserQuestion>
)

data class AskUserAnswer(
    val question: String,
    val answer: String
)

data class AskUserResponse(
    val callId: String,
    val answers: List<AskUserAnswer>,
    val omitted: Boolean = false
)

/**
 * Чистая логика нативного ask_user: проверка аргументов, сборка ответа из
 * выбора пользователя и текст, который уходит обратно в tool_result.
 */
object AskUser {
    const val MAX_QUESTIONS = 4
    const val MIN_OPTIONS = 2
    const val MAX_OPTIONS = 4
    const val MAX_HEADER_CHARS = 12
    const val MAX_ANSWER_CHARS = 2000

    /** Список проблем запроса; пустой список значит «можно показывать карточку». */
    fun validate(request: AskUserRequest): List<String> {
        val errors = mutableListOf<String>()
        if (request.questions.isEmpty()) errors += "Нужен хотя бы один вопрос"
        if (request.questions.size > MAX_QUESTIONS) errors += "Не больше $MAX_QUESTIONS вопросов"
        request.questions.forEachIndexed { index, question ->
            val prefix = "Вопрос ${index + 1}"
            if (question.question.isBlank()) errors += "$prefix: пустой текст"
            if (question.options.size < MIN_OPTIONS) errors += "$prefix: нужно минимум $MIN_OPTIONS варианта"
            if (question.options.size > MAX_OPTIONS) errors += "$prefix: не больше $MAX_OPTIONS вариантов"
            if (question.options.any { it.label.isBlank() }) errors += "$prefix: пустой вариант ответа"
            if (question.options.map { it.label.trim().lowercase() }.toSet().size != question.options.size) {
                errors += "$prefix: варианты повторяются"
            }
        }
        return errors
    }

    /**
     * Собирает ответ: для каждого вопроса выбранные варианты (в порядке
     * карточки) и/или собственный комментарий пользователя.
     */
    fun buildResponse(
        request: AskUserRequest,
        selected: Map<Int, Set<String>>,
        custom: Map<Int, String> = emptyMap(),
        omitted: Boolean = false
    ): AskUserResponse {
        if (omitted) return AskUserResponse(request.callId, emptyList(), omitted = true)
        val answers = request.questions.mapIndexed { index, question ->
            val chosen = question.options
                .map { it.label }
                .filter { selected[index]?.contains(it) == true }
            val comment = custom[index]?.trim().orEmpty()
            val parts = buildList {
                if (chosen.isNotEmpty()) add(chosen.joinToString(", "))
                if (comment.isNotEmpty()) add(comment)
            }
            AskUserAnswer(
                question = question.question,
                answer = parts.joinToString(" — ").take(MAX_ANSWER_CHARS)
            )
        }.filter { it.answer.isNotBlank() }
        return AskUserResponse(request.callId, answers)
    }

    /** Текст tool_result: модель читает ответы пользователя как обычный результат. */
    fun toToolResult(response: AskUserResponse): String {
        if (response.omitted) {
            return "Пользователь закрыл карточку уточнения, не выбрав ответ. " +
                "Продолжай с разумным допущением и явно назови его в ответе."
        }
        if (response.answers.isEmpty()) {
            return "Пользователь не выбрал ни одного варианта и не оставил комментария."
        }
        return buildString {
            appendLine("Ответ пользователя на уточнение:")
            response.answers.forEachIndexed { index, answer ->
                append(index + 1).append(". ").appendLine(answer.question)
                append("   ").appendLine(answer.answer)
            }
        }.trimEnd()
    }
}
