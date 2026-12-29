package com.example.subq_code.data

import org.json.JSONArray
import org.json.JSONObject

/** Результат локальной проверки синтаксиса файла (без сети и без LLM). */
data class SyntaxCheckResult(
    val ok: Boolean,
    val path: String,
    val line: Int? = null,
    val message: String = "",
    val elapsedMs: Long = 0L
)

/**
 * Быстрый локальный валидатор синтаксиса (доли секунды, без сети):
 * - .py — лёгкий чекер на Kotlin: баланс скобок с учётом строк/комментариев,
 *   незакрытые строки и тройные кавычки, базовый контроль отступов;
 * - .json — разбор через org.json;
 * - .kt/.kts/.java/.js/.jsx/.ts/.tsx/.css/.sh — баланс скобок и кавычек;
 * - остальные расширения — ok = true.
 */
object LocalSyntaxValidator {

    fun validate(path: String, content: String): SyntaxCheckResult {
        val started = System.nanoTime()
        val ext = path.substringAfterLast('.', "").lowercase()
        val result = when (ext) {
            "py" -> checkPython(path, content)
            "json" -> checkJson(path, content)
            "kt", "kts", "java", "js", "jsx", "ts", "tsx", "css", "sh" ->
                checkBrackets(path, content, ext)
            else -> SyntaxCheckResult(ok = true, path = path)
        }
        val elapsed = ((System.nanoTime() - started) / 1_000_000L).coerceAtLeast(0L)
        return result.copy(elapsedMs = elapsed)
    }

    private data class LogicalLine(val line: Int, val indent: Int, val code: String)
    private data class OpenBracket(val char: Char, val line: Int)

    private fun failure(path: String, line: Int, message: String): SyntaxCheckResult =
        SyntaxCheckResult(ok = false, path = path, line = line, message = "line $line: $message")

    private fun indentationFailure(path: String, line: Int, message: String): SyntaxCheckResult =
        SyntaxCheckResult(ok = false, path = path, line = line, message = message)

    private fun matchingOpen(close: Char): Char = when (close) {
        ')' -> '('
        ']' -> '['
        '}' -> '{'
        else -> ' '
    }

    private fun matchingClose(open: Char): Char = when (open) {
        '(' -> ')'
        '[' -> ']'
        '{' -> '}'
        else -> ' '
    }

    private fun findTripleClose(text: String, from: Int, quote: Char): Int {
        var k = from
        while (k + 2 < text.length) {
            val c = text[k]
            if (c == '\\') {
                k += 2
                continue
            }
            if (c == quote && text[k + 1] == quote && text[k + 2] == quote) return k
            k++
        }
        return -1
    }

    private fun checkPython(path: String, content: String): SyntaxCheckResult {
        val physical = content.replace("\r\n", "\n").replace('\r', '\n').split("\n")
        val brackets = ArrayList<OpenBracket>()
        val logical = ArrayList<LogicalLine>()
        var inTriple: Char? = null
        var tripleStartLine = 0
        var continuation = false
        var curLineStart: Int? = null
        var curIndent = 0
        val curCode = StringBuilder()

        for ((index, line) in physical.withIndex()) {
            val lineNo = index + 1
            var j = 0
            if (inTriple != null) {
                val quote = inTriple ?: '"'
                val close = findTripleClose(line, 0, quote)
                if (close < 0) continue
                inTriple = null
                j = close + 3
                if (curLineStart == null) {
                    curLineStart = lineNo
                    curIndent = 0
                    curCode.setLength(0)
                }
            } else {
                var k = 0
                var indent = 0
                while (k < line.length && (line[k] == ' ' || line[k] == '\t')) {
                    indent += if (line[k] == '\t') 4 else 1
                    k++
                }
                // Пустая строка или комментарий целиком — не значимая строка.
                if (k >= line.length || line[k] == '#') continue
                val startingNewLogical = brackets.isEmpty() && !continuation
                if (startingNewLogical) {
                    curLineStart = lineNo
                    curIndent = indent
                    curCode.setLength(0)
                } else {
                    if (curLineStart == null) {
                        curLineStart = lineNo
                        curIndent = indent
                        curCode.setLength(0)
                    }
                    if (curCode.isNotEmpty() && !curCode.last().isWhitespace()) curCode.append(' ')
                }
                j = k
            }

            var lineContinuation = false
            var tripleOpenedThisLine = false

            while (j < line.length) {
                val c = line[j]
                when {
                    c == '#' -> break

                    c == '\'' || c == '"' -> {
                        val isTriple = j + 2 < line.length && line[j + 1] == c && line[j + 2] == c
                        if (isTriple) {
                            val close = findTripleClose(line, j + 3, c)
                            if (close < 0) {
                                inTriple = c
                                tripleStartLine = lineNo
                                tripleOpenedThisLine = true
                                curCode.append("\"\"")
                                j = line.length
                                break
                            }
                            curCode.append("\"\"")
                            j = close + 3
                        } else {
                            var k = j + 1
                            var closed = false
                            while (k < line.length) {
                                val sc = line[k]
                                if (sc == '\\') {
                                    k += 2
                                    continue
                                }
                                if (sc == c) {
                                    closed = true
                                    break
                                }
                                k++
                            }
                            if (!closed) {
                                return failure(path, lineNo, "незакрытая строка")
                            }
                            curCode.append("\"\"")
                            j = k + 1
                        }
                    }

                    c == '\\' -> {
                        val rest = line.substring(j + 1)
                        if (rest.isBlank()) {
                            lineContinuation = true
                            j = line.length
                        } else {
                            curCode.append(c)
                            j++
                        }
                    }

                    c == '(' || c == '[' || c == '{' -> {
                        brackets.add(OpenBracket(c, lineNo))
                        curCode.append(c)
                        j++
                    }

                    c == ')' || c == ']' || c == '}' -> {
                        if (brackets.isEmpty()) {
                            return failure(path, lineNo, "непревзойдённая закрывающая скобка '$c'")
                        }
                        val top = brackets.last()
                        if (top.char != matchingOpen(c)) {
                            return failure(
                                path,
                                lineNo,
                                "несоответствующая закрывающая скобка '$c' (ожидалась '${matchingClose(top.char)}')"
                            )
                        }
                        brackets.removeAt(brackets.size - 1)
                        curCode.append(c)
                        j++
                    }

                    else -> {
                        curCode.append(c)
                        j++
                    }
                }
            }

            if (tripleOpenedThisLine) continue
            if (inTriple != null) continue
            if (brackets.isNotEmpty()) continue
            if (lineContinuation) {
                continuation = true
                continue
            }

            val code = curCode.toString().trim()
            if (code.isNotEmpty()) {
                logical.add(LogicalLine(curLineStart ?: lineNo, curIndent, code))
            }
            curLineStart = null
            curIndent = 0
            curCode.setLength(0)
            continuation = false
        }

        if (inTriple != null) {
            return failure(path, tripleStartLine, "незакрытая строка (не закрыты тройные кавычки)")
        }
        if (brackets.isNotEmpty()) {
            val top = brackets.last()
            return failure(path, top.line, "незакрытая скобка '${top.char}'")
        }

        val indentStack = ArrayList<Int>().apply { add(0) }
        var prev: LogicalLine? = null
        for (line in logical) {
            val p = prev
            val prevNeedsBlock = p != null && p.code.endsWith(":")
            if (p != null && p.code.endsWith(":") && line.indent <= p.indent) {
                return indentationFailure(
                    path,
                    line.line,
                    "IndentationError: строка ${line.line} — ожидается вложенный блок после '${p.code.take(60)}'"
                )
            }
            if (line.indent > indentStack.last()) {
                if (!prevNeedsBlock) {
                    return indentationFailure(
                        path,
                        line.line,
                        "IndentationError: строка ${line.line} — неожиданный отступ"
                    )
                }
                indentStack.add(line.indent)
            } else if (line.indent < indentStack.last()) {
                while (indentStack.size > 1 && line.indent < indentStack.last()) {
                    indentStack.removeAt(indentStack.size - 1)
                }
                if (line.indent != indentStack.last()) {
                    return indentationFailure(
                        path,
                        line.line,
                        "IndentationError: строка ${line.line} — отступ не совпадает с внешним уровнем"
                    )
                }
            }
            prev = line
        }
        return SyntaxCheckResult(ok = true, path = path)
    }

    private fun checkJson(path: String, content: String): SyntaxCheckResult {
        val trimmed = content.trim()
        if (trimmed.isEmpty()) return failure(path, 1, "пустой JSON")
        return try {
            if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONObject(trimmed)
            SyntaxCheckResult(ok = true, path = path)
        } catch (e: Exception) {
            val raw = e.message.orEmpty()
            val index = Regex("""at (\d+)""").find(raw)?.groupValues?.getOrNull(1)?.toIntOrNull()
            val lineFromMessage = Regex("""line (\d+)""").find(raw)?.groupValues?.getOrNull(1)?.toIntOrNull()
            val line = lineFromMessage ?: index?.let { lineNumberForOffset(content, it) } ?: 1
            SyntaxCheckResult(
                ok = false,
                path = path,
                line = line,
                message = "line $line: некорректный JSON (${raw.take(140)})"
            )
        }
    }

    private fun lineNumberForOffset(text: String, offset: Int): Int {
        val end = offset.coerceIn(0, text.length)
        return text.substring(0, end).count { it == '\n' } + 1
    }

    private fun checkBrackets(path: String, content: String, ext: String): SyntaxCheckResult {
        val text = content.replace("\r\n", "\n").replace('\r', '\n')
        val stack = ArrayList<OpenBracket>()
        val slashComments = ext != "sh" && ext != "css"
        val hashComments = ext == "sh"
        val backtickStrings = ext == "js" || ext == "jsx" || ext == "ts" || ext == "tsx"
        val tripleDoubleQuotes = ext == "kt" || ext == "kts" || ext == "java"
        var inBlockComment = false
        var inBacktick = false
        var backtickStartLine = 0
        var line = 1
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c == '\n') {
                line++
                i++
                continue
            }
            if (inBlockComment) {
                if (c == '*' && i + 1 < text.length && text[i + 1] == '/') {
                    inBlockComment = false
                    i += 2
                } else {
                    i++
                }
                continue
            }
            if (inBacktick) {
                if (c == '\\') {
                    i += 2
                    continue
                }
                if (c == '`') inBacktick = false
                i++
                continue
            }
            if (slashComments && c == '/' && i + 1 < text.length && text[i + 1] == '/') {
                while (i < text.length && text[i] != '\n') i++
                continue
            }
            if (slashComments && c == '/' && i + 1 < text.length && text[i + 1] == '*') {
                inBlockComment = true
                i += 2
                continue
            }
            if (hashComments && c == '#') {
                while (i < text.length && text[i] != '\n') i++
                continue
            }
            if (tripleDoubleQuotes && c == '"' && i + 2 < text.length &&
                text[i + 1] == '"' && text[i + 2] == '"'
            ) {
                val close = text.indexOf("\"\"\"", i + 3)
                if (close < 0) return failure(path, line, "незакрытая строка")
                line += text.substring(i, close + 3).count { it == '\n' }
                i = close + 3
                continue
            }
            if (c == '"' || c == '\'' || (backtickStrings && c == '`')) {
                if (c == '`') {
                    inBacktick = true
                    backtickStartLine = line
                    i++
                    continue
                }
                var j = i + 1
                var closed = false
                while (j < text.length && text[j] != '\n') {
                    val sc = text[j]
                    if (sc == '\\') {
                        j += 2
                        continue
                    }
                    if (sc == c) {
                        closed = true
                        break
                    }
                    j++
                }
                if (!closed) return failure(path, line, "незакрытая строка")
                i = j + 1
                continue
            }
            if (c == '(' || c == '[' || c == '{') {
                stack.add(OpenBracket(c, line))
                i++
                continue
            }
            if (c == ')' || c == ']' || c == '}') {
                if (stack.isEmpty()) return failure(path, line, "непревзойдённая закрывающая скобка '$c'")
                val top = stack.last()
                if (top.char != matchingOpen(c)) {
                    return failure(
                        path,
                        line,
                        "несоответствующая закрывающая скобка '$c' (ожидалась '${matchingClose(top.char)}')"
                    )
                }
                stack.removeAt(stack.size - 1)
                i++
                continue
            }
            i++
        }
        if (inBacktick) return failure(path, backtickStartLine, "незакрытая строка")
        if (stack.isNotEmpty()) {
            val top = stack.last()
            return failure(path, top.line, "незакрытая скобка '${top.char}'")
        }
        return SyntaxCheckResult(ok = true, path = path)
    }
}
