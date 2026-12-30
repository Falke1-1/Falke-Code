package com.example.subq_code

import com.example.subq_code.data.PreviewAssembler
import com.example.subq_code.ui.splitMarkdownChunks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Проверки бесшовной склейки блоков кода для живого предпросмотра. */
class PreviewAssemblerTest {

    @Test
    fun mergesHtmlCssJsIntoOneDocument() {
        val text = """
            Готовое приложение:
            ```html
            <!DOCTYPE html>
            <html>
            <head><title>Game</title></head>
            <body>
            <div id="app">Hi</div>
            </body>
            </html>
            ```
            ```css
            #app { color: red; }
            ```
            ```js
            document.getElementById('app').textContent = 'Ready';
            ```
        """.trimIndent()
        val preview = PreviewAssembler.assemble(text)
        assertNotNull(preview)
        preview!!
        assertEquals("html", preview.language)
        assertEquals(3, preview.blockCount)
        assertTrue(preview.code.contains("<!DOCTYPE html>"))
        assertTrue(preview.code.contains("<style data-falke-merged=\"css\">"))
        assertTrue(preview.code.contains("#app { color: red; }"))
        assertTrue(preview.code.contains("<script data-falke-merged=\"js\">"))
        assertTrue(preview.code.contains("document.getElementById('app').textContent = 'Ready';"))
        assertTrue(preview.code.indexOf("<style") < preview.code.indexOf("</head>"))
        assertTrue(preview.code.indexOf("<script") < preview.code.indexOf("</body>"))
    }

    @Test
    fun mergesSplitHtmlContinuationWithoutDuplicateLines() {
        val first = """
            ```html
            <!DOCTYPE html><html><body>
            <div class="box">Привет</div>
            <div class="next">Продолжение</div>
            ```
        """.trimIndent()
        val second = """
            ```html
            <div class="next">Продолжение</div>
            <footer>Конец</footer>
            </body></html>
            ```
        """.trimIndent()
        val preview = PreviewAssembler.assemble(first + "\n" + second)
        assertNotNull(preview)
        preview!!
        assertEquals("html", preview.language)
        assertEquals(2, preview.blockCount)
        assertEquals(
            "дублирующая строка должна быть склеена один раз",
            1,
            Regex("<div class=\"next\">Продолжение</div>").findAll(preview.code).count()
        )
        assertTrue(preview.code.contains("<footer>Конец</footer>"))
        assertTrue(preview.code.contains("</html>"))
    }

    @Test
    fun mergesHtmlSplitInTheMiddleOfATag() {
        val first = """
            ```html
            <!DOCTYPE html><html><body><div cla
            ```
        """.trimIndent()
        val second = """
            ```html
            ss="x">Hi</div></body></html>
            ```
        """.trimIndent()
        val preview = PreviewAssembler.assemble(first + "\n" + second)
        assertNotNull(preview)
        assertTrue(preview!!.code.contains("<div class=\"x\">Hi</div>"))
        assertFalse(preview.code.contains("<div cla\n"))
    }

    @Test
    fun mergesSplitJsBlocksAtLineBoundary() {
        val first = """
            ```js
            function add(a, b) {
              return a + b;
            ```
        """.trimIndent()
        val second = """
            ```js
            }
            console.log(add(1, 2));
            ```
        """.trimIndent()
        val preview = PreviewAssembler.assemble(first + "\n" + second)
        assertNotNull(preview)
        preview!!
        assertEquals("html", preview.language)
        assertTrue(preview.code.contains("return a + b;\n}"))
        assertTrue(preview.code.contains("console.log(add(1, 2));"))
    }

    @Test
    fun mergesOverlappingTailAndPrefixWithoutDuplication() {
        val first = """
            ```css
            .btn { color: white; padding: 8px; }
            .btn:hover { color: blue; }
            ```
        """.trimIndent()
        val second = """
            ```css
            .btn:hover { color: blue; }
            .btn:active { transform: scale(0.98); }
            ```
        """.trimIndent()
        val preview = PreviewAssembler.assemble(first + "\n" + second)
        assertNotNull(preview)
        preview!!
        assertEquals(
            1,
            Regex("\\.btn:hover \\{ color: blue; \\}").findAll(preview.code).count()
        )
        assertTrue(preview.code.contains(".btn:active { transform: scale(0.98); }"))
    }

    @Test
    fun deduplicatesExactRepeatedBlocks() {
        val text = """
            ```html
            <!DOCTYPE html><html><head></head><body><p>Hi</p></body></html>
            ```
            ```css
            p { color: red; }
            ```
            ```css
            p { color: red; }
            ```
        """.trimIndent()
        val preview = PreviewAssembler.assemble(text)
        assertNotNull(preview)
        assertEquals(
            1,
            Regex("p \\{ color: red; \\}").findAll(preview!!.code).count()
        )
    }

    @Test
    fun skipsCssAlreadyIncludedInHtml() {
        val text = """
            ```html
            <!DOCTYPE html><html><head><style>body { background: #000; }</style></head><body>ok</body></html>
            ```
            ```css
            body { background: #000; }
            ```
        """.trimIndent()
        val preview = PreviewAssembler.assemble(text)
        assertNotNull(preview)
        assertEquals(
            1,
            Regex("body \\{ background: #000; \\}").findAll(preview!!.code).count()
        )
    }

    @Test
    fun returnsNullForNonVisualCode() {
        assertNull(PreviewAssembler.assemble("```python\nprint('hi')\n```"))
        assertNull(PreviewAssembler.assemble("просто текст без кода"))
        assertNull(PreviewAssembler.assembleBlocks(emptyList()))
    }

    @Test
    fun wrapsCssOnlyBlocksIntoHtml() {
        val text = "```css\nbody { color: lime; }\n```"
        val preview = PreviewAssembler.assemble(text)
        assertNotNull(preview)
        assertTrue(preview!!.code.contains("<!DOCTYPE html>"))
        assertTrue(preview.code.contains("body { color: lime; }"))
    }

    @Test
    fun svgOnlyBlockStaysSvg() {
        val text = "```svg\n<svg xmlns=\"http://www.w3.org/2000/svg\"><circle r=\"10\"/></svg>\n```"
        val preview = PreviewAssembler.assemble(text)
        assertNotNull(preview)
        assertEquals("svg", preview!!.language)
        assertTrue(preview.code.contains("<circle r=\"10\"/>"))
    }

    @Test
    fun repairsTruncatedHtmlDocumentInsteadOfWhiteScreen() {
        val partial = """
            ```html
            <!DOCTYPE html>
            <html>
            <head>
            <title>Game</title>
            <style>
            body { background: #0b0f1a; color: #fff; }
            ```
        """.trimIndent()
        val preview = PreviewAssembler.assemble(partial)
        assertNotNull(preview)
        preview!!
        assertTrue(preview.code.contains("</style>"))
        assertTrue(preview.code.contains("</head>"))
        assertTrue(preview.code.contains("<body></body>"))
        assertTrue(preview.code.contains("</html>"))
    }

    @Test
    fun fullMessagePreviewIsNotTruncatedByMarkdownChunkSplit() {
        val sb = StringBuilder()
        sb.append("Мини-игра:\n```html\n<!DOCTYPE html>\n<html>\n<head>\n<style>\n")
        for (i in 1..60) {
            sb.append(".c$i { color: #fff; margin: ${i}px; }\n")
        }
        sb.append("</style>\n</head>\n<body>\n<div id=\"app\">Game</div>\n<script>\n")
        sb.append("document.getElementById('app').textContent = 'Ready';\n")
        sb.append("</script>\n</body>\n</html>\n```\nГотово.")
        val fullText = sb.toString()

        val chunks = splitMarkdownChunks(fullText)
        assertTrue("Длинное сообщение должно резаться на части", chunks.size > 1)
        assertFalse("Первый фрагмент обрезан и не содержит конца документа", chunks.first().contains("</html>"))

        // Предпросмотр собирается по полному сообщению, а не по обрезанному фрагменту.
        val preview = PreviewAssembler.assemble(fullText)
        assertNotNull(preview)
        preview!!
        assertTrue(preview.code.contains("</style>"))
        assertTrue(preview.code.contains("<div id=\"app\">Game</div>"))
        assertTrue(preview.code.contains("textContent = 'Ready'"))
        assertTrue(preview.code.contains("</html>"))
    }

    @Test
    fun wrapsHtmlFragmentWithoutHtmlTags() {
        val text = """
            ```html
            <button id="b">Click</button>
            ```
            ```js
            document.getElementById('b').onclick = () => alert('ok');
            ```
        """.trimIndent()
        val preview = PreviewAssembler.assemble(text)
        assertNotNull(preview)
        preview!!
        assertEquals("html", preview.language)
        assertTrue(preview.code.contains("<!DOCTYPE html>"))
        assertTrue(preview.code.contains("<button id=\"b\">Click</button>"))
        assertTrue(preview.code.contains("alert('ok')"))
        assertTrue(preview.code.indexOf("</body>") > preview.code.indexOf("alert('ok')"))
    }
}
