package com.example.subq_code.ui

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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.subq_code.ui.theme.CodeFontFamily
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
    onPreview: (code: String, language: String) -> Unit = { _, _ -> }
) {
    val listState = rememberLazyListState()
    val itemCount = state.messages.size + if (state.isStreaming) 1 else 0

    LaunchedEffect(state.messages.size, state.streamingText.length, state.streamingReasoning.length) {
        // Держим низ ленты только если пользователь и так у нижнего края:
        // scrollToItem вместо анимации не грузит кадры на каждом токене стрима.
        if (itemCount > 0) {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            if (lastVisible >= itemCount - 2) listState.scrollToItem(itemCount - 1)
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

    Column(modifier.fillMaxSize()) {
        state.error?.let { Banner(it, isError = true, onDismiss = onDismissError) }
        state.notice?.let { Banner(it, isError = false, onDismiss = onDismissNotice) }
        if (state.isStreaming && state.status != null) {
            Text(
                text = state.status,
                style = MaterialTheme.typography.labelSmall,
                color = SubQAccent,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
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
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (state.messages.isEmpty() && !state.isStreaming) {
                        item { EmptyState() }
                    }
                    items(
                        state.messages,
                        key = { it.id },
                        contentType = { it.role.name }
                    ) { message ->
                        when (message.role) {
                            MessageRole.USER -> UserBubble(message)
                            MessageRole.TOOL -> ToolMessageCard(message, onPreview)
                            MessageRole.SUMMARY -> SummaryBubble(message)
                            MessageRole.ASSISTANT -> AssistantBubble(message, onPreview)
                        }
                    }
                    if (state.isStreaming) {
                        item { StreamingBubble(state, onPreview) }
                    }
                    if (state.isStreaming || state.agentActions.isNotEmpty()) {
                        item(key = "agent_telemetry") { AgentTelemetryCard(state) }
                    }
                    state.approval?.let { approval ->
                        item(key = "approval_${approval.id}") {
                            ApprovalCard(approval, onApproval)
                        }
                    }
                }
            }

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

            // Перелёт SubQ Bug: крупный на стартовом экране → компактный в углу чата.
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

@Composable
private fun Banner(text: String, isError: Boolean, onDismiss: () -> Unit) {
    val color = if (isError) SubQError else SubQAccent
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
            IconButton(onClick = onDismiss, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(Icons.Default.Close, contentDescription = "Закрыть", tint = color, modifier = Modifier.size(14.dp))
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
        Spacer(Modifier.height(160.dp))
        Spacer(Modifier.height(14.dp))
        Greeting()
        Spacer(Modifier.height(10.dp))
        Text(
            "SubQ Code · мобильный ИИ-агент разработчика",
            style = MaterialTheme.typography.bodySmall,
            color = SubQMuted,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        VersionBadge()
        Spacer(Modifier.height(22.dp))
        Text(
            "Спросите что-нибудь или попросите создать файлы проекта в песочнице.",
            style = MaterialTheme.typography.bodyMedium,
            color = SubQMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 32.dp)
        )
    }
}

@Composable
private fun UserBubble(message: UiMessage) {
    val parsed = remember(message.content) { runCatching { JSONArray(message.content) }.getOrNull() }
    val text = if (parsed != null) {
        buildString {
            for (i in 0 until parsed.length()) {
                val part = parsed.optJSONObject(i) ?: continue
                if (part.optString("type") == "text") append(part.optString("text"))
            }
        }
    } else {
        message.content
    }
    val images = if (parsed != null) {
        (0 until parsed.length()).count { parsed.optJSONObject(it)?.optString("type") == "image_url" }
    } else {
        0
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        Surface(
            color = SubQAccentSoft,
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 4.dp, bottomStart = 18.dp),
            border = BorderStroke(1.dp, SubQAccentDim)
        ) {
            Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                SelectionContainer {
                    Column {
                        if (text.isNotBlank()) {
                            Text(text, color = SubQText, style = MaterialTheme.typography.bodyLarge)
                        }
                        if (images > 0) {
                            Text(
                                "📎 $images изображение(й)",
                                color = SubQAccent,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantBubble(
    message: UiMessage,
    onPreview: (code: String, language: String) -> Unit
) {
    var reasoningOpen by remember { mutableStateOf(false) }
    // Лёгкая матовая карточка вместо стекла с blur: лента скроллится в 60 FPS на Helio G99.
    Surface(
        color = SubQSurface.copy(alpha = 0.78f),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(1.dp, SubQBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(14.dp)) {
            SelectionContainer {
                Column {
                    if (message.reasoning.isNotBlank()) {
                        ReasoningBlock(
                            text = message.reasoning,
                            expanded = reasoningOpen,
                            onToggle = { reasoningOpen = !reasoningOpen }
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    MarkdownLite(message.content, onPreview = onPreview)
                }
            }
            if (message.content.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                CopyChip(
                    text = message.content,
                    modifier = Modifier.align(Alignment.End)
                )
            }
        }
    }
}

@Composable
private fun SummaryBubble(message: UiMessage) {
    var expanded by remember { mutableStateOf(true) }
    Surface(
        color = SubQAccent.copy(alpha = 0.06f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, SubQAccentDim),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Контекст сжат · сводка",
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
    Surface(
        color = SubQSurfaceHigh,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, SubQBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.fillMaxWidth().padding(10.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onToggle),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Рассуждения",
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
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    color = SubQMuted,
                    fontFamily = CodeFontFamily,
                    modifier = Modifier
                        .heightIn(max = 260.dp)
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
    var expanded by remember { mutableStateOf(false) }
    Surface(
        color = SubQSurfaceHigh,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, SubQAccentDim),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.fillMaxWidth().padding(10.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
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
                    if (running) "выполняется" else "готово",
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
private fun StreamingBubble(
    state: ChatUiState,
    onPreview: (code: String, language: String) -> Unit
) {
    GlassCard(borderColor = SubQAccentDim) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.streamingReasoning.isNotBlank()) {
                Surface(
                    color = SubQSurfaceHigh,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, SubQBorder)
                ) {
                    Column(Modifier.fillMaxWidth().padding(10.dp)) {
                        Text(
                            "Рассуждения",
                            style = MaterialTheme.typography.labelLarge,
                            color = SubQAccent
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            state.streamingReasoning,
                            fontFamily = CodeFontFamily,
                            fontSize = 11.sp,
                            color = SubQMuted,
                            maxLines = 8,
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
            if (state.streamingText.isNotBlank()) {
                SelectionContainer { MarkdownLite(state.streamingText, onPreview = onPreview) }
            } else if (state.streamingReasoning.isBlank() && state.streamingTools.isEmpty()) {
                StreamingDots()
            }
        }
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
        Text("SubQ думает…", color = SubQMuted, style = MaterialTheme.typography.bodySmall)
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
    var expanded by remember { mutableStateOf(false) }
    val elapsed = rememberElapsed(state)
    val actions = state.agentActions
    val reads = actions.count { it.name == "read_file" || it.name == "list_files" }
    val searches = actions.count { it.name == "search_text" }
    val edits = actions.count { it.name in setOf("write_file", "edit_file", "delete_file") }
    val commands = actions.count { it.name == "run_shell" }
    val gitOps = actions.count { it.name.startsWith("git_") }
    val summary = buildList {
        if (reads > 0) add("Файлы прочитаны $reads раз")
        if (searches > 0) add("Поиск выполнен $searches раз")
        if (edits > 0) add("Файлы изменены $edits раз")
        if (commands > 0) add("Команды выполнены $commands раз")
        if (gitOps > 0) add("Git-операции $gitOps раз")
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
                    state.agentStage.ifBlank { if (state.isStreaming) "Думаю…" else "Задача завершена" },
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
                        if (expanded) "Свернуть" else "Развернуть",
                        style = MaterialTheme.typography.labelSmall,
                        color = SubQAccent
                    )
                }
                if (expanded) {
                    Column(
                        Modifier
                            .heightIn(max = 260.dp)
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
                    "Требуется подтверждение",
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
                Text("Разрешить один раз")
            }
            OutlinedButton(
                onClick = { onDecision(ApprovalDecision.CHAT) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Разрешить в этом чате", color = SubQAccent)
            }
            TextButton(
                onClick = { onDecision(ApprovalDecision.DENY) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Отклонить", color = SubQError)
            }
        }
    }
}
