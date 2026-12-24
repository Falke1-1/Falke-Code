package com.example.subq_code.data

import org.json.JSONArray
import org.json.JSONObject

data class UserMessageEditPlan(
    val messageId: Long,
    val updatedContent: String,
    val deleteIdsAfter: List<Long>
)

/**
 * План редактирования сообщения пользователя: заменяем текст и помечаем к удалению
 * все сообщения, расположенные ниже в истории чата.
 */
fun planUserMessageEdit(
    messages: List<MessageEntity>,
    messageId: Long,
    newText: String
): UserMessageEditPlan? {
    val text = newText.trim()
    if (text.isEmpty()) return null
    val index = messages.indexOfFirst { it.id == messageId }
    if (index < 0) return null
    val target = messages[index]
    if (target.role != "user") return null
    return UserMessageEditPlan(
        messageId = target.id,
        updatedContent = replaceUserText(target.content, text),
        deleteIdsAfter = messages.drop(index + 1).map { it.id }
    )
}

/**
 * Заменяет текстовую часть сообщения пользователя, сохраняя прикреплённые
 * image_url-части мультимодального content-массива.
 */
fun replaceUserText(content: String, newText: String): String {
    val array = runCatching { JSONArray(content) }.getOrNull() ?: return newText
    val parts = ArrayList<JSONObject>()
    var textIndex = -1
    for (i in 0 until array.length()) {
        val item = array.optJSONObject(i) ?: continue
        if (item.optString("type") == "text") {
            if (textIndex < 0) textIndex = parts.size
        } else {
            parts.add(item)
        }
    }
    val insertAt = if (textIndex < 0) 0 else textIndex.coerceIn(0, parts.size)
    parts.add(
        insertAt,
        JSONObject().apply {
            put("type", "text")
            put("text", newText)
        }
    )
    val result = JSONArray()
    parts.forEach { result.put(it) }
    return result.toString()
}
