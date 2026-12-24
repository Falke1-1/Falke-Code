package com.example.subq_code.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.example.subq_code.data.PricingCatalog
import com.example.subq_code.data.ThinkingMode
import com.example.subq_code.ui.theme.SerifFontFamily
import com.example.subq_code.ui.theme.SubQAccent
import com.example.subq_code.ui.theme.SubQBlack
import com.example.subq_code.ui.theme.SubQBorder
import com.example.subq_code.ui.theme.SubQError
import com.example.subq_code.ui.theme.SubQGlassDense
import com.example.subq_code.ui.theme.SubQMuted
import com.example.subq_code.ui.theme.SubQNeonSoft
import com.example.subq_code.ui.theme.SubQSurface
import com.example.subq_code.ui.theme.SubQSurfaceHigh
import com.example.subq_code.ui.theme.SubQText
import com.example.subq_code.ui.theme.SubQWarning

@Composable
private fun ContextRing(percent: Float, diameter: Dp = 20.dp) {
    val color = when {
        percent >= 0.8f -> SubQError
        percent >= 0.6f -> SubQWarning
        else -> SubQAccent
    }
    Canvas(Modifier.size(diameter)) {
        val stroke = 2.5.dp.toPx()
        val inset = stroke / 2f
        val arcSize = Size(this.size.width - stroke, this.size.height - stroke)
        drawArc(
            color = SubQBorder,
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = 360f * percent.coerceIn(0f, 1f),
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
    }
}

private val TuiBlue = Color(0xFF3B82F6)
private val TuiIdle = Color(0xFF2A3142)

/**
 * Чистая тонкая рамка капсулы ввода в духе Qwen Code:
 * спокойный серый контур в покое и синий #3B82F6 при фокусе/генерации.
 */
@Composable
fun TuiFrameBorder(
    active: Boolean,
    radius: Dp,
    modifier: Modifier = Modifier
) {
    val intensity by animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
        label = "intensity"
    )
    Canvas(modifier) {
        val stroke = 1.dp.toPx()
        val inset = stroke / 2f
        val corner = radius.toPx().coerceAtMost(minOf(size.width, size.height) / 2f)
        val color = lerp(TuiIdle, TuiBlue, intensity)
        val path = Path().apply {
            addRoundRect(
                RoundRect(
                    inset,
                    inset,
                    size.width - inset,
                    size.height - inset,
                    CornerRadius(corner, corner)
                )
            )
        }
        drawPath(
            path = path,
            color = color.copy(alpha = 0.85f + 0.15f * intensity),
            style = Stroke(width = stroke)
        )
    }
}

/**
 * Матричный пиксельный спиннер Qwen Code: сетка микро-квадратов,
 * по которой бежит световая волна.
 */
@Composable
fun MatrixPixelSpinner(
    modifier: Modifier = Modifier,
    columns: Int = 4,
    rows: Int = 3,
    cell: Dp = 2.5.dp,
    gap: Dp = 1.5.dp,
    color: Color = SubQNeonSoft
) {
    val transition = rememberInfiniteTransition(label = "matrix")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing)),
        label = "matrixPhase"
    )
    Canvas(
        modifier.size(
            width = (cell + gap) * columns,
            height = (cell + gap) * rows
        )
    ) {
        val side = cell.toPx()
        val space = gap.toPx()
        for (row in 0 until rows) {
            for (column in 0 until columns) {
                val wave = ((phase - (column + row) * 0.09f) % 1f + 1f) % 1f
                val light = (1f - kotlin.math.abs(wave - 0.5f) * 2f).coerceIn(0f, 1f)
                drawRoundRect(
                    color = color.copy(alpha = 0.10f + 0.90f * light),
                    topLeft = Offset(column * (side + space), row * (side + space)),
                    size = Size(side, side),
                    cornerRadius = CornerRadius(side * 0.25f)
                )
            }
        }
    }
}

/** Вариант режима мышления для чипа и выпадающей карточки. */
private data class ThinkingModeOption(
    val mode: ThinkingMode,
    val short: String,
    val title: String,
    val hint: String
)

@Composable
private fun thinkingModeOptions(): List<ThinkingModeOption> {
    val s = LocalAppStrings.current
    return listOf(
        ThinkingModeOption(
            ThinkingMode.AUTO,
            s.t("Авто", "Auto"),
            s.t("Авто", "Auto"),
            s.t(
                "сам выбирает скорость под сложность задачи",
                "picks speed to match the task"
            )
        ),
        ThinkingModeOption(
            ThinkingMode.FAST,
            s.t("Быстро", "Fast"),
            s.t("Быстро", "Fast"),
            s.t(
                "мгновенный ответ без лишних инструментов",
                "instant answer without extra tools"
            )
        ),
        ThinkingModeOption(
            ThinkingMode.DEEP,
            s.t("Глубокое", "Deep"),
            s.t("Глубокое мышление", "Deep thinking"),
            s.t("полный анализ и все инструменты", "full analysis with every tool")
        )
    )
}

@Composable
private fun ThinkingModeSwitch(mode: ThinkingMode, onSelect: (ThinkingMode) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    var menuMounted by remember { mutableStateOf(false) }
    val menuProgress by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "thinkingModeMenu"
    )
    LaunchedEffect(expanded, menuProgress) {
        if (expanded) {
            menuMounted = true
        } else if (menuProgress < 0.02f) {
            menuMounted = false
        }
    }
    val options = thinkingModeOptions()
    val current = options.first { it.mode == mode }.short
    Box {
        Surface(
            color = SubQSurfaceHigh,
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(1.dp, SubQBorder),
            modifier = Modifier.clickable { expanded = true }
        ) {
            Row(
                Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = current,
                    style = MaterialTheme.typography.labelSmall,
                    color = SubQAccent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = "▾",
                    style = MaterialTheme.typography.labelSmall,
                    color = SubQMuted
                )
            }
        }
        if (menuMounted) {
            Popup(
                popupPositionProvider = remember { AboveAnchorPopupPositionProvider() },
                onDismissRequest = { expanded = false },
                properties = PopupProperties(focusable = true)
            ) {
                Box(
                    Modifier.graphicsLayer {
                        alpha = menuProgress
                        val scale = 0.92f + 0.08f * menuProgress
                        scaleX = scale
                        scaleY = scale
                        transformOrigin = TransformOrigin(0.5f, 1f)
                    }
                ) {
                    ThinkingModeMenu(
                        title = LocalAppStrings.current.t("Режим мышления", "Thinking mode"),
                        options = options,
                        selected = mode,
                        onSelect = {
                            expanded = false
                            onSelect(it)
                        }
                    )
                }
            }
        }
    }
}

/** Стеклянная карточка выбора режима в стиле «Использование контекста». */
@Composable
private fun ThinkingModeMenu(
    title: String,
    options: List<ThinkingModeOption>,
    selected: ThinkingMode,
    onSelect: (ThinkingMode) -> Unit
) {
    Surface(
        color = Color.Transparent,
        shape = RoundedCornerShape(18.dp),
        shadowElevation = 18.dp,
        modifier = Modifier.width(300.dp)
    ) {
        Column(
            Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(SubQGlassDense)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.08f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.14f)
                        )
                    )
                )
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.24f),
                            SubQBorder.copy(alpha = 0.85f)
                        )
                    ),
                    shape = RoundedCornerShape(18.dp)
                )
                .padding(vertical = 14.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = SubQText,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            Spacer(Modifier.height(8.dp))
            options.forEach { option ->
                val active = option.mode == selected
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(option.mode) }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = option.title,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                        ),
                        color = if (active) SubQAccent else SubQText
                    )
                    Text(
                        text = option.hint,
                        style = MaterialTheme.typography.bodySmall,
                        color = SubQMuted
                    )
                }
            }
        }
    }
}

private fun shortModelLabel(id: String): String {
    if (id.isBlank()) return "модель"
    val short = id.substringAfterLast('/').ifBlank { id }
    return if (short.length > 20) short.take(19) + "…" else short
}

@Composable
fun InputCapsule(
    text: String,
    onTextChange: (String) -> Unit,
    attachments: List<Attachment>,
    thinkingMode: ThinkingMode,
    modelId: String,
    isStreaming: Boolean,
    status: String?,
    contextTokens: Int,
    contextPercent: Float,
    contextLimit: Int,
    /** Попадания в prompt cache в последнем запросе (0 — индикатор скрыт). */
    cachedTokens: Int = 0,
    contextLayers: List<ContextLayer> = emptyList(),
    /** Стоимость активного чата по завершённым запросам и живая оценка стрима, USD. */
    costUsd: Double = 0.0,
    liveCostUsd: Double = 0.0,
    savedUsd: Double = 0.0,
    usdRubRate: Double = 90.0,
    bugMood: BugMood,
    isCompressing: Boolean,
    onCompress: () -> Unit,
    onAttach: () -> Unit,
    onRemoveAttachment: (Int) -> Unit,
    onSelectThinkingMode: (ThinkingMode) -> Unit,
    onOpenModelPicker: () -> Unit,
    onOpenUsage: () -> Unit = {},
    focusRequestAt: Long = 0L,
    /** false: системные отступы (ime/navigation) уже держит родительский контейнер. */
    applyInsets: Boolean = true,
    onSend: () -> Unit,
    onStop: () -> Unit
) {
    val s = LocalAppStrings.current
    var isFocused by remember { mutableStateOf(false) }
    val inputFocusRequester = remember { FocusRequester() }
    LaunchedEffect(focusRequestAt) {
        if (focusRequestAt > 0) runCatching { inputFocusRequester.requestFocus() }
    }
    var showContextUsage by remember { mutableStateOf(false) }
    var contextPopupMounted by remember { mutableStateOf(false) }
    val popoverProgress by animateFloatAsState(
        targetValue = if (showContextUsage) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "contextPopover"
    )
    LaunchedEffect(showContextUsage, popoverProgress) {
        if (showContextUsage) {
            contextPopupMounted = true
        } else if (popoverProgress < 0.02f) {
            contextPopupMounted = false
        }
    }
    val tokensLabel = formatTokenShort(contextTokens)
    val hasLimit = contextLimit > 0
    val limitLabel = if (hasLimit) formatTokenShort(contextLimit) else s.t("авто", "auto")
    val spentUsd = (costUsd + liveCostUsd).coerceAtLeast(0.0)
    // Живая оценка помечается ≈: точная сумма приходит из usage после ответа.
    val costLabel = if (spentUsd > 0.0) {
        " · " + (if (liveCostUsd > 0.0) "≈" else "") + PricingCatalog.formatUsd(spentUsd)
    } else {
        ""
    }
    // Cache 98% · Saved $0.18 — скрывается при 0% попаданий.
    val cacheLabel = com.example.subq_code.data.PromptCachePolicy
        .cacheIndicatorLabel(contextTokens, cachedTokens, savedUsd)
        ?.let { " · $it" }
        .orEmpty()
    Surface(color = Color.Transparent) {
        Column(
            Modifier
                .fillMaxWidth()
                .then(if (applyInsets) Modifier.navigationBarsPadding().imePadding() else Modifier)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            if (status != null || isStreaming) {
                Row(
                    Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isStreaming) {
                        SubQBug(
                            mood = bugMood,
                            compact = true,
                            modifier = Modifier.size(width = 34.dp, height = 24.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = status ?: s.t("Генерация…", "Generating…"),
                        style = MaterialTheme.typography.labelSmall,
                        color = SubQAccent
                    )
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box {
                    // Плотная тёмно-синяя стеклянная пилюля под строкой контекста:
                    // цифры и стоимость читаются поверх любых карточек при скролле.
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xE60A111E))
                            .border(
                                0.5.dp,
                                FalkeIceBorder.copy(alpha = 0.35f),
                                RoundedCornerShape(50)
                            )
                            .padding(horizontal = 10.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showContextUsage = true }
                                .padding(2.dp)
                        ) {
                            ContextRing(percent = contextPercent)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (hasLimit) {
                                s.t(
                                    "Контекст ${formatContextPercent(contextPercent)} · $tokensLabel / $limitLabel",
                                    "Context ${formatContextPercent(contextPercent)} · $tokensLabel / $limitLabel"
                                ) + costLabel + cacheLabel
                            } else {
                                s.t("Контекст · $tokensLabel / $limitLabel", "Context · $tokensLabel / $limitLabel") +
                                    costLabel + cacheLabel
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                contextPercent >= 0.8f -> SubQError
                                contextPercent >= 0.6f -> SubQWarning
                                else -> SubQMuted
                            },
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onOpenUsage() }
                                .padding(vertical = 4.dp, horizontal = 2.dp)
                        )
                    }
                    if (contextPopupMounted) {
                        Popup(
                            popupPositionProvider = remember { AboveAnchorPopupPositionProvider() },
                            onDismissRequest = { showContextUsage = false },
                            properties = PopupProperties(focusable = true)
                        ) {
                            Box(
                                Modifier.graphicsLayer {
                                    alpha = popoverProgress
                                    val scale = 0.92f + 0.08f * popoverProgress
                                    scaleX = scale
                                    scaleY = scale
                                    transformOrigin = TransformOrigin(0.5f, 1f)
                                }
                            ) {
                                ContextUsagePopover(
                                    usedTokens = contextTokens,
                                    percent = contextPercent,
                                    windowTokens = contextLimit,
                                    isCompressing = isCompressing,
                                    onCompress = onCompress,
                                    onDismiss = { showContextUsage = false },
                                    layers = contextLayers,
                                    costUsd = spentUsd,
                                    savedUsd = savedUsd,
                                    usdRubRate = usdRubRate
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
            }
            if (attachments.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    itemsIndexed(
                        attachments,
                        key = { index, attachment -> "${attachment.name}#$index" }
                    ) { index, attachment ->
                        Surface(
                            color = SubQSurface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, SubQBorder)
                        ) {
                            Row(
                                Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${attachment.kindLabel} · ${attachment.name.take(18)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SubQText
                                )
                                IconButton(
                                    onClick = { onRemoveAttachment(index) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = s.t("Удалить", "Remove"),
                                        tint = SubQMuted,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Box(Modifier.fillMaxWidth()) {
                Surface(
                    // Чуть плотнее, чтобы текст сообщений не сливался с подложкой ввода.
                    color = SubQSurface.copy(alpha = 0.88f),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(start = 44.dp, end = 6.dp, top = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ThinkingModeSwitch(
                                mode = thinkingMode,
                                onSelect = onSelectThinkingMode
                            )
                            Surface(
                                color = SubQSurfaceHigh,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (isFocused || isStreaming) TuiBlue.copy(alpha = 0.55f)
                                    else SubQBorder
                                ),
                                modifier = Modifier
                                    .widthIn(max = 170.dp)
                                    .clickable(onClick = onOpenModelPicker)
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = shortModelLabel(modelId),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isFocused || isStreaming) TuiBlue else SubQMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "▾",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isFocused || isStreaming) TuiBlue else SubQMuted
                                    )
                                }
                            }
                            if (isStreaming) {
                                Spacer(Modifier.weight(1f))
                                MatrixPixelSpinner(
                                    columns = 3,
                                    rows = 2,
                                    cell = 2.dp,
                                    gap = 1.2.dp
                                )
                            }
                        }
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .border(1.dp, SubQBorder, CircleShape)
                                    .clickable(
                                        onClickLabel = s.t("Прикрепить файл", "Attach file"),
                                        onClick = onAttach
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Default.Add,
                                    contentDescription = s.t("Прикрепить файл", "Attach file"),
                                    tint = SubQAccent,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            BasicTextField(
                                value = text,
                                onValueChange = onTextChange,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 6.dp, vertical = 10.dp)
                                    .focusRequester(inputFocusRequester)
                                    .onFocusChanged { isFocused = it.isFocused },
                                textStyle = TextStyle(color = SubQText, fontSize = 15.sp),
                                cursorBrush = SolidColor(SubQAccent),
                                maxLines = 5,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Sentences
                                ),
                                decorationBox = { innerTextField ->
                                    Box {
                                        if (text.isEmpty()) {
                                            Text(
                                                s.t("Спросите Falke Code…", "Ask Falke Code…"),
                                                color = SubQMuted,
                                                fontFamily = SerifFontFamily,
                                                fontWeight = FontWeight.Medium,
                                                fontSize = 14.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        innerTextField()
                                    }
                                }
                            )
                            VoiceInputButton(
                                text = text,
                                onTextChange = onTextChange
                            )
                            FilledIconButton(
                                onClick = { if (isStreaming) onStop() else onSend() },
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = if (isStreaming) SubQSurfaceHigh else SubQAccent,
                                    contentColor = if (isStreaming) SubQError else SubQBlack
                                )
                            ) {
                                if (isStreaming) {
                                    Box(
                                        Modifier
                                            .size(12.dp)
                                            .background(SubQError, RoundedCornerShape(3.dp))
                                    )
                                } else {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Send,
                                        contentDescription = s.t("Отправить", "Send")
                                    )
                                }
                            }
                        }
                    }
                }
                TuiFrameBorder(
                    active = isFocused || isStreaming,
                    radius = 20.dp,
                    modifier = Modifier.matchParentSize()
                )
            }
        }
    }
}
