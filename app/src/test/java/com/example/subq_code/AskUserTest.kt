package com.example.subq_code

import com.example.subq_code.ui.AskUser
import com.example.subq_code.ui.AskUserOption
import com.example.subq_code.ui.AskUserQuestion
import com.example.subq_code.ui.AskUserRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AskUserTest {

    private fun request(vararg questions: AskUserQuestion) =
        AskUserRequest(callId = "call_1", questions = questions.toList())

    private fun single(multi: Boolean = false) = AskUserQuestion(
        question = "Какую архитектуру выбрать?",
        header = "Архитектура",
        options = listOf(
            AskUserOption("MVVM", "ViewModel + StateFlow"),
            AskUserOption("MVI", "Единый state и intent"),
            AskUserOption("Room-first", "Сначала схема данных")
        ),
        multiSelect = multi
    )

    @Test
    fun validRequestHasNoErrors() {
        assertEquals(emptyList<String>(), AskUser.validate(request(single())))
    }

    @Test
    fun emptyRequestIsRejected() {
        assertTrue(AskUser.validate(request()).isNotEmpty())
    }

    @Test
    fun optionCountIsBounded() {
        val tooFew = single().copy(options = listOf(AskUserOption("Один")))
        val tooMany = single().copy(options = (1..5).map { AskUserOption("Вариант $it") })
        assertTrue(AskUser.validate(request(tooFew)).any { it.contains("минимум") })
        assertTrue(AskUser.validate(request(tooMany)).any { it.contains("не больше") })
    }

    @Test
    fun duplicateAndBlankOptionsAreRejected() {
        val duplicate = single().copy(
            options = listOf(AskUserOption("A"), AskUserOption(" a "))
        )
        val blank = single().copy(options = listOf(AskUserOption("A"), AskUserOption(" ")))
        assertTrue(AskUser.validate(request(duplicate)).any { it.contains("повторяются") })
        assertTrue(AskUser.validate(request(blank)).any { it.contains("пустой вариант") })
    }

    @Test
    fun moreThanFourQuestionsIsRejected() {
        val many = request(*Array(5) { single() })
        assertTrue(AskUser.validate(many).any { it.contains("Не больше") })
    }

    @Test
    fun singleSelectionKeepsOptionOrder() {
        val req = request(single())
        val response = AskUser.buildResponse(req, selected = mapOf(0 to setOf("MVI", "MVVM")))
        assertEquals("MVVM, MVI", response.answers.single().answer)
    }

    @Test
    fun multiSelectJoinsChosenLabels() {
        val req = request(single(multi = true))
        val response = AskUser.buildResponse(req, selected = mapOf(0 to setOf("MVI", "Room-first")))
        assertEquals("MVI, Room-first", response.answers.single().answer)
    }

    @Test
    fun customCommentIsAppended() {
        val req = request(single())
        val response = AskUser.buildResponse(
            req,
            selected = mapOf(0 to setOf("MVVM")),
            custom = mapOf(0 to "  но без лишних слоёв  ")
        )
        assertEquals("MVVM — но без лишних слоёв", response.answers.single().answer)
    }

    @Test
    fun commentOnlyAnswerIsKept() {
        val req = request(single())
        val response = AskUser.buildResponse(req, selected = emptyMap(), custom = mapOf(0 to "Свой вариант"))
        assertEquals("Свой вариант", response.answers.single().answer)
    }

    @Test
    fun emptyAnswerIsDropped() {
        val req = request(single())
        val response = AskUser.buildResponse(req, selected = emptyMap())
        assertTrue(response.answers.isEmpty())
    }

    @Test
    fun omittedCardProducesSoftResult() {
        val req = request(single())
        val response = AskUser.buildResponse(req, emptyMap(), omitted = true)
        assertTrue(response.omitted)
        assertTrue(AskUser.toToolResult(response).contains("не выбрав ответ"))
    }

    @Test
    fun toolResultListsQuestionAndAnswer() {
        val req = request(single())
        val response = AskUser.buildResponse(req, mapOf(0 to setOf("MVVM")))
        val text = AskUser.toToolResult(response)
        assertTrue(text.startsWith("Ответ пользователя"))
        assertTrue(text.contains("Какую архитектуру выбрать?"))
        assertTrue(text.contains("MVVM"))
    }

    @Test
    fun answerLengthIsCapped() {
        val req = request(single())
        val response = AskUser.buildResponse(
            req,
            selected = emptyMap(),
            custom = mapOf(0 to "x".repeat(AskUser.MAX_ANSWER_CHARS + 500))
        )
        assertEquals(AskUser.MAX_ANSWER_CHARS, response.answers.single().answer.length)
    }
}
