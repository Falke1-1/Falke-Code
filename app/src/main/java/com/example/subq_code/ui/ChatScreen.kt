package com.example.subq_code.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import kotlinx.coroutines.launch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.subq_code.ui.theme.CodeFontFamily
import com.example.subq_code.ui.theme.SerifFontFamily
import com.example.subq_code.ui.theme.SubQAccent
import com.example.subq_code.ui.theme.SubQAccentDim
import com.example.subq_code.ui.theme.SubQAccentSoft
import com.example.subq_code.ui.theme.SubQBlack
import com.example.subq_code.ui.theme.SubQBorder
import com.example.subq_code.ui.theme.SubQError
import com.example.subq_code.ui.theme.SubQMuted
import com.example.subq_code.ui.theme.SubQSurface
import com.example.subq_code.ui.theme.SubQSurfaceHigh
import com.example.subq_code.ui.theme.SubQText
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject

@Composable
fun ChatScreen(
    state: ChatUiState,
    modifier: Modifier = Modifier,
    onDismissError: () -> Unit,
    onDismissNotice: () -> Unit,
    onApproval: (ApprovalDecision) -> Unit = {},
    onAskUser: (Map<Int, Set<String>>, Map<Int, String>) -> Unit = { _, _ -> },
    onSkipAskUser: () -> Unit = {},
    onLoopGuard: (LoopGuardAction) -> Unit = {},
    /** Тап по изменённому файлу в панели субагентов: открыть файл в FilesSheet. */
    onOpenSubagentFile: (String) -> Unit = {},
    onRegenerate: () -> Unit = {},
    onPreview: (code: String, language: String) -> Unit = { _, _ -> },
    onOpenPullRequest: (String) -> Unit = {},
    /** Сохранение отредактированного сообщения пользователя: ViewModel обрежет хвост и запустит новый ответ. */
    onEditMessage: (Long, String) -> Unit = { _, _ -> },
    /** Высота верхней стеклянной шапки: контент начинается под ней. */
    topInset: androidx.compose.ui.unit.Dp = 0.dp,
    /** Высота плавающего ввода и приборки: лента прокручивается под стеклом. */
    bottomInset: androidx.compose.ui.unit.Dp = 0.dp
) {
    val s = LocalAppStrings.current
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val rows = remember(state.messages) { buildChatRows(state.messages) }

    // При открытии существующего чата один раз прыгаем в самый низ,
    // когда сообщения именно этого чата уже загрузились из Room.
    var pendingBottomChatId by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(state.activeChatId) {
        pendingBottomChatId = state.activeChatId
    }
    LaunchedEffect(state.activeChatId, state.messagesChatId, rows) {
        val target = pendingBottomChatId ?: return@LaunchedEffect
        if (target != state.activeChatId) return@LaunchedEffect
        if (state.messagesChatId != target || rows.isEmpty()) return@LaunchedEffect
        withFrameNanos { }
        val last = listState.layoutInfo.totalItemsCount - 1
        if (last >= 0) listState.scrollToItem(last)
        pendingBottomChatId = null
    }

    val showJumpToBottom by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val total = info.totalItemsCount
            if (total == 0) return@derivedStateOf false
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible < total - 2
        }
    }

    LaunchedEffect(
        state.messages.size,
        state.streamingText.length,
        state.streamingReasoning.length,
        state.isStreaming,
        state.subagents?.active,
        state.subagents?.agents,
        bottomInset
    ) {
        // Ждём два кадра, чтобы LazyColumn разложил новый элемент (например,
        // «Перегенерировать»), панель субагентов и обновлённый contentPadding.
        withFrameNanos { }
        withFrameNanos { }
        // Держим низ ленты только если пользователь и так у нижнего края:
        // scrollToItem вместо анимации не грузит кадры на каждом токене стрима.
        val info = listState.layoutInfo
        val total = info.totalItemsCount
        if (total > 0) {
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            if (lastVisible >= total - 4) listState.scrollToItem(total - 1)
        }
    }

    // Отправка сообщения всегда возвращает ленту вниз, даже если до неё прочитали историю выше.
    LaunchedEffect(state.isStreaming) {
        if (state.isStreaming) {
            delay(60)
            val last = listState.layoutInfo.totalItemsCount - 1
            if (last >= 0) listState.scrollToItem(last)
        }
    }

    val chatActive = state.messages.isNotEmpty() || state.isStreaming
    val flight = animateFloatAsState(
        targetValue = if (chatActive) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
        label = "bugFlight"
    )
    val companionInset by animateDpAsState(
        targetValue = if (chatActive) 54.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "companionInset"
    )
    val showRegenerate = canRegenerateMessages(state.messages, state.isStreaming)

    Column(modifier.fillMaxSize().padding(top = topInset)) {
        state.error?.let { Banner(it, isError = true, onDismiss = onDismissError) }
        state.notice?.let { Banner(it, isError = false, onDismiss = onDismissNotice) }
        if (state.isStreaming && state.status != null) {
            Text(
                text = state.status,
                style = MaterialTheme.typography.labelSmall,
                color = SubQAccent,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 1.dp)
            )
        }
        BoxWithConstraints(
            Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            val density = LocalDensity.current
            val bugWidth = 220.dp
            val bugHeight = 160.dp
            val bigX = (maxWidth - bugWidth) / 2f
            val bigXPx = with(density) { bigX.toPx() }
            val compactXPx = with(density) { 0.dp.toPx() }
            val bigYPx = with(density) { 20.dp.toPx() }
            val compactYPx = with(density) { (-4).dp.toPx() }
            val compactScale = 0.32f

            Column(Modifier.fillMaxSize()) {
                Spacer(Modifier.height(companionInset))
                val streamChunks = remember(state.streamingText) {
                    splitMarkdownChunks(state.streamingText)
                }
                val streamHasHead =
                    state.streamingReasoning.isNotBlank() || state.streamingTools.isNotEmpty()
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(bottom = bottomInset)
                        .verticalEdgeFade(),
                    // Лента заканчивается над панелью ввода: нижний альфа-фейд
                    // работает ровно над ней, а запас 32 dp не обрезает последнее
                    // сообщение в состоянии покоя.
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 6.dp,
                        bottom = 32.dp
                    ),
                    // Отступы задаём сами: части одного длинного сообщения идут встык.
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    if (state.messages.isEmpty() && !state.isStreaming) {
                        item(key = "empty") { EmptyState() }
                    }
                    items(
                        items = rows,
                        key = { it.key },
                        contentType = { row ->
                            when (row) {
                                is ChatRow.Single -> "message_${row.message.role.name}"
                                is ChatRow.AssistantPart -> "assistant_part"
                            }
                        }
                    ) { row ->
                        Column(
                            Modifier.padding(
                                bottom = if (row.isTail && !showRegenerate) 6.dp else 0.dp
                            )
                        ) {
                            when (row) {
                                is ChatRow.Single -> when (row.message.role) {
                                    MessageRole.USER -> UserBubble(
                                        message = row.message,
                                        onEdit = { newText -> onEditMessage(row.message.id, newText) }
                                    )
                                    MessageRole.TOOL -> ToolMessageCard(row.message, onPreview)
                                    MessageRole.SUMMARY -> SummaryBubble(row.message)
                                    MessageRole.ASSISTANT -> AssistantBubble(row.message, onPreview)
                                }

                                is ChatRow.AssistantPart -> AssistantBubble(
                                    message = row.message,
                                    onPreview = onPreview,
                                    text = row.text,
                                    first = row.first,
                                    last = row.last
                                )
                            }
                        }
                    }
                    if (state.isStreaming) {
                        if (streamHasHead) {
                            item(key = "stream_head") {
                                Column(
                                    Modifier.padding(
                                        bottom = if (streamChunks.isEmpty()) 6.dp else 0.dp
                                    )
                                ) {
                                    StreamingHead(state)
                                }
                            }
                        }
                        itemsIndexed(
                            streamChunks,
                            key = { index, _ -> "stream#$index" },
                            contentType = { _, _ -> "stream_chunk" }
                        ) { index, chunk ->
                            Column(
                                Modifier.padding(
                                    bottom = if (index == streamChunks.lastIndex) 6.dp else 0.dp
                                )
                            ) {
                                StreamingTextChunk(
                                    text = chunk,
                                    first = index == 0 && !streamHasHead,
                                    last = index == streamChunks.lastIndex,
                                    onPreview = onPreview,
                                    previewSource = state.streamingText
                                )
                            }
                        }
                        // Во время работы субагентов прогресс показывает только панель
                        // SubagentsPanel: без дублирующих плашек «Falke думает…».
                        val subagentsActive = state.subagents?.active == true
                        if (!streamHasHead && streamChunks.isEmpty() && !subagentsActive) {
                            item(key = "stream_dots") {
                                Column(Modifier.padding(bottom = 6.dp)) { StreamingDotsCard() }
                            }
                        }
                    }
                    if ((state.isStreaming || state.agentActions.isNotEmpty()) &&
                        state.subagents?.active != true
                    ) {
                        item(key = "agent_telemetry") {
                            Column(Modifier.padding(bottom = 6.dp)) { AgentTelemetryCard(state) }
                        }
                    }
                    state.approval?.let { approval ->
                        item(key = "approval_${approval.id}") {
                            Column(Modifier.padding(bottom = 6.dp)) {
                                ApprovalCard(approval, onApproval)
                            }
                        }
                    }
                    state.askUser?.let { request ->
                        item(key = "ask_user_${request.callId}") {
                            Column(Modifier.padding(bottom = 6.dp)) {
                                AskUserCard(request, onAskUser, onSkipAskUser)
                            }
                        }
                    }
                    state.loopGuardPause?.let { pause ->
                        item(key = "loop_guard_${pause.id}") {
                            Column(Modifier.padding(bottom = 6.dp)) {
                                LoopGuardCard(pause, onLoopGuard)
                            }
                        }
                    }
                    state.subagents?.let { subagents ->
                        item(key = "subagents_panel") {
                            Column(Modifier.padding(bottom = 6.dp)) {
                                SubagentsPanel(
                                    state = subagents,
                                    onOpenFile = onOpenSubagentFile
                                )
                            }
                        }
                    }
                    state.issuePullRequest?.let { pullRequest ->
                        item(key = "issue_pr_${pullRequest.number}") {
                            Column(Modifier.padding(bottom = 12.dp)) {
                                PullRequestCard(
                                    pullRequest = pullRequest,
                                    issueNumber = state.issueFixIssue?.number,
                                    onOpen = onOpenPullRequest
                                )
                            }
                        }
                    }
                    if (showRegenerate) {
                        item(key = "regenerate") {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = onRegenerate) {
                                    Icon(
                                        Icons.Default.Refresh,
                                        contentDescription = null,
                                        tint = SubQAccent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        s.t("Перегенерировать", "Regenerate"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SubQAccent
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Плавающая кнопка «вниз»: появляется, когда пользователь пролистал чат вверх.
            JumpToBottomButton(
                visible = showJumpToBottom,
                bottomInset = bottomInset,
                onClick = {
                    coroutineScope.launch {
                        val last = listState.layoutInfo.totalItemsCount - 1
                        if (last >= 0) listState.animateScrollToItem(last)
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = bottomInset + 12.dp)
            )

            // Компаньон-плашка в левом верхнем углу: в неё садится жучок после перелёта.
            Box(
                Modifier
                    .offset(x = 6.dp, y = 2.dp)
                    .size(width = 56.dp, height = 46.dp)
                    .graphicsLayer { alpha = flight.value }
                    .clip(RoundedCornerShape(14.dp))
                    .background(SubQSurface.copy(alpha = 0.72f))
                    .border(1.dp, SubQBorder, RoundedCornerShape(14.dp))
            )

            // Перелёт Falke Bug: крупный на стартовом экране → компактный в углу чата.
            SubQBug(
                mood = state.bugMood(),
                interactive = !chatActive,
                modifier = Modifier
                    .size(bugWidth, bugHeight)
                    .graphicsLayer {
                        val p = flight.value
                        scaleX = 1f + (compactScale - 1f) * p
                        scaleY = 1f + (compactScale - 1f) * p
                        translationX = bigXPx + (compactXPx - bigXPx) * p
                        translationY = bigYPx + (compactYPx - bigYPx) * p
                        transformOrigin = TransformOrigin(0f, 0f)
                    }
            )
        }
    }
}

private val FILE_TOOLS = setOf("write_file", "edit_file", "read_file", "list_files")

/**
 * Эмоция жучка по этапу работы агента: размышление → пиксельные очки,
 * код или файловые инструменты → мини-ноутбук, обычный текст и
 * завершённый ответ → дружелюбная мордочка.
 */
fun ChatUiState.bugMood(): BugMood {
    if (!isStreaming) return BugMood.IDLE
    if (streamingTools.any { it.name in FILE_TOOLS }) return BugMood.CODING
    val fences = Regex("```").findAll(streamingText).count()
    if (fences % 2 == 1) return BugMood.CODING
    if (streamingText.isBlank()) return BugMood.THINKING
    return BugMood.IDLE
}

/** Текст пользователя без служебного блока разбора изображения и офлайн-OCR. */
private fun visibleUserText(text: String): String {
    val marker = text.indexOf("[Разбор изображения")
    val base = if (marker >= 0) text.substring(0, marker) else text
    return base.lines()
        .filterNot { it.trimStart().startsWith("Офлайн OCR") }
        .joinToString("\n")
        .trim()
}

/**
 * Одна строка ленты: обычное сообщение или фрагмент длинного ответа ассистента.
 * Длинный ответ режется на части, чтобы высота одного LayoutNode не превысила
 * 18-битный лимит Constraints Jetpack Compose.
 */
private sealed interface ChatRow {
    val key: String
    val isTail: Boolean

    data class Single(val message: UiMessage) : ChatRow {
        override val key: String get() = "m${message.id}"
        override val isTail: Boolean get() = true
    }

    data class AssistantPart(
        val message: UiMessage,
        val text: String,
        val index: Int,
        val count: Int
    ) : ChatRow {
        override val key: String get() = "m${message.id}#$index"
        override val isTail: Boolean get() = index == count - 1
        val first: Boolean get() = index == 0
        val last: Boolean get() = index == count - 1
    }
}

private fun buildChatRows(messages: List<UiMessage>): List<ChatRow> = buildList {
    messages.forEach { message ->
        if (message.role == MessageRole.ASSISTANT) {
            val chunks = splitMarkdownChunks(message.content)
            chunks.forEachIndexed { index, chunk ->
                add(
                    ChatRow.AssistantPart(
                        message = message,
                        text = chunk,
                        index = index,
                        count = chunks.size
                    )
                )
            }
        } else {
            add(ChatRow.Single(message))
        }
    }
}

/** Отдельный composable, чтобы не конфликтовать с ColumnScope.AnimatedVisibility. */
@Composable
private fun JumpToBottomButton(
    visible: Boolean,
    bottomInset: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.85f),
        exit = fadeOut() + scaleOut(targetScale = 0.85f),
        modifier = modifier
    ) {
        Surface(
            color = SubQAccentSoft,
            shape = CircleShape,
            border = BorderStroke(1.dp, SubQAccent.copy(alpha = 0.65f)),
            modifier = Modifier
                .size(42.dp)
                .clickable(onClick = onClick)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    "↓",
                    style = MaterialTheme.typography.titleMedium,
                    color = SubQAccent
                )
            }
        }
    }
}

@Composable
private fun Banner(text: String, isError: Boolean, onDismiss: () -> Unit) {
    val s = LocalAppStrings.current
    val color = if (isError) SubQError else SubQAccent
    var visible by remember(text, isError) { mutableStateOf(true) }
    // Авто-скрытие через 8 секунд; тап по × скрывает плашку раньше.
    LaunchedEffect(text, isError) {
        delay(8_000L)
        visible = false
    }
    LaunchedEffect(visible) {
        if (!visible) {
            delay(240L)
            onDismiss()
        }
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180)) + expandVertically(tween(180)),
        exit = fadeOut(tween(240)) + shrinkVertically(tween(240))
    ) {
        Surface(
            color = color.copy(alpha = 0.10f),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, color.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier.padding(start = 12.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = text,
                    color = color,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { visible = false },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = s.t("Закрыть", "Close"),
                        tint = color,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyState() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Спокойная статичная вёрстка v4.1: те же отступы и живая приветственная
        // фраза, без дублирующих версии/подсказки и без прыгающих блоков.
        Spacer(Modifier.height(160.dp))
        Spacer(Modifier.height(14.dp))
        Greeting()
    }
}

@Composable
private fun UserBubble(message: UiMessage, onEdit: (String) -> Unit) {
    val parsed = remember(message.content) { runCatching { JSONArray(message.content) }.getOrNull() }
    val rawText = if (parsed != null) {
        buildString {
            for (i in 0 until parsed.length()) {
                val part = parsed.optJSONObject(i) ?: continue
                if (part.optString("type") == "text") append(part.optString("text"))
            }
        }
    } else {
        message.content
    }
    // Служебный разбор фото уходит модели в контексте, но в пузыре показываем
    // только чистый текст пользователя и пометку о прикреплённом изображении.
    val text = remember(rawText) { visibleUserText(rawText) }
    val images = if (parsed != null) {
        (0 until parsed.length()).count { parsed.optJSONObject(it)?.optString("type") == "image_url" }
    } else {
        0
    }
    var editing by remember(message.id) { mutableStateOf(false) }
    var draft by remember(message.id) { mutableStateOf(text) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Surface(
            color = SubQAccentSoft,
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 4.dp, bottomStart = 18.dp),
            border = BorderStroke(1.dp, SubQAccentDim),
            modifier = Modifier.fillMaxWidth(if (editing) 0.92f else 0.86f)
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                if (editing) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        maxLines = 6,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = SubQText),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = {
                            draft = text
                            editing = false
                        }) {
                            Text("Отмена", color = SubQMuted)
                        }
                        TextButton(
                            onClick = {
                                val trimmed = draft.trim()
                                if (trimmed.isNotEmpty()) {
                                    onEdit(trimmed)
                                    editing = false
                                }
                            }
                        ) {
                            Text("Сохранить", color = SubQAccent)
                        }
                    }
                } else {
                    SelectionContainer {
                        Column {
                            if (text.isNotBlank()) {
                                Text(text, color = SubQText, style = MaterialTheme.typography.bodyLarge)
                            }
                            if (images > 0) {
                                Text(
                                    "IMG · $images изображение(й)",
                                    color = SubQAccent,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            "Изменить",
                            style = MaterialTheme.typography.labelSmall,
                            color = SubQMuted,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    draft = text
                                    editing = true
                                }
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantBubble(
    message: UiMessage,
    onPreview: (code: String, language: String) -> Unit,
    text: String = message.content,
    first: Boolean = true,
    last: Boolean = true
) {
    var reasoningOpen by remember { mutableStateOf(false) }
    // Лёгкая матовая карточка вместо стекла с blur: лента скроллится в 60 FPS на Helio G99.
    Surface(
        color = SubQSurface.copy(alpha = 0.78f),
        shape = RoundedCornerShape(
            topStart = if (first) 22.dp else 2.dp,
            topEnd = if (first) 22.dp else 2.dp,
            bottomStart = if (last) 22.dp else 2.dp,
            bottomEnd = if (last) 22.dp else 2.dp
        ),
        border = if (first || last) BorderStroke(1.dp, SubQBorder) else null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            Modifier.padding(
                horizontal = 14.dp,
                vertical = if (first) 8.dp else 3.dp
            )
        ) {
            if (first && message.reasoning.isNotBlank()) {
                ReasoningBlock(
                    text = message.reasoning,
                    expanded = reasoningOpen,
                    onToggle = { reasoningOpen = !reasoningOpen }
                )
                Spacer(Modifier.height(4.dp))
            }
            SelectionContainer {
                MarkdownLite(text, onPreview = onPreview, previewSource = message.content)
            }
            if (last && message.content.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                CopyChip(
                    text = message.content,
                    compact = true,
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }
    }
}

@Composable
private fun SummaryBubble(message: UiMessage) {
    val s = LocalAppStrings.current
    var expanded by remember { mutableStateOf(true) }
    Surface(
        color = SubQAccent.copy(alpha = 0.06f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, SubQAccentDim),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 26.dp)
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    s.t("Контекст сжат · сводка", "Context compressed · summary"),
                    style = MaterialTheme.typography.labelLarge,
                    color = SubQAccent,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = SubQMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
            if (expanded) {
                Spacer(Modifier.height(6.dp))
                SelectionContainer {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodySmall,
                        color = SubQText
                    )
                }
            }
        }
    }
}

@Composable
private fun ReasoningBlock(text: String, expanded: Boolean, onToggle: () -> Unit) {
    val s = LocalAppStrings.current
    Surface(
        color = SubQSurfaceHigh,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, SubQBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 24.dp)
                    .clickable(onClick = onToggle),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    s.t("Рассуждения", "Reasoning"),
                    style = MaterialTheme.typography.labelMedium,
                    color = SubQAccent,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = SubQMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
            if (expanded) {
                Spacer(Modifier.height(3.dp))
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    color = SubQMuted,
                    fontFamily = CodeFontFamily,
                    modifier = Modifier
                        .heightIn(max = 240.dp)
                        .verticalEdgeFade()
                        .verticalScroll(rememberScrollState())
                )
            }
        }
    }
}

@Composable
private fun ToolMessageCard(
    message: UiMessage,
    onPreview: (code: String, language: String) -> Unit
) {
    val preview = remember(message.toolArgs) {
        val args = runCatching { JSONObject(message.toolArgs.orEmpty()) }.getOrNull()
        val path = args?.optString("path").orEmpty()
        val lang = when {
            path.endsWith(".svg", ignoreCase = true) -> "svg"
            path.endsWith(".html", ignoreCase = true) || path.endsWith(".htm", ignoreCase = true) -> "html"
            else -> null
        }
        val content = args?.optString("content").orEmpty().ifBlank { args?.optString("new_string").orEmpty() }
        if (lang != null && content.isNotBlank()) PreviewContent(content, lang) else null
    }
    ToolCardView(
        name = message.toolName ?: "tool",
        arguments = message.toolArgs.orEmpty(),
        result = message.toolResult,
        running = false,
        preview = preview,
        onPreview = onPreview
    )
}

@Composable
private fun ToolCardView(
    name: String,
    arguments: String,
    result: String?,
    running: Boolean,
    preview: PreviewContent? = null,
    onPreview: ((code: String, language: String) -> Unit)? = null
) {
    val s = LocalAppStrings.current
    var expanded by remember { mutableStateOf(false) }
    Surface(
        color = SubQSurfaceHigh,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, SubQAccentDim),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 24.dp)
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    if (running) Icons.Default.PlayArrow else Icons.Default.Check,
                    contentDescription = null,
                    tint = SubQAccent,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = name,
                    fontFamily = CodeFontFamily,
                    fontSize = 12.sp,
                    color = SubQAccent,
                    modifier = Modifier.weight(1f)
                )
                if (preview != null && onPreview != null) {
                    PreviewChip(onClick = { onPreview(preview.code, preview.language) })
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    if (running) s.t("выполняется", "running") else s.t("готово", "done"),
                    style = MaterialTheme.typography.labelSmall,
                    color = SubQMuted
                )
                Icon(
                    if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = SubQMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
            if (expanded) {
                Spacer(Modifier.height(6.dp))
                Column(
                    Modifier
                        .heightIn(max = 260.dp)
                        .verticalEdgeFade()
                        .verticalScroll(rememberScrollState())
                ) {
                    if (arguments.isNotBlank()) {
                        Text(
                            arguments.take(1200),
                            fontFamily = CodeFontFamily,
                            fontSize = 10.sp,
                            color = SubQMuted
                        )
                    }
                    result?.let {
                        Spacer(Modifier.height(6.dp))
                        Text(it.take(2000), fontFamily = CodeFontFamily, fontSize = 10.sp, color = SubQText)
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamingHead(state: ChatUiState) {
    val s = LocalAppStrings.current
    Surface(
        color = SubQSurface.copy(alpha = 0.78f),
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 2.dp, bottomEnd = 2.dp),
        border = BorderStroke(1.dp, SubQAccentDim),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (state.streamingReasoning.isNotBlank()) {
                Surface(
                    color = SubQSurfaceHigh,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, SubQBorder)
                ) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 5.dp)) {
                        Text(
                            s.t("Рассуждения", "Reasoning"),
                            style = MaterialTheme.typography.labelMedium,
                            color = SubQAccent
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            state.streamingReasoning,
                            fontFamily = CodeFontFamily,
                            fontSize = 10.sp,
                            color = SubQMuted,
                            maxLines = 6,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            state.streamingTools.forEach { tool ->
                ToolCardView(
                    name = tool.name,
                    arguments = tool.arguments,
                    result = tool.result,
                    running = true
                )
            }
        }
    }
}

@Composable
private fun StreamingTextChunk(
    text: String,
    first: Boolean,
    last: Boolean,
    onPreview: (code: String, language: String) -> Unit,
    previewSource: String = text
) {
    Surface(
        color = SubQSurface.copy(alpha = 0.78f),
        shape = RoundedCornerShape(
            topStart = if (first) 22.dp else 2.dp,
            topEnd = if (first) 22.dp else 2.dp,
            bottomStart = if (last) 22.dp else 2.dp,
            bottomEnd = if (last) 22.dp else 2.dp
        ),
        border = if (first || last) BorderStroke(1.dp, SubQAccentDim) else null,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            Modifier.padding(
                horizontal = 14.dp,
                vertical = if (first) 8.dp else 3.dp
            )
        ) {
            SelectionContainer {
                MarkdownLite(text, onPreview = onPreview, previewSource = previewSource)
            }
        }
    }
}

@Composable
private fun StreamingDotsCard() {
    Surface(
        color = SubQSurface.copy(alpha = 0.78f),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, SubQAccentDim),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(Modifier.padding(14.dp)) { StreamingDots() }
    }
}

@Composable
private fun StreamingDots() {
    val transition = rememberInfiniteTransition(label = "dots")
    val alpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "alpha"
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(8.dp)
                .alpha(alpha)
                .background(SubQAccent, CircleShape)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            LocalAppStrings.current.t("Falke думает…", "Falke is thinking…"),
            color = SubQMuted,
            style = MaterialTheme.typography.bodySmall
        )
    }
}

// ---------------- Телеметрия агента и подтверждения ----------------

private fun formatElapsed(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    val minutes = total / 60
    val seconds = total % 60
    return if (minutes > 0) "${minutes}м ${seconds}с" else "${seconds}с"
}

@Composable
private fun rememberElapsed(state: ChatUiState): Long {
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state.isStreaming, state.agentStartedAt) {
        while (state.isStreaming && state.agentStartedAt > 0) {
            now = System.currentTimeMillis()
            delay(1000)
        }
        now = System.currentTimeMillis()
    }
    return if (state.isStreaming && state.agentStartedAt > 0) {
        (now - state.agentStartedAt).coerceAtLeast(0)
    } else {
        state.agentElapsedMs
    }
}

@Composable
private fun AgentTelemetryCard(state: ChatUiState) {
    val s = LocalAppStrings.current
    var expanded by remember { mutableStateOf(false) }
    val elapsed = rememberElapsed(state)
    val actions = state.agentActions
    val reads = actions.count { it.name == "read_file" || it.name == "list_files" }
    val searches = actions.count { it.name == "search_text" }
    val edits = actions.count { it.name in setOf("write_file", "edit_file", "delete_file") }
    val commands = actions.count { it.name == "run_shell" }
    val gitOps = actions.count { it.name.startsWith("git_") }
    val summary = buildList {
        if (reads > 0) add(s.t("Файлы прочитаны $reads раз", "Files read: $reads"))
        if (searches > 0) add(s.t("Поиск выполнен $searches раз", "Searches: $searches"))
        if (edits > 0) add(s.t("Файлы изменены $edits раз", "Files changed: $edits"))
        if (commands > 0) add(s.t("Команды выполнены $commands раз", "Commands run: $commands"))
        if (gitOps > 0) add(s.t("Git-операции $gitOps раз", "Git operations: $gitOps"))
    }.joinToString(" · ")

    GlassCard(borderColor = if (state.isStreaming) SubQAccentDim else SubQBorder) {
        Column(
            Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (state.isStreaming) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(12.dp),
                        strokeWidth = 1.5.dp,
                        color = SubQAccent
                    )
                } else {
                    Icon(
                        Icons.Default.Check,
                        contentDescription = null,
                        tint = SubQAccent,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    state.agentStage.ifBlank {
                        if (state.isStreaming) s.t("Думаю…", "Thinking…")
                        else s.t("Задача завершена", "Task complete")
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = SubQText,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    formatElapsed(elapsed),
                    style = MaterialTheme.typography.labelSmall,
                    color = SubQMuted
                )
            }
            if (summary.isNotBlank()) {
                Text(
                    summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = SubQMuted
                )
            }
            if (actions.isNotEmpty()) {
                TextButton(
                    onClick = { expanded = !expanded },
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Icon(
                        if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        tint = SubQAccent,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (expanded) s.t("Свернуть", "Collapse") else s.t("Развернуть", "Expand"),
                        style = MaterialTheme.typography.labelSmall,
                        color = SubQAccent
                    )
                }
                if (expanded) {
                    Column(
                        Modifier
                            .heightIn(max = 260.dp)
                            .verticalEdgeFade()
                            .verticalScroll(rememberScrollState())
                    ) {
                        actions.forEachIndexed { index, action ->
                            Column(Modifier.fillMaxWidth()) {
                                Text(
                                    "${index + 1}. ${action.name}",
                                    fontFamily = CodeFontFamily,
                                    fontSize = 11.sp,
                                    color = if (action.ok) SubQAccent else SubQError
                                )
                                Text(
                                    action.arguments.take(300),
                                    fontFamily = CodeFontFamily,
                                    fontSize = 10.sp,
                                    color = SubQMuted
                                )
                                Text(
                                    action.result.take(500),
                                    fontFamily = CodeFontFamily,
                                    fontSize = 10.sp,
                                    color = SubQText
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ApprovalCard(request: ApprovalRequest, onDecision: (ApprovalDecision) -> Unit) {
    val s = LocalAppStrings.current
    Surface(
        color = SubQSurfaceHigh,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, SubQAccentDim),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.Lock,
                    contentDescription = null,
                    tint = SubQAccent,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    s.t("Требуется подтверждение", "Confirmation required"),
                    style = MaterialTheme.typography.titleSmall,
                    color = SubQText,
                    modifier = Modifier.weight(1f)
                )
            }
            Text(
                request.reason,
                style = MaterialTheme.typography.bodySmall,
                color = SubQMuted
            )
            Text(
                "${request.toolName}  ${request.arguments.take(400)}",
                fontFamily = CodeFontFamily,
                fontSize = 10.sp,
                color = SubQText
            )
            Button(
                onClick = { onDecision(ApprovalDecision.ONCE) },
                colors = ButtonDefaults.buttonColors(containerColor = SubQAccent, contentColor = SubQBlack),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(s.t("Разрешить один раз", "Allow once"))
            }
            OutlinedButton(
                onClick = { onDecision(ApprovalDecision.CHAT) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(s.t("Разрешить в этом чате", "Allow in this chat"), color = SubQAccent)
            }
            TextButton(
                onClick = { onDecision(ApprovalDecision.DENY) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(s.t("Отклонить", "Deny"), color = SubQError)
            }
        }
    }
}

/** Карточка ask_user: вопрос, 2–4 варианта (одиночный или множественный) и своё поле. */
@Composable
private fun AskUserCard(
    request: AskUserRequest,
    onAnswer: (Map<Int, Set<String>>, Map<Int, String>) -> Unit,
    onSkip: () -> Unit
) {
    val s = LocalAppStrings.current
    val selections = remember(request.callId) { mutableStateMapOf<Int, Set<String>>() }
    val comments = remember(request.callId) { mutableStateMapOf<Int, String>() }
    Surface(
        color = SubQSurfaceHigh,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, SubQAccentDim),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "?",
                    style = MaterialTheme.typography.titleSmall,
                    color = SubQAccent
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    s.t("Уточнение", "Clarification"),
                    style = MaterialTheme.typography.titleSmall,
                    color = SubQText,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    s.t("агент ждёт", "agent is waiting"),
                    style = MaterialTheme.typography.labelSmall,
                    color = SubQMuted
                )
            }
            request.questions.forEachIndexed { index, question ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = question.header.ifBlank { s.t("Вопрос ${index + 1}", "Question ${index + 1}") },
                        style = MaterialTheme.typography.labelSmall,
                        color = SubQAccent
                    )
                    Text(
                        text = question.question,
                        style = MaterialTheme.typography.bodyMedium,
                        color = SubQText
                    )
                    question.options.forEach { option ->
                        val selected = selections[index]?.contains(option.label) == true
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) SubQAccentSoft else SubQSurface)
                                .border(
                                    1.dp,
                                    if (selected) SubQAccentDim else SubQBorder,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    val current = selections[index].orEmpty()
                                    selections[index] = when {
                                        question.multiSelect ->
                                            if (selected) current - option.label else current + option.label
                                        selected -> emptySet()
                                        else -> setOf(option.label)
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier
                                    .size(16.dp)
                                    .clip(if (question.multiSelect) RoundedCornerShape(4.dp) else CircleShape)
                                    .border(
                                        1.dp,
                                        if (selected) SubQAccent else SubQMuted,
                                        if (question.multiSelect) RoundedCornerShape(4.dp) else CircleShape
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                if (selected) {
                                    Box(
                                        Modifier
                                            .size(8.dp)
                                            .background(
                                                SubQAccent,
                                                if (question.multiSelect) RoundedCornerShape(2.dp) else CircleShape
                                            )
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SubQText
                                )
                                if (option.description.isNotBlank()) {
                                    Text(
                                        text = option.description,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SubQMuted
                                    )
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = comments[index].orEmpty(),
                        onValueChange = { comments[index] = it },
                        placeholder = {
                            Text(
                                s.t("Уточнить детали…", "Add details…"),
                                color = SubQMuted,
                                fontSize = 12.sp
                            )
                        },
                        textStyle = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = { onAnswer(selections.toMap(), comments.toMap()) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SubQAccent,
                        contentColor = SubQBlack
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(s.t("Ответить", "Answer"))
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onSkip) {
                    Text(s.t("Пропустить", "Skip"), color = SubQMuted)
                }
            }
        }
    }
}

/** Пауза Loop Guard: одинаковые вызовы или одна и та же ошибка трижды подряд. */
@Composable
private fun LoopGuardCard(pause: LoopGuardPause, onAction: (LoopGuardAction) -> Unit) {
    val s = LocalAppStrings.current
    Surface(
        color = SubQSurfaceHigh,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, SubQAccentDim),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("⏸", style = MaterialTheme.typography.titleSmall, color = SubQAccent)
                Spacer(Modifier.width(8.dp))
                Text(
                    s.t("Защита от цикла", "Loop guard"),
                    style = MaterialTheme.typography.titleSmall,
                    color = SubQText,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    pause.toolName,
                    style = MaterialTheme.typography.labelSmall,
                    color = SubQMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = if (pause.reason == LoopGuardReason.REPEATED_ARGS) {
                    s.t(
                        "Агент трижды подряд вызвал один и тот же инструмент с одинаковыми аргументами.",
                        "The agent called the same tool with identical arguments three times in a row."
                    )
                } else {
                    s.t(
                        "Одна и та же ошибка повторилась три раза подряд.",
                        "The same error repeated three times in a row."
                    )
                },
                style = MaterialTheme.typography.bodySmall,
                color = SubQMuted
            )
            Text(
                text = pause.errorText.take(600),
                fontFamily = CodeFontFamily,
                fontSize = 10.sp,
                color = SubQText
            )
            Button(
                onClick = { onAction(LoopGuardAction.CONTINUE) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = SubQAccent,
                    contentColor = SubQBlack
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(s.t("Продолжить ещё 3 попытки", "Continue 3 more attempts"))
            }
            OutlinedButton(
                onClick = { onAction(LoopGuardAction.HINT) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(s.t("Дать подсказку", "Give a hint"), color = SubQAccent)
            }
            TextButton(
                onClick = { onAction(LoopGuardAction.STOP) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(s.t("Остановить агента", "Stop agent"), color = SubQError)
            }
        }
    }
}
