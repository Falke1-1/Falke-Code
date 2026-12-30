package com.example.subq_code.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.subq_code.data.PreviewAssembler
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import android.content.ClipData
import com.example.subq_code.R
import com.example.subq_code.ui.theme.CodeFontFamily
import com.example.subq_code.ui.theme.SerifFontFamily
import com.example.subq_code.ui.theme.SubQAccent
import com.example.subq_code.ui.theme.SubQBlack
import com.example.subq_code.ui.theme.SubQBorder
import com.example.subq_code.ui.theme.SubQGreen
import com.example.subq_code.ui.theme.SubQMuted
import com.example.subq_code.ui.theme.SubQNeon
import com.example.subq_code.ui.theme.SubQOrange
import com.example.subq_code.ui.theme.SubQSurface
import com.example.subq_code.ui.theme.SubQSurfaceHigh
import com.example.subq_code.ui.theme.SubQText

const val APP_VERSION = "4.4"
const val APP_VERSION_LABEL = "v4.4"

/**
 * Стеклянная панель в стиле iOS Liquid Glass: полупрозрачная подложка,
 * многослойные градиенты, верхний specular-блик и мягкое свечение позади.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = Color.White.copy(alpha = 0.10f),
    content: @Composable ColumnScope.() -> Unit
) {
    GlassPanel(modifier = modifier, shape = RoundedCornerShape(22.dp), borderColor = borderColor) {
        Column(content = content)
    }
}

@Composable
fun GlassPanel(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    borderColor: Color = Color.White.copy(alpha = 0.10f),
    tint: Color = SubQSurface,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier.fillMaxWidth()) {
        // Свечение позади стекла без RenderEffect blur: мягкий градиент рисуется
        // на GPU одним проходом, а blur на каждой карточке ронял меню до 20–30 FPS.
        Box(
            Modifier
                .matchParentSize()
                .padding(6.dp)
                .background(
                    Brush.linearGradient(
                        listOf(
                            SubQAccent.copy(alpha = 0.09f),
                            Color.Transparent,
                            SubQNeon.copy(alpha = 0.08f)
                        )
                    ),
                    shape
                )
        )
        Box(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(tint.copy(alpha = 0.78f))
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.07f),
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
                            borderColor.copy(alpha = 0.40f),
                            Color.White.copy(alpha = 0.05f)
                        )
                    ),
                    shape = shape
                )
        ) {
            content()
        }
    }
}

/** Мини-знак Falke Code: фирменная буква F_ электрик-синим градиентом. */
@Composable
fun FalkeLogo(modifier: Modifier = Modifier, size: Dp = 20.dp) {
    Image(
        painter = painterResource(R.drawable.falke_mark),
        contentDescription = null,
        modifier = modifier.size(size)
    )
}

@Composable
fun VersionBadge(modifier: Modifier = Modifier, compact: Boolean = false) {
    Surface(
        color = SubQAccent.copy(alpha = 0.10f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, SubQAccent.copy(alpha = 0.28f)),
        modifier = modifier
    ) {
        Text(
            text = if (compact) "v$APP_VERSION" else APP_VERSION_LABEL,
            style = if (compact) {
                MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 10.sp)
            } else {
                MaterialTheme.typography.labelSmall
            },
            color = SubQAccent,
            modifier = Modifier.padding(
                horizontal = if (compact) 6.dp else 8.dp,
                vertical = if (compact) 1.dp else 3.dp
            )
        )
    }
}

/**
 * Маленькая кнопка копирования: кладёт [text] в буфер обмена и на 1.5 с
 * показывает «Скопировано ✓».
 */
@Composable
fun CopyChip(
    text: String,
    modifier: Modifier = Modifier,
    label: String = "Копировать",
    compact: Boolean = false
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var copied by remember { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }
    Surface(
        color = if (copied) SubQAccent.copy(alpha = 0.16f) else SubQSurfaceHigh.copy(alpha = 0.7f),
        shape = RoundedCornerShape(if (compact) 6.dp else 8.dp),
        border = BorderStroke(1.dp, if (copied) SubQAccent.copy(alpha = 0.5f) else SubQBorder),
        modifier = modifier
            .then(if (compact) Modifier else Modifier.minimumInteractiveComponentSize())
            .clickable {
                scope.launch {
                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Falke Code", text)))
                    copied = true
                }
            }
    ) {
        Text(
            text = if (copied) "Скопировано" else label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = if (compact) 9.sp else 11.sp,
                lineHeight = if (compact) 10.sp else 14.sp
            ),
            color = if (copied) SubQAccent else SubQMuted,
            modifier = Modifier.padding(
                horizontal = if (compact) 6.dp else 8.dp,
                vertical = if (compact) 1.dp else 4.dp
            )
        )
    }
}

/**
 * Язык для живой кнопки «Смотреть ▶»: html/svg по языку блока или по содержимому.
 * Возвращает null, если блок не визуальный артефакт.
 */
fun previewLanguageFor(code: String, language: String): String? {
    val lang = language.lowercase().substringBefore(' ').trim()
    val trimmed = code.trimStart()
    return when {
        lang == "svg" -> "svg"
        lang in setOf("html", "htm", "xml", "xhtml") -> "html"
        lang in setOf("canvas", "js", "javascript") &&
            (trimmed.contains("<canvas", true) || trimmed.contains("<svg", true)) -> "html"
        trimmed.startsWith("<svg", ignoreCase = true) -> "svg"
        trimmed.startsWith("<html", ignoreCase = true) ||
            trimmed.startsWith("<!doctype", ignoreCase = true) -> "html"
        else -> null
    }
}

/** Яркая стеклянная кнопка «Смотреть ▶» для живого предпросмотра артефакта. */
@Composable
fun PreviewChip(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        color = SubQAccent.copy(alpha = 0.18f),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, SubQAccent.copy(alpha = 0.55f)),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
    ) {
        Text(
            text = "Смотреть ▶",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
            color = SubQAccent,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

/**
 * Лёгкий рендер текста ответа: обычный текст + блоки кода ```...``` в моноширинном шрифте.
 * [onPreview] включает кнопку «Смотреть ▶» для html/svg-блоков.
 * [previewSource] — полный текст сообщения, если [text] является его виртуальным фрагментом
 * после splitMarkdownChunks: предпросмотр собирается из всего ответа целиком, а не из обрывка.
 */
@Composable
fun MarkdownLite(
    text: String,
    modifier: Modifier = Modifier,
    onPreview: ((code: String, language: String) -> Unit)? = null,
    previewSource: String = text
) {
    if (text.isBlank()) return
    // Тяжёлый разбор markdown кэшируется по тексту: не пересчитывается на каждый кадр скролла.
    val parts = remember(text) { text.split("```") }
    // Склеенный документ из всех блоков ответа (HTML + CSS + JS, продолжения файла).
    // Кнопка «Смотреть ▶» на любом визуальном блоке открывает единый целый документ.
    val assembled = remember(previewSource) { PreviewAssembler.assemble(previewSource) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        parts.forEachIndexed { index, part ->
            if (part.isBlank()) return@forEachIndexed
            if (index % 2 == 1) {
                val raw = part.trimStart('\n')
                val firstNewline = raw.indexOf('\n')
                val hasLanguage = firstNewline in 1..24 && !raw.substring(0, firstNewline).contains(' ')
                val language = if (hasLanguage) raw.substring(0, firstNewline).trim() else ""
                val body = if (hasLanguage) raw.substring(firstNewline + 1) else raw
                val cleanCode = body.trimEnd()
                val previewLanguage = remember(cleanCode, language) {
                    previewLanguageFor(cleanCode, language)
                }
                val canPreview = previewLanguage != null ||
                    (assembled != null && PreviewAssembler.classify(language, cleanCode) != "other")
                Surface(
                    color = SubQBlack,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, SubQBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 6.dp, top = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = language.ifBlank { "code" },
                                style = MaterialTheme.typography.labelSmall,
                                color = SubQMuted,
                                modifier = Modifier.weight(1f)
                            )
                            if (canPreview && onPreview != null) {
                                PreviewChip(
                                    onClick = {
                                        if (assembled != null) {
                                            onPreview(assembled.code, assembled.language)
                                        } else if (previewLanguage != null) {
                                            onPreview(cleanCode, previewLanguage)
                                        }
                                    }
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            CopyChip(text = cleanCode, label = "Копировать код", compact = true)
                        }
                        // Очень длинные строки (минифицированный JSON/HTML) не прокручиваем
                        // по горизонтали: бесконечная ширина раздувает LayoutNode до лимита
                        // Constraints. Их переносим по словам обычной вёрсткой.
                        val hasHugeLine = remember(cleanCode) {
                            cleanCode.lineSequence().any { it.length > 400 }
                        }
                        val codeScroll = rememberScrollState()
                        Text(
                            text = remember(cleanCode, language) { highlightCode(cleanCode, language) },
                            fontFamily = CodeFontFamily,
                            fontSize = 12.sp,
                            color = SubQText,
                            softWrap = hasHugeLine,
                            modifier = Modifier
                                .padding(10.dp)
                                .then(
                                    if (hasHugeLine) Modifier.fillMaxWidth()
                                    else Modifier.horizontalScroll(codeScroll)
                                )
                        )
                    }
                }
            } else {
                MarkdownProse(part.trim())
            }
        }
    }
}

@Composable
private fun MarkdownProse(text: String) {
    // Основной текст ответа ассистента — фирменная антиква; код и метрики
    // остаются моноширинными (CodeBlock, labelSmall).
    val prose = MaterialTheme.typography.bodyMedium.copy(
        fontFamily = SerifFontFamily,
        fontWeight = FontWeight.Medium
    )
    val lines = remember(text) { text.split('\n') }
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        var i = 0
        while (i < lines.size) {
            val trimmed = lines[i].trim()
            // Подряд идущие строки | ... | собираем в одну таблицу, а не выводим палками.
            if (isTableRow(trimmed)) {
                val block = mutableListOf<String>()
                while (i < lines.size && isTableRow(lines[i].trim())) {
                    block += lines[i].trim()
                    i++
                }
                MarkdownTable(parseTableRowsCached(block))
                continue
            }
            when {
                trimmed.isEmpty() -> Spacer(Modifier.height(4.dp))
                trimmed.startsWith("## ") -> Text(
                    text = trimmed.removePrefix("## "),
                    style = MaterialTheme.typography.titleLarge,
                    color = SubQText
                )

                trimmed.startsWith("# ") -> Text(
                    text = trimmed.removePrefix("# "),
                    style = MaterialTheme.typography.headlineSmall,
                    color = SubQText
                )

                trimmed.startsWith("- ") || trimmed.startsWith("• ") -> Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = SubQAccent)) { append("•  ") }
                        append(cachedInlineMarkdown(trimmed.drop(2)))
                    },
                    style = prose,
                    color = SubQText
                )

                else -> Text(
                    text = cachedInlineMarkdown(trimmed),
                    style = prose,
                    color = SubQText
                )
            }
            i++
        }
    }
}

private fun isTableRow(line: String): Boolean =
    line.startsWith("|") && line.count { it == '|' } >= 2

private val TABLE_SEPARATOR = Regex(":?-+:?")

/** Строки таблицы в ячейки; строка-разделитель |---|---| отбрасывается. */
private fun parseTableRows(lines: List<String>): List<List<String>> =
    lines.mapNotNull { line ->
        val cells = line.trim().trim('|').split('|').map { it.trim() }
        if (cells.all { it.isEmpty() || TABLE_SEPARATOR.matches(it) }) null else cells
    }

private fun parseTableRowsCached(lines: List<String>): List<List<String>> =
    MarkdownTableCache.getOrPut(lines) { parseTableRows(lines) }

/** Аккуратная markdown-таблица: шапка выделена, ячейки с рамками, широкая прокручивается. */
@Composable
private fun MarkdownTable(rows: List<List<String>>) {
    if (rows.isEmpty()) return
    val columns = rows.maxOf { it.size }
    val widths = (0 until columns).map { column ->
        val chars = rows.maxOf { it.getOrNull(column)?.length ?: 0 }
        (chars * 7.4f + 20f).dp.coerceIn(64.dp, 220.dp)
    }
    val scroll = rememberScrollState()
    // Плавное боковое растворение только когда таблица реально шире экрана и прокручивается:
    // узкие таблицы сохраняют чёткие края, широкие не обрываются жёсткой линией.
    val fadeTableEdges = scroll.maxValue > 0
    Column(
        Modifier
            .then(if (fadeTableEdges) Modifier.horizontalEdgeFade() else Modifier)
            .horizontalScroll(scroll)
            .clip(RoundedCornerShape(10.dp))
            .background(SubQBlack.copy(alpha = 0.4f))
            .border(1.dp, SubQBorder, RoundedCornerShape(10.dp))
    ) {
        rows.forEachIndexed { rowIndex, row ->
            val header = rowIndex == 0
            Row(
                Modifier.background(
                    if (header) SubQAccent.copy(alpha = 0.14f) else Color.Transparent
                )
            ) {
                for (column in 0 until columns) {
                    Box(
                        Modifier
                            .width(widths[column])
                            .drawBehind {
                                drawLine(
                                    SubQBorder,
                                    Offset(size.width, 0f),
                                    Offset(size.width, size.height),
                                    1.dp.toPx()
                                )
                                drawLine(
                                    SubQBorder,
                                    Offset(0f, size.height),
                                    Offset(size.width, size.height),
                                    1.dp.toPx()
                                )
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = cachedInlineMarkdown(row.getOrNull(column).orEmpty()),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (header) SubQAccent else SubQText,
                            fontWeight = if (header) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}

/**
 * Делит длинный markdown на куски не длиннее ~[maxLines] строк, чтобы ни один
 * LayoutNode не упёрся в 18-битный лимит высоты Compose (262143 px). Границы по
 * пустым строкам вне ```-блоков; незакрытый блок кода закрывается и открывается заново.
 */
fun splitMarkdownChunks(text: String, maxLines: Int = 36): List<String> {
    if (text.isEmpty()) return emptyList()
    // Длинный стримящийся текст не кэшируем (он меняется каждый чанк), готовые ответы — кэшируем.
    if (text.length > 80_000) return splitMarkdownChunksRaw(text, maxLines)
    return MarkdownSplitCache.getOrPut("$maxLines\u0000$text") {
        splitMarkdownChunksRaw(text, maxLines)
    }
}

private fun splitMarkdownChunksRaw(text: String, maxLines: Int): List<String> {
    val lines = text.split('\n')
    if (lines.size <= maxLines) return listOf(text)
    val chunks = mutableListOf<String>()
    val buffer = mutableListOf<String>()
    var fenceOpen = false
    var reopen = false

    fun emit(force: Boolean) {
        if (buffer.isEmpty()) return
        val body = buffer.joinToString("\n")
        val chunk = buildString {
            if (reopen) append("```\n")
            append(body)
            if (fenceOpen && force) append("\n```")
        }
        chunks += chunk
        reopen = fenceOpen && force
        buffer.clear()
    }

    lines.forEach { line ->
        if (line.trimStart().startsWith("```")) fenceOpen = !fenceOpen
        buffer += line
        val count = buffer.size + if (reopen) 1 else 0
        when {
            !fenceOpen && line.isBlank() && count >= 8 -> emit(force = false)
            count >= maxLines * 2 -> emit(force = fenceOpen)
        }
    }
    emit(force = false)
    return chunks.ifEmpty { listOf(text) }
}

private fun cachedInlineMarkdown(text: String): AnnotatedString =
    InlineMarkdownCache.getOrPut(text) { inlineMarkdown(text) }

/** Мини-Markdown: **жирный** и `код` без внешних зависимостей. */
private fun inlineMarkdown(text: String): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < text.length) {
        when {
            text.startsWith("**", i) -> {
                val end = text.indexOf("**", i + 2)
                if (end > i) {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                        append(text.substring(i + 2, end))
                    }
                    i = end + 2
                } else {
                    append(text[i])
                    i++
                }
            }

            text[i] == '`' -> {
                val end = text.indexOf('`', i + 1)
                if (end > i) {
                    withStyle(
                        SpanStyle(
                            fontFamily = CodeFontFamily,
                            color = SubQAccent,
                            background = SubQSurfaceHigh
                        )
                    ) {
                        append(text.substring(i + 1, end))
                    }
                    i = end + 1
                } else {
                    append(text[i])
                    i++
                }
            }

            else -> {
                append(text[i])
                i++
            }
        }
    }
}

private val KotlinKeywords = setOf(
    "val", "var", "fun", "class", "data", "object", "if", "else", "when", "return",
    "import", "package", "private", "public", "internal", "override", "suspend", "try",
    "catch", "finally", "for", "while", "in", "is", "as", "null", "true", "false", "listOf"
)

private val PythonKeywords = setOf(
    "def", "return", "if", "elif", "else", "for", "while", "in", "not", "and", "or",
    "import", "from", "class", "try", "except", "finally", "with", "as", "lambda",
    "None", "True", "False", "list", "dict", "str", "int", "sum", "len"
)

private val InlineMarkdownCache = MarkdownLru<String, AnnotatedString>(512)
private val SyntaxHighlightCache = MarkdownLru<String, AnnotatedString>(64)
private val MarkdownSplitCache = MarkdownLru<String, List<String>>(32)
private val MarkdownTableCache = MarkdownLru<List<String>, List<List<String>>>(64)

/** Небольшой потокобезопасный LRU-кэш для разобранного Markdown и подсветки. */
private class MarkdownLru<K, V>(private val maxEntries: Int) {
    private val map = object : LinkedHashMap<K, V>(maxEntries, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean =
            size > maxEntries
    }

    @Synchronized
    fun getOrPut(key: K, compute: () -> V): V = map[key] ?: compute().also { map[key] = it }
}

/** Лёгкая подсветка синтаксиса Kotlin/Python без внешних библиотек. */
private fun highlightCode(code: String, language: String): AnnotatedString {
    val key = "$language\u0000$code"
    return SyntaxHighlightCache.getOrPut(key) { highlightCodeRaw(code, language) }
}

private fun highlightCodeRaw(code: String, language: String): AnnotatedString {
    val lang = language.lowercase()
    val keywords = when {
        lang.startsWith("kt") -> KotlinKeywords
        lang.startsWith("py") -> PythonKeywords
        else -> KotlinKeywords + PythonKeywords
    }
    return buildAnnotatedString {
        var i = 0
        while (i < code.length) {
            val c = code[i]
            when {
                code.startsWith("//", i) || (c == '#' && lang.startsWith("py")) -> {
                    val end = code.indexOf('\n', i).let { if (it < 0) code.length else it }
                    withStyle(SpanStyle(color = SubQMuted)) { append(code.substring(i, end)) }
                    i = end
                }

                c == '"' || c == '\'' -> {
                    val quote = c
                    var j = i + 1
                    while (j < code.length && code[j] != quote) {
                        j += if (code[j] == '\\') 2 else 1
                    }
                    val end = (j + 1).coerceAtMost(code.length)
                    withStyle(SpanStyle(color = SubQGreen)) { append(code.substring(i, end)) }
                    i = end
                }

                c.isDigit() -> {
                    var j = i
                    while (j < code.length && (code[j].isDigit() || code[j] == '.')) j++
                    withStyle(SpanStyle(color = SubQOrange)) { append(code.substring(i, j)) }
                    i = j
                }

                c.isLetter() || c == '_' -> {
                    var j = i
                    while (j < code.length && (code[j].isLetterOrDigit() || code[j] == '_')) j++
                    val word = code.substring(i, j)
                    withStyle(
                        SpanStyle(color = if (word in keywords) SubQAccent else SubQText)
                    ) { append(word) }
                    i = j
                }

                else -> {
                    append(c)
                    i++
                }
            }
        }
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = SubQMuted,
        modifier = modifier
    )
}
