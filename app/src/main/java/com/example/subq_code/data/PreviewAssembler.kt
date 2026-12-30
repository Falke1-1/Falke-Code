package com.example.subq_code.data

import java.util.Locale

/** Один fenced-блок кода из ответа модели. */
data class PreviewCodeBlock(
    val language: String,
    val code: String
)

/** Готовый к показу документ предпросмотра. */
data class AssembledPreview(
    val code: String,
    /** "html" или "svg". */
    val language: String,
    /** Сколько блоков было склеено (1 — один блок, >1 — несколько). */
    val blockCount: Int = 1
)

/**
 * Склеивает разрозненные блоки кода ответа агента/субагентов в единый документ:
 *
 * - отдельные блоки `html`, `css`, `js` → один HTML с `<style>` и `<script>`;
 * - большой файл, разорванный на несколько последовательных блоков одного языка →
 *   один файл без дублей на стыке и без обрыва посреди тега/строки;
 * - повторный точный блок отбрасывается, чтобы не было дублей.
 */
object PreviewAssembler {

    private const val MIN_OVERLAP = 24
    private const val MIN_LINE_OVERLAP = 8

    private val fenceRegex = Regex("```([^\\n`]*)\\n([\\s\\S]*?)```")

    /** Все fenced-блоки кода в порядке появления. */
    fun extractBlocks(text: String): List<PreviewCodeBlock> {
        if (text.indexOf("```") < 0) return emptyList()
        return fenceRegex.findAll(text).mapNotNull { match ->
            val lang = match.groupValues[1].trim().substringBefore(' ')
            val code = match.groupValues[2].trimEnd()
            if (code.isBlank()) null else PreviewCodeBlock(lang, code)
        }.toList()
    }

    /** Собирает предпросмотр из всего текста ответа (несколько блоков → один документ). */
    fun assemble(text: String): AssembledPreview? = assembleBlocks(extractBlocks(text))

    /** Собирает предпросмотр из набора блоков. Возвращает null, если визуального кода нет. */
    fun assembleBlocks(blocks: List<PreviewCodeBlock>): AssembledPreview? {
        if (blocks.isEmpty()) return null
        val htmlParts = mutableListOf<String>()
        val cssParts = mutableListOf<String>()
        val jsParts = mutableListOf<String>()
        val svgParts = mutableListOf<String>()
        var considered = 0

        blocks.forEach { block ->
            val code = block.code.trim()
            if (code.isEmpty()) return@forEach
            val kind = classify(block.language, code)
            if (kind == "other") return@forEach
            considered++
            when (kind) {
                "html" -> htmlParts += stripOuterWrapper(code, "html")
                "css" -> cssParts += stripOuterWrapper(code, "style")
                "js" -> jsParts += stripOuterWrapper(code, "script")
                "svg" -> svgParts += code
            }
        }
        if (considered == 0) return null

        // Отдельный SVG без HTML/CSS/JS — рендерим как SVG-страницу.
        if (htmlParts.isEmpty() && svgParts.isNotEmpty() && cssParts.isEmpty() && jsParts.isEmpty()) {
            return AssembledPreview(
                code = mergeSequence(svgParts),
                language = "svg",
                blockCount = considered
            )
        }

        val bodyHtml = mutableListOf<String>()
        bodyHtml += htmlParts
        if (svgParts.isNotEmpty()) bodyHtml += svgParts

        val mergedHtml = if (bodyHtml.isEmpty()) "" else mergeSequence(bodyHtml)
        val mergedCss = if (cssParts.isEmpty()) "" else mergeSequence(cssParts)
        val mergedJs = if (jsParts.isEmpty()) "" else mergeSequence(jsParts)

        val doc = buildDocument(mergedHtml, mergedCss, mergedJs)
        return AssembledPreview(code = doc, language = "html", blockCount = considered)
    }

    /** Язык блока с учётом содержимого (для блоков без языка или с нестандартной меткой). */
    fun classify(language: String, code: String): String {
        val lang = language.trim().lowercase(Locale.ROOT)
            .substringBefore(' ')
            .removePrefix("{")
            .removeSuffix("}")
            .removePrefix(".")
        val trimmed = code.trimStart()
        val byLang = when (lang) {
            "html", "htm", "xhtml", "xml", "vue", "svelte", "canvas" -> "html"
            "css", "scss", "sass", "less" -> "css"
            "js", "javascript", "mjs", "cjs", "jsx", "ts", "typescript" -> {
                if (trimmed.startsWith("<canvas", ignoreCase = true) ||
                    trimmed.startsWith("<svg", ignoreCase = true)
                ) "html" else "js"
            }
            "svg" -> "svg"
            else -> null
        }
        if (byLang != null) return byLang
        return when {
            trimmed.startsWith("<svg", ignoreCase = true) -> "svg"
            trimmed.startsWith("<!doctype", ignoreCase = true) ||
                trimmed.startsWith("<html", ignoreCase = true) ||
                trimmed.startsWith("<head", ignoreCase = true) ||
                trimmed.startsWith("<body", ignoreCase = true) ||
                trimmed.startsWith("<canvas", ignoreCase = true) -> "html"
            else -> "other"
        }
    }

    /** Снимает внешние `<style>`/`<script>`/`<html>` обёртки, если модель уже добавила теги. */
    private fun stripOuterWrapper(code: String, tag: String): String {
        val trimmed = code.trim()
        if (tag == "style" || tag == "script") {
            val open = Regex("^<$tag\\b[^>]*>", RegexOption.IGNORE_CASE).find(trimmed)
            val close = Regex("</$tag\\s*>$", RegexOption.IGNORE_CASE).find(trimmed)
            if (open != null && close != null && close.range.first > open.range.last) {
                return trimmed.substring(open.range.last + 1, close.range.first).trim('\n')
            }
        }
        if (tag == "html") {
            // Блок-фрагмент, обёрнутый целиком в <html>…</html>, оставляем как документ.
            if (trimmed.startsWith("<!doctype", ignoreCase = true) ||
                trimmed.startsWith("<html", ignoreCase = true)
            ) {
                return trimmed
            }
        }
        return trimmed
    }

    /**
     * Склеивает последовательные части одного файла:
     * 1) точный дубль отбрасывается;
     * 2) перекрывающийся хвост/префикс обрезается (без повторного куска);
     * 3) граница выбирается интеллектуально: посреди строки/тега — напрямую,
     *    на завершённой конструкции — через перевод строки.
     */
    fun mergeSequence(parts: List<String>): String {
        var acc = ""
        for (raw in parts) {
            if (raw.isBlank()) continue
            if (acc.isEmpty()) {
                acc = raw.trimStart('\n')
                continue
            }
            var part = raw
            // 1. Точный дубль уже вставленного текста.
            if (normalize(acc) == normalize(part)) continue
            // 2. Полный дубль в конце/внутри уже накопленного.
            val normPart = normalize(part)
            if (normPart.length >= MIN_OVERLAP && normalize(acc).endsWith(normPart)) continue

            // 3. Перекрытие по строкам (одинаковая последняя/первая непустая строка).
            val accLines = acc.trimEnd('\n').lines()
            val partLines = part.trimStart('\n').lines()
            if (accLines.isNotEmpty() && partLines.isNotEmpty()) {
                val lastLine = accLines.last().trim()
                val firstLine = partLines.first().trim()
                if (lastLine.length >= MIN_LINE_OVERLAP && lastLine == firstLine) {
                    part = partLines.drop(1).joinToString("\n")
                    if (part.isBlank()) continue
                }
            }

            // 4. Перекрытие по символам (разрыв мог случиться посреди строки/тега).
            val maxOverlap = minOf(acc.length, part.length, 8000)
            var overlap = 0
            if (maxOverlap >= MIN_OVERLAP) {
                for (k in maxOverlap downTo MIN_OVERLAP) {
                    if (acc.regionMatches(acc.length - k, part, 0, k)) {
                        overlap = k
                        break
                    }
                }
            }
            if (overlap > 0) {
                part = part.substring(overlap)
                if (part.isEmpty()) continue
            }
            acc = joinBoundary(acc, part)
        }
        return acc
    }

    private fun joinBoundary(first: String, second: String): String {
        if (first.endsWith("\n")) {
            return first + second.trimStart('\n')
        }
        if (second.startsWith("\n")) {
            return first + second
        }
        val last = first.last()
        // На завершённой конструкции перевод строки безопасен для HTML/CSS/JS,
        // а посреди строки/тега/идентификатора склеиваем напрямую без разрыва.
        val cleanBoundary = last in ";{}>]," || last == '"' || last == '\''
        return if (cleanBoundary) first + "\n" + second else first + second
    }

    private fun buildDocument(html: String, css: String, js: String): String {
        val base = if (html.isBlank()) {
            "<!DOCTYPE html>\n<html>\n<head>\n<meta charset=\"utf-8\">\n" +
                "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n" +
                "<title>Falke Preview</title>\n</head>\n<body>\n</body>\n</html>"
        } else if (looksLikeDocument(html)) {
            repairTruncatedDocument(html)
        } else {
            val repaired = repairTruncatedDocument(html)
            "<!DOCTYPE html>\n<html>\n<head>\n<meta charset=\"utf-8\">\n" +
                "<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n" +
                "<title>Falke Preview</title>\n</head>\n<body>\n$repaired\n</body>\n</html>"
        }
        var doc = base
        if (css.isNotBlank() && !containsNormalized(doc, css)) {
            doc = injectStyle(doc, css)
        }
        if (js.isNotBlank() && !containsNormalized(doc, js)) {
            doc = injectScript(doc, js)
        }
        return doc
    }

    /**
     * Достраивает оборванный HTML (например, ответ модели упёрся в лимит токенов
     * посреди `<style>` или `<script>`): закрывает открытые теги, чтобы браузер
     * показал всё, что успело сгенерироваться, а не белый экран.
     */
    fun repairTruncatedDocument(html: String): String {
        var out = html
        // Незавершённый тег в самом конце (например, "<div cla") отрезаем.
        val lastOpen = out.lastIndexOf('<')
        val lastClose = out.lastIndexOf('>')
        if (lastOpen > lastClose) {
            val tail = out.substring(lastOpen)
            if (tail.length <= 200 && !tail.contains('\n')) {
                out = out.substring(0, lastOpen)
            }
        }
        if (openCount(out, "style") > closeCount(out, "style")) out += "\n</style>"
        if (openCount(out, "script") > closeCount(out, "script")) out += "\n</script>"
        if (openCount(out, "head") > closeCount(out, "head")) out += "\n</head>"
        val hasHtml = openCount(out, "html") > 0
        val hasBody = Regex("<body\\b", RegexOption.IGNORE_CASE).containsMatchIn(out)
        if (hasHtml && !hasBody && closeCount(out, "html") == 0) {
            out += "\n<body></body>"
        }
        if (openCount(out, "body") > closeCount(out, "body")) out += "\n</body>"
        if (openCount(out, "html") > closeCount(out, "html")) out += "\n</html>"
        return out
    }

    private fun openCount(html: String, tag: String): Int =
        Regex("<$tag\\b", RegexOption.IGNORE_CASE).findAll(html).count()

    private fun closeCount(html: String, tag: String): Int =
        Regex("</$tag\\s*>", RegexOption.IGNORE_CASE).findAll(html).count()

    private fun looksLikeDocument(html: String): Boolean {
        val trimmed = html.trimStart()
        return trimmed.startsWith("<!doctype", ignoreCase = true) ||
            trimmed.startsWith("<html", ignoreCase = true) ||
            Regex("<body\\b", RegexOption.IGNORE_CASE).containsMatchIn(trimmed)
    }

    private fun injectStyle(doc: String, css: String): String {
        val safeCss = Regex("</style", RegexOption.IGNORE_CASE).replace(css) { "<\\/style" }
        val tag = "<style data-falke-merged=\"css\">\n$safeCss\n</style>"
        val closeHead = Regex("</head\\s*>", RegexOption.IGNORE_CASE).find(doc)
        if (closeHead != null) {
            return doc.substring(0, closeHead.range.first) + tag + "\n" +
                doc.substring(closeHead.range.first)
        }
        val openHead = Regex("<head\\b[^>]*>", RegexOption.IGNORE_CASE).find(doc)
        if (openHead != null) {
            return doc.substring(0, openHead.range.last + 1) + "\n" + tag +
                doc.substring(openHead.range.last + 1)
        }
        val openHtml = Regex("<html\\b[^>]*>", RegexOption.IGNORE_CASE).find(doc)
        if (openHtml != null) {
            return doc.substring(0, openHtml.range.last + 1) + "\n<head>\n" + tag + "\n</head>" +
                doc.substring(openHtml.range.last + 1)
        }
        return tag + "\n" + doc
    }

    private fun injectScript(doc: String, js: String): String {
        val safeJs = Regex("</script", RegexOption.IGNORE_CASE).replace(js) { "<\\/script" }
        val tag = "<script data-falke-merged=\"js\">\n$safeJs\n</script>"
        val closeBody = Regex("</body\\s*>", RegexOption.IGNORE_CASE).find(doc)
        if (closeBody != null) {
            return doc.substring(0, closeBody.range.first) + tag + "\n" +
                doc.substring(closeBody.range.first)
        }
        val closeHtml = Regex("</html\\s*>", RegexOption.IGNORE_CASE).find(doc)
        if (closeHtml != null) {
            return doc.substring(0, closeHtml.range.first) + tag + "\n" +
                doc.substring(closeHtml.range.first)
        }
        return doc + "\n" + tag
    }

    private fun containsNormalized(haystack: String, needle: String): Boolean {
        val n = normalize(needle)
        if (n.length < MIN_OVERLAP) return false
        return normalize(haystack).contains(n)
    }

    private fun normalize(text: String): String =
        text.replace(Regex("\\s+"), " ").trim()
}
