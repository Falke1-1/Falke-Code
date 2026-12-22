package com.example.subq_code

import com.example.subq_code.tools.OfficeDocumentWriter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

/**
 * v3.8.4-personal: создание настоящих .docx/.xlsx/.pptx через ZipOutputStream.
 * Проверяем, что пакет - валидный ZIP, все XML-части разбираются парсером,
 * а содержимое (жирный, таблица, числа, формулы, слайды) попало в нужные части.
 */
class OfficeDocumentWriterTest {

    private fun unzip(file: File): Map<String, ByteArray> {
        val entries = LinkedHashMap<String, ByteArray>()
        ZipInputStream(file.inputStream().buffered()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                entries[entry.name] = zip.readBytes()
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return entries
    }

    private fun text(entries: Map<String, ByteArray>, name: String): String =
        String(entries.getValue(name), Charsets.UTF_8)

    /** Каждая XML-часть должна быть well-formed (namespace-aware парсер). */
    private fun assertAllXmlWellFormed(entries: Map<String, ByteArray>) {
        val factory = DocumentBuilderFactory.newInstance()
        factory.isNamespaceAware = true
        val xmlParts = entries.filterKeys { it.endsWith(".xml") || it.endsWith(".rels") }
        assertTrue("В пакете нет XML-частей", xmlParts.isNotEmpty())
        for ((name, bytes) in xmlParts) {
            runCatching {
                factory.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
            }.onFailure { error ->
                throw AssertionError("Часть $name не является валидным XML: ${error.message}")
            }
        }
    }

    @Test
    fun docxIsValidOoxmlWithMarkdown() {
        val file = File(createTempDir(prefix = "subq-docx"), "Задание.docx")
        val markdown = "# Практическая работа\n\nОбычный **жирный** текст.\n\n" +
            "- Первый пункт\n- Второй пункт\n\n" +
            "| Задача | Баллы |\n|---|---|\n| A1 | 5 |"
        assertTrue(OfficeDocumentWriter.write(file, markdown))

        val entries = unzip(file)
        assertTrue(entries.containsKey("[Content_Types].xml"))
        assertTrue(entries.containsKey("_rels/.rels"))
        assertTrue(entries.containsKey("word/document.xml"))
        assertAllXmlWellFormed(entries)

        val document = text(entries, "word/document.xml")
        assertTrue(document.contains("Практическая работа"))
        assertTrue(document.contains("<w:b/>"))
        assertTrue(document.contains("<w:tbl>"))
        assertTrue(document.contains("Первый пункт"))
        assertTrue(document.contains("• Второй пункт"))
    }

    @Test
    fun xlsxWritesNumbersTextAndTranslatedFormulas() {
        val file = File(createTempDir(prefix = "subq-xlsx"), "Оценки.xlsx")
        val table = "Товар | Цена\n" +
            "Яблоки | 120\n" +
            "Груши | 42,5\n" +
            "Итого | =СУММ(B2:B4)\n" +
            "Проверка | =ЕСЛИ(B2>0;СУММ(B2:B4);ВПР(A2;C2:D4;2;0))"
        assertTrue(OfficeDocumentWriter.write(file, table))

        val entries = unzip(file)
        assertTrue(entries.containsKey("[Content_Types].xml"))
        assertTrue(entries.containsKey("_rels/.rels"))
        assertTrue(entries.containsKey("xl/workbook.xml"))
        assertTrue(entries.containsKey("xl/_rels/workbook.xml.rels"))
        assertTrue(entries.containsKey("xl/worksheets/sheet1.xml"))
        assertAllXmlWellFormed(entries)

        val sheet = text(entries, "xl/worksheets/sheet1.xml")
        assertTrue(sheet.contains("t=\"inlineStr\""))
        assertTrue(sheet.contains("t=\"n\""))
        assertTrue(sheet.contains("<v>120</v>"))
        assertTrue(sheet.contains("<v>42.5</v>"))
        assertTrue(sheet.contains("<f>SUM(B2:B4)</f>"))
        assertTrue(sheet.contains("<f>IF(B2&gt;0,SUM(B2:B4),VLOOKUP(A2,C2:D4,2,0))</f>"))
        assertTrue(text(entries, "xl/workbook.xml").contains("<sheet name=\"Sheet1\""))
    }

    @Test
    fun pptxBuildsSlidesWithTitlesAndBullets() {
        val file = File(createTempDir(prefix = "subq-pptx"), "Презентация.pptx")
        val markdown = "# Первый слайд\n- Один\n- Два\n---\n# Второй слайд\n- Три"
        assertTrue(OfficeDocumentWriter.write(file, markdown))

        val entries = unzip(file)
        val required = listOf(
            "[Content_Types].xml",
            "_rels/.rels",
            "ppt/presentation.xml",
            "ppt/_rels/presentation.xml.rels",
            "ppt/slideMasters/slideMaster1.xml",
            "ppt/slideLayouts/slideLayout1.xml",
            "ppt/theme/theme1.xml",
            "ppt/slides/slide1.xml",
            "ppt/slides/slide2.xml"
        )
        for (name in required) {
            assertTrue("Нет части $name", entries.containsKey(name))
        }
        assertAllXmlWellFormed(entries)

        val slide1 = text(entries, "ppt/slides/slide1.xml")
        assertTrue(slide1.contains("Первый слайд"))
        assertTrue(slide1.contains("Один"))
        assertTrue(slide1.contains("<a:buChar"))
        assertTrue(text(entries, "ppt/slides/slide2.xml").contains("Второй слайд"))
        val presentation = text(entries, "ppt/presentation.xml")
        assertEquals(2, Regex("<p:sldId ").findAll(presentation).count())
    }

    @Test
    fun unsupportedExtensionIsNotTouched() {
        val file = File(createTempDir(prefix = "subq-plain"), "notes.txt")
        assertFalse(OfficeDocumentWriter.write(file, "просто текст"))
        assertFalse(file.exists())
        assertTrue(OfficeDocumentWriter.isOfficePath("Отчёт.DOCX"))
        assertFalse(OfficeDocumentWriter.isOffice("doc"))
    }
}
