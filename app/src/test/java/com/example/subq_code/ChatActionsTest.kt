package com.example.subq_code

import com.example.subq_code.data.ChatEntity
import com.example.subq_code.data.MessageEntity
import com.example.subq_code.data.planUserMessageEdit
import com.example.subq_code.data.replaceUserText
import com.example.subq_code.ui.GreetingPhrasesRu
import com.example.subq_code.ui.MessageRole
import com.example.subq_code.ui.UiMessage
import com.example.subq_code.ui.canRegenerateMessages
import com.example.subq_code.ui.pickGreeting
import com.example.subq_code.ui.sortChatsForDisplay
import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatActionsTest {

    private fun ui(id: Long, role: MessageRole, content: String = "text") =
        UiMessage(id = id, role = role, content = content)

    @Test
    fun regenerateAvailableForCompletedAndInterruptedAnswers() {
        // Нормальный завершённый ответ
        assertTrue(
            canRegenerateMessages(
                listOf(ui(1, MessageRole.USER), ui(2, MessageRole.ASSISTANT)),
                isStreaming = false
            )
        )
        // Оборванный ответ: последнее сообщение — вопрос пользователя (ошибка до ответа)
        assertTrue(
            canRegenerateMessages(listOf(ui(1, MessageRole.USER)), isStreaming = false)
        )
        // Оборван на tool-сообщении
        assertTrue(
            canRegenerateMessages(
                listOf(ui(1, MessageRole.USER), ui(2, MessageRole.TOOL)),
                isStreaming = false
            )
        )
        // Во время стрима кнопка скрыта
        assertFalse(
            canRegenerateMessages(
                listOf(ui(1, MessageRole.USER), ui(2, MessageRole.ASSISTANT)),
                isStreaming = true
            )
        )
        // Пустой чат
        assertFalse(canRegenerateMessages(emptyList(), isStreaming = false))
    }

    @Test
    fun pinnedChatsAlwaysSortAboveRecentChats() {
        val chats = listOf(
            ChatEntity(id = 1, title = "old pinned", projectName = "p", createdAt = 1, updatedAt = 10, pinned = true),
            ChatEntity(id = 2, title = "newest", projectName = "p", createdAt = 2, updatedAt = 200, pinned = false),
            ChatEntity(id = 3, title = "new pinned", projectName = "p", createdAt = 3, updatedAt = 50, pinned = true),
            ChatEntity(id = 4, title = "older", projectName = "p", createdAt = 4, updatedAt = 100, pinned = false)
        )
        val sorted = sortChatsForDisplay(chats)
        assertEquals(listOf(3L, 1L, 2L, 4L), sorted.map { it.id })
        assertTrue(sorted.take(2).all { it.pinned })
    }

    @Test
    fun editUserMessagePlanTruncatesEverythingBelow() {
        val history = listOf(
            MessageEntity(id = 10, chatId = 1, role = "user", content = "first", createdAt = 1),
            MessageEntity(id = 11, chatId = 1, role = "assistant", content = "answer 1", createdAt = 2),
            MessageEntity(id = 12, chatId = 1, role = "user", content = "second", createdAt = 3),
            MessageEntity(id = 13, chatId = 1, role = "assistant", content = "answer 2", createdAt = 4),
            MessageEntity(id = 14, chatId = 1, role = "tool", content = "tool result", createdAt = 5)
        )
        val plan = planUserMessageEdit(history, 12, "  second edited  ")
        assertNotNull(plan)
        assertEquals(12L, plan!!.messageId)
        assertEquals("second edited", plan.updatedContent)
        assertEquals(listOf(13L, 14L), plan.deleteIdsAfter)
        // Нельзя редактировать не user-сообщение или пустой текст
        assertNull(planUserMessageEdit(history, 11, "nope"))
        assertNull(planUserMessageEdit(history, 12, "   "))
        assertNull(planUserMessageEdit(history, 999, "x"))
    }

    @Test
    fun replaceUserTextKeepsImageParts() {
        val content = JSONArray().apply {
            put(org.json.JSONObject().apply { put("type", "text"); put("text", "old") })
            put(
                org.json.JSONObject().apply {
                    put("type", "image_url")
                    put("image_url", org.json.JSONObject().apply { put("url", "data:image/png;base64,AA==") })
                }
            )
        }.toString()
        val replaced = JSONArray(replaceUserText(content, "new text"))
        assertEquals(2, replaced.length())
        assertEquals("new text", replaced.getJSONObject(0).getString("text"))
        assertEquals("image_url", replaced.getJSONObject(1).getString("type"))
        // Простой текст остаётся строкой
        assertEquals("plain", replaceUserText("old", "plain"))
    }

    @Test
    fun greetingPoolHasTwelveWittyPhrasesIncludingRequired() {
        assertEquals(12, GreetingPhrasesRu.size)
        listOf(
            "Тебе код с комментариями?",
            "Git-история спасает от Альцгеймера",
            "Соберём билд без единого костыля?",
            "Какой баг чиним сегодня?"
        ).forEach { required ->
            assertTrue("missing greeting: $required", required in GreetingPhrasesRu)
        }
        assertTrue(GreetingPhrasesRu.all { it.length in 8..64 })
        // Тап по приветствию выбирает другую фразу из пула
        assertFalse(pickGreeting("Тебе код с комментариями?", com.example.subq_code.ui.AppLanguage.RU) == "Тебе код с комментариями?")
    }
}
