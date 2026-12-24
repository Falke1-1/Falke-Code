package com.example.subq_code.ui

import com.example.subq_code.data.ChatEntity

/**
 * Кнопка «Перегенерировать» доступна для любого чата, где уже есть сообщение
 * пользователя: в том числе после обрыва сети, ошибки провайдера, нехватки
 * инструмента или ручной остановки генерации.
 */
fun canRegenerateMessages(messages: List<UiMessage>, isStreaming: Boolean): Boolean =
    !isStreaming && messages.any { it.role == MessageRole.USER }

/** Закреплённые чаты всегда сверху, остальные — по времени последнего обновления. */
fun sortChatsForDisplay(chats: List<ChatEntity>): List<ChatEntity> =
    chats.sortedWith(
        compareByDescending<ChatEntity> { it.pinned }.thenByDescending { it.updatedAt }
    )
