package com.example.subq_code.tools

import android.content.ContentResolver
import android.net.Uri
import java.io.File
import java.io.OutputStream
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Создание настоящих Office Open XML документов (.docx/.xlsx/.pptx) без внешних
 * библиотек: пакет OOXML - это обычный ZIP с XML-частями, поэтому он собирается
 * через [ZipOutputStream].
 *
 * Содержимое передаётся обычным текстом:
 * - .docx - Markdown: заголовки #, абзацы, **жирный**, списки -/1. и таблицы | a | b |;
 * - .xlsx - таблица строками: `Товар | Цена` (Markdown), TSV через tab, CSV через ; или ,
 *   либо одна ячейка на строку. Числа пишутся как t="n", текст как t="inlineStr",
 *   ячейка с `=` - формула Excel с переводом русских имён функций в OOXML;
 * - .pptx - слайды: `# Заголовок` и буллиты под ним, новый слайд по `---` или следующему `#`.
 */
object OfficeDocumentWriter {

    private val OFFICE_EXTENSIONS = setOf("docx", "xlsx", "pptx")

    private const val NS_CONTENT_TYPES = "http://schemas.openxmlformats.org/package/2006/content-types"
    private const val NS_PACKAGE_RELS = "http://schemas.openxmlformats.org/package/2006/relationships"
    private const val NS_WORD = "http://schemas.openxmlformats.org/wordprocessingml/2006/main"
    private const val NS_SHEET = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
    private const val NS_DRAWING = "http://schemas.openxmlformats.org/drawingml/2006/main"
    private const val NS_PRESENTATION = "http://schemas.openxmlformats.org/presentationml/2006/main"
    private const val NS_DOC_RELS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"

    private const val REL_OFFICE_DOCUMENT = "$NS_DOC_RELS/officeDocument"
    private const val REL_WORKSHEET = "$NS_DOC_RELS/worksheet"
    private const val REL_SLIDE = "$NS_DOC_RELS/slide"
    private const val REL_SLIDE_MASTER = "$NS_DOC_RELS/slideMaster"
    private const val REL_SLIDE_LAYOUT = "$NS_DOC_RELS/slideLayout"
    private const val REL_THEME = "$NS_DOC_RELS/theme"
    private const val REL_PRES_PROPS = "$NS_DOC_RELS/presProps"
    private const val REL_VIEW_PROPS = "$NS_DOC_RELS/viewProps"
    private const val REL_TABLE_STYLES = "$NS_DOC_RELS/tableStyles"

    private const val CONTENT_DOCX =
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"
    private const val CONTENT_XLSX =
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"
    private const val CONTENT_WORKSHEET =
        "application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"
    private const val CONTENT_PPTX =
        "application/vnd.openxmlformats-officedocument.presentationml.presentation.main+xml"
    private const val CONTENT_SLIDE =
        "application/vnd.openxmlformats-officedocument.presentationml.slide+xml"
    private const val CONTENT_SLIDE_MASTER =
        "application/vnd.openxmlformats-officedocument.presentationml.slideMaster+xml"
    private const val CONTENT_SLIDE_LAYOUT =
        "application/vnd.openxmlformats-officedocument.presentationml.slideLayout+xml"
    private const val CONTENT_THEME =
        "application/vnd.openxmlformats-officedocument.theme+xml"
    private const val CONTENT_PRES_PROPS =
        "application/vnd.openxmlformats-officedocument.presentationml.presProps+xml"
    private const val CONTENT_VIEW_PROPS =
        "application/vnd.openxmlformats-officedocument.presentationml.viewProps+xml"
    private const val CONTENT_TABLE_STYLES =
        "application/vnd.openxmlformats-officedocument.presentationml.tableStyles+xml"

    private const val XML_DECL = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
    private const val RELS_DEFAULT =
        "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
    private const val XML_DEFAULT = "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"

    /** Русские имена функций Excel -> английские имена, которые хранит OOXML. */
    private val RU_FORMULA_FUNCTIONS = listOf(
        "СРЗНАЧ" to "AVERAGE",
        "СЧЁТ" to "COUNT",
        "СЧЕТ" to "COUNT",
        "ЕСЛИ" to "IF",
        "ВПР" to "VLOOKUP",
        "СУММ" to "SUM",
        "МАКС" to "MAX",
        "МИН" to "MIN"
    )

    fun isOffice(extension: String): Boolean = normalize(extension) in OFFICE_EXTENSIONS

    fun isOfficePath(path: String): Boolean = isOffice(path.substringAfterLast('.', ""))

    /** Запись Office-документа на диск (включая /storage/... USB OTG как обычный File). */
    fun write(file: File, content: String): Boolean {
        val extension = normalize(file.extension)
        if (extension !in OFFICE_EXTENSIONS) return false
        file.parentFile?.mkdirs()
        file.outputStream().buffered().use { stream -> write(stream, extension, content) }
        return true
    }

    /** Запись через SAF (DocumentFile / ContentResolver), когда файла на диске нет. */
    fun write(resolver: ContentResolver, uri: Uri, extension: String, content: String): Boolean {
        val ext = normalize(extension)
        if (ext !in OFFICE_EXTENSIONS) return false
        val stream = resolver.openOutputStream(uri, "wt") ?: return false
        stream.use { write(it, ext, content) }
        return true
    }

    /** Ядро без Android-API: пишет пакет OOXML в произвольный поток (используется в тестах). */
    fun write(stream: OutputStream, extension: String, content: String): Boolean {
        val ext = normalize(extension)
        if (ext !in OFFICE_EXTENSIONS) return false
        val zip = ZipOutputStream(stream, Charsets.UTF_8)
        when (ext) {
            "docx" -> writeDocx(zip, content)
            "xlsx" -> writeXlsx(zip, content)
            "pptx" -> writePptx(zip, content)
        }
        zip.finish()
        zip.flush()
        return true
    }

    private fun normalize(extension: String): String =
        extension.lowercase(Locale.ROOT).trim().trimStart('.')

    private fun entry(zip: ZipOutputStream, name: String, text: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(text.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    // ---------------- Word .docx ----------------

    private fun writeDocx(zip: ZipOutputStream, markdown: String) {
        entry(
            zip, "[Content_Types].xml",
            XML_DECL + "<Types xmlns=\"$NS_CONTENT_TYPES\">$RELS_DEFAULT$XML_DEFAULT" +
                "<Override PartName=\"/word/document.xml\" ContentType=\"$CONTENT_DOCX\"/></Types>"
        )
        entry(
            zip, "_rels/.rels",
            XML_DECL + "<Relationships xmlns=\"$NS_PACKAGE_RELS\">" +
                "<Relationship Id=\"rId1\" Type=\"$REL_OFFICE_DOCUMENT\" Target=\"word/document.xml\"/></Relationships>"
        )
        entry(zip, "word/document.xml", docxDocument(markdown))
    }

    private fun docxDocument(markdown: String): String {
        val body = StringBuilder()
        val lines = markdown.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        var index = 0
        var inCode = false
        while (index < lines.size) {
            val line = lines[index]
            val trimmed = line.trim()
            if (trimmed.startsWith("```")) {
                inCode = !inCode
                index++
                continue
            }
            if (inCode) {
                body.append(docxParagraph(line, size = 18, mono = true))
                index++
                continue
            }
            if (trimmed.startsWith("|")) {
                val tableLines = ArrayList<String>()
                while (index < lines.size && lines[index].trim().startsWith("|")) {
                    tableLines += lines[index]
                    index++
                }
                body.append(docxTable(tableLines))
                continue
            }
            when {
                trimmed.isEmpty() -> Unit
                trimmed.matches(HEADING) -> {
                    val level = trimmed.takeWhile { it == '#' }.length
                    val text = trimmed.dropWhile { it == '#' }.trim()
                    body.append(docxParagraph(text, bold = true, size = headingSize(level)))
                }
                trimmed == "---" || trimmed == "***" || trimmed == "___" -> Unit
                trimmed.startsWith("- ") || trimmed.startsWith("* ") || trimmed.startsWith("+ ") ->
                    body.append(docxParagraph("• " + trimmed.drop(2).trim(), indent = 360))
                trimmed.matches(NUMBERED) -> {
                    val marker = trimmed.takeWhile { it.isDigit() || it == '.' || it == ')' }
                    body.append(
                        docxParagraph("$marker " + trimmed.drop(marker.length).trim(), indent = 360)
                    )
                }
                else -> body.append(docxParagraph(trimmed))
            }
            index++
        }
        return XML_DECL + "<w:document xmlns:w=\"$NS_WORD\"><w:body>$body" +
            "<w:sectPr><w:pgSz w:w=\"11906\" w:h=\"16838\"/>" +
            "<w:pgMar w:top=\"1134\" w:right=\"850\" w:bottom=\"1134\" w:left=\"1701\" " +
            "w:header=\"708\" w:footer=\"708\" w:gutter=\"0\"/></w:sectPr></w:body></w:document>"
    }

    private val HEADING = Regex("^#{1,6}\\s+.*")
    private val NUMBERED = Regex("^\\d+[.)]\\s+.*")

    private fun headingSize(level: Int): Int = when {
        level <= 1 -> 32
        level == 2 -> 28
        else -> 24
    }

    private fun docxParagraph(
        text: String,
        bold: Boolean = false,
        size: Int = 0,
        indent: Int = 0,
        mono: Boolean = false
    ): String {
        val props = if (indent > 0) "<w:pPr><w:ind w:left=\"$indent\"/></w:pPr>" else ""
        return "<w:p>$props${docxRuns(text, bold, size, mono)}</w:p>"
    }

    /** Inline-разметка: **жирный** превращается в отдельные w:r с <w:b/>. */
    private fun docxRuns(text: String, baseBold: Boolean, size: Int, mono: Boolean): String {
        if (text.isEmpty()) return ""
        return text.split("**").mapIndexed { index, part ->
            if (part.isEmpty()) return@mapIndexed ""
            val bold = baseBold || index % 2 == 1
            val runProps = buildString {
                append("<w:rPr>")
                if (mono) append("<w:rFonts w:ascii=\"Consolas\" w:hAnsi=\"Consolas\"/>")
                if (bold) append("<w:b/>")
                if (size > 0) append("<w:sz w:val=\"$size\"/><w:szCs w:val=\"$size\"/>")
                append("</w:rPr>")
            }
            "<w:r>$runProps<w:t xml:space=\"preserve\">${escapeXml(part)}</w:t></w:r>"
        }.joinToString("")
    }

    private fun docxTable(lines: List<String>): String {
        val rows = lines.map { splitPipeRow(it) }.filterNot { isSeparatorRow(it) }
        if (rows.isEmpty()) return ""
        val columns = rows.maxOf { it.size }
        val builder = StringBuilder()
        builder.append("<w:tbl><w:tblPr><w:tblW w:w=\"0\" w:type=\"auto\"/><w:tblBorders>")
        for (edge in listOf("top", "left", "bottom", "right", "insideH", "insideV")) {
            builder.append("<w:$edge w:val=\"single\" w:sz=\"4\" w:space=\"0\" w:color=\"auto\"/>")
        }
        builder.append("</w:tblBorders></w:tblPr>")
        rows.forEachIndexed { rowIndex, row ->
            builder.append("<w:tr>")
            for (column in 0 until columns) {
                val cell = row.getOrElse(column) { "" }
                builder.append("<w:tc><w:tcPr><w:tcW w:w=\"0\" w:type=\"auto\"/></w:tcPr>")
                builder.append(docxParagraph(cell, bold = rowIndex == 0))
                builder.append("</w:tc>")
            }
            builder.append("</w:tr>")
        }
        builder.append("</w:tbl>")
        return builder.toString()
    }

    // ---------------- Excel .xlsx ----------------

    private fun writeXlsx(zip: ZipOutputStream, content: String) {
        entry(
            zip, "[Content_Types].xml",
            XML_DECL + "<Types xmlns=\"$NS_CONTENT_TYPES\">$RELS_DEFAULT$XML_DEFAULT" +
                "<Override PartName=\"/xl/workbook.xml\" ContentType=\"$CONTENT_XLSX\"/>" +
                "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"$CONTENT_WORKSHEET\"/></Types>"
        )
        entry(
            zip, "_rels/.rels",
            XML_DECL + "<Relationships xmlns=\"$NS_PACKAGE_RELS\">" +
                "<Relationship Id=\"rId1\" Type=\"$REL_OFFICE_DOCUMENT\" Target=\"xl/workbook.xml\"/></Relationships>"
        )
        entry(
            zip, "xl/workbook.xml",
            XML_DECL + "<workbook xmlns=\"$NS_SHEET\" xmlns:r=\"$NS_DOC_RELS\">" +
                "<sheets><sheet name=\"Sheet1\" sheetId=\"1\" r:id=\"rId1\"/></sheets>" +
                "<calcPr fullCalcOnLoad=\"1\"/></workbook>"
        )
        entry(
            zip, "xl/_rels/workbook.xml.rels",
            XML_DECL + "<Relationships xmlns=\"$NS_PACKAGE_RELS\">" +
                "<Relationship Id=\"rId1\" Type=\"$REL_WORKSHEET\" Target=\"worksheets/sheet1.xml\"/></Relationships>"
        )
        entry(zip, "xl/worksheets/sheet1.xml", xlsxSheet(parseTableRows(content)))
    }

    /**
     * Строки таблицы из текста: Markdown-таблица (| a | b |), TSV, CSV через ; или ,
     * (если разделитель есть в каждой строке), иначе одна ячейка на строку.
     */
    private fun parseTableRows(content: String): List<List<String>> {
        val lines = content.replace("\r\n", "\n").replace('\r', '\n')
            .split('\n').filter { it.isNotBlank() }
        if (lines.isEmpty()) return emptyList()
        if (lines.any { '|' in it }) {
            return lines.filter { '|' in it }
                .map { splitPipeRow(it) }
                .filterNot { isSeparatorRow(it) }
        }
        if (lines.any { '\t' in it }) return lines.map { line -> line.split('\t').map { it.trim() } }
        if (lines.all { ';' in it }) return lines.map { line -> line.split(';').map { it.trim() } }
        if (lines.all { ',' in it }) return lines.map { line -> line.split(',').map { it.trim() } }
        return lines.map { listOf(it.trim()) }
    }

    private fun xlsxSheet(rows: List<List<String>>): String {
        val data = StringBuilder()
        rows.forEachIndexed { rowIndex, row ->
            data.append("<row r=\"${rowIndex + 1}\">")
            row.forEachIndexed { columnIndex, value ->
                data.append(xlsxCell(cellRef(rowIndex, columnIndex), value))
            }
            data.append("</row>")
        }
        return XML_DECL + "<worksheet xmlns=\"$NS_SHEET\"><sheetData>$data</sheetData></worksheet>"
    }

    private fun xlsxCell(ref: String, raw: String): String {
        val value = raw.trim()
        if (value.isEmpty()) return ""
        if (value.startsWith("=")) {
            val formula = translateFormula(value.substring(1))
            if (formula.isBlank()) return ""
            return "<c r=\"$ref\"><f>${escapeXml(formula)}</f></c>"
        }
        val number = when {
            value.matches(Regex("^-?\\d+(\\.\\d+)?$")) -> value
            value.matches(Regex("^-?\\d+,\\d+$")) -> value.replace(',', '.')
            else -> null
        }
        if (number != null) return "<c r=\"$ref\" t=\"n\"><v>$number</v></c>"
        return "<c r=\"$ref\" t=\"inlineStr\"><is><t xml:space=\"preserve\">" +
            "${escapeXml(value)}</t></is></c>"
    }

    private fun cellRef(row: Int, column: Int): String {
        var index = column
        val letters = StringBuilder()
        do {
            letters.insert(0, 'A' + index % 26)
            index = index / 26 - 1
        } while (index >= 0)
        return "$letters${row + 1}"
    }

    /**
     * OOXML хранит формулы в английских именах и с запятыми между аргументами,
     * независимо от локали Excel: переводим СУММ/СРЗНАЧ/ЕСЛИ/ВПР/СЧЁТ/МАКС/МИН
     * и точку с запятой в запятую.
     */
    private fun translateFormula(formula: String): String {
        var result = formula.replace(';', ',')
        for ((ru, en) in RU_FORMULA_FUNCTIONS) {
            val pattern = Regex("(?i)(?<![\\p{L}\\p{N}_])${Regex.escape(ru)}(?=\\s*\\()")
            result = pattern.replace(result, en)
        }
        return result
    }

    // ---------------- PowerPoint .pptx ----------------

    private fun writePptx(zip: ZipOutputStream, markdown: String) {
        val slides = parseSlides(markdown).ifEmpty { listOf("Слайд 1" to emptyList()) }
        val count = slides.size
        val extraId = count + 2

        val types = StringBuilder(XML_DECL)
        types.append("<Types xmlns=\"$NS_CONTENT_TYPES\">$RELS_DEFAULT$XML_DEFAULT")
        types.append("<Override PartName=\"/ppt/presentation.xml\" ContentType=\"$CONTENT_PPTX\"/>")
        types.append("<Override PartName=\"/ppt/slideMasters/slideMaster1.xml\" ContentType=\"$CONTENT_SLIDE_MASTER\"/>")
        types.append("<Override PartName=\"/ppt/slideLayouts/slideLayout1.xml\" ContentType=\"$CONTENT_SLIDE_LAYOUT\"/>")
        types.append("<Override PartName=\"/ppt/theme/theme1.xml\" ContentType=\"$CONTENT_THEME\"/>")
        types.append("<Override PartName=\"/ppt/presProps.xml\" ContentType=\"$CONTENT_PRES_PROPS\"/>")
        types.append("<Override PartName=\"/ppt/viewProps.xml\" ContentType=\"$CONTENT_VIEW_PROPS\"/>")
        types.append("<Override PartName=\"/ppt/tableStyles.xml\" ContentType=\"$CONTENT_TABLE_STYLES\"/>")
        for (index in 1..count) {
            types.append("<Override PartName=\"/ppt/slides/slide$index.xml\" ContentType=\"$CONTENT_SLIDE\"/>")
        }
        types.append("</Types>")
        entry(zip, "[Content_Types].xml", types.toString())

        entry(
            zip, "_rels/.rels",
            XML_DECL + "<Relationships xmlns=\"$NS_PACKAGE_RELS\">" +
                "<Relationship Id=\"rId1\" Type=\"$REL_OFFICE_DOCUMENT\" Target=\"ppt/presentation.xml\"/></Relationships>"
        )

        val presentation = StringBuilder(XML_DECL)
        presentation.append("<p:presentation xmlns:a=\"$NS_DRAWING\" xmlns:r=\"$NS_DOC_RELS\" xmlns:p=\"$NS_PRESENTATION\">")
        presentation.append("<p:sldMasterIdLst><p:sldMasterId id=\"2147483648\" r:id=\"rId1\"/></p:sldMasterIdLst>")
        presentation.append("<p:sldIdLst>")
        for (index in 1..count) {
            presentation.append("<p:sldId id=\"${255 + index}\" r:id=\"rId${index + 1}\"/>")
        }
        presentation.append("</p:sldIdLst>")
        presentation.append("<p:sldSz cx=\"12192000\" cy=\"6858000\"/>")
        presentation.append("<p:notesSz cx=\"6858000\" cy=\"9144000\"/>")
        presentation.append("</p:presentation>")
        entry(zip, "ppt/presentation.xml", presentation.toString())

        val presentationRels = StringBuilder(XML_DECL)
        presentationRels.append("<Relationships xmlns=\"$NS_PACKAGE_RELS\">")
        presentationRels.append("<Relationship Id=\"rId1\" Type=\"$REL_SLIDE_MASTER\" Target=\"slideMasters/slideMaster1.xml\"/>")
        for (index in 1..count) {
            presentationRels.append("<Relationship Id=\"rId${index + 1}\" Type=\"$REL_SLIDE\" Target=\"slides/slide$index.xml\"/>")
        }
        presentationRels.append("<Relationship Id=\"rId$extraId\" Type=\"$REL_PRES_PROPS\" Target=\"presProps.xml\"/>")
        presentationRels.append("<Relationship Id=\"rId${extraId + 1}\" Type=\"$REL_VIEW_PROPS\" Target=\"viewProps.xml\"/>")
        presentationRels.append("<Relationship Id=\"rId${extraId + 2}\" Type=\"$REL_TABLE_STYLES\" Target=\"tableStyles.xml\"/>")
        presentationRels.append("</Relationships>")
        entry(zip, "ppt/_rels/presentation.xml.rels", presentationRels.toString())

        entry(zip, "ppt/slideMasters/slideMaster1.xml", slideMasterXml())
        entry(
            zip, "ppt/slideMasters/_rels/slideMaster1.xml.rels",
            XML_DECL + "<Relationships xmlns=\"$NS_PACKAGE_RELS\">" +
                "<Relationship Id=\"rId1\" Type=\"$REL_SLIDE_LAYOUT\" Target=\"../slideLayouts/slideLayout1.xml\"/>" +
                "<Relationship Id=\"rId2\" Type=\"$REL_THEME\" Target=\"../theme/theme1.xml\"/></Relationships>"
        )
        entry(zip, "ppt/slideLayouts/slideLayout1.xml", slideLayoutXml())
        entry(
            zip, "ppt/slideLayouts/_rels/slideLayout1.xml.rels",
            XML_DECL + "<Relationships xmlns=\"$NS_PACKAGE_RELS\">" +
                "<Relationship Id=\"rId1\" Type=\"$REL_SLIDE_MASTER\" Target=\"../slideMasters/slideMaster1.xml\"/></Relationships>"
        )
        entry(zip, "ppt/theme/theme1.xml", themeXml())
        entry(
            zip, "ppt/presProps.xml",
            XML_DECL + "<p:presentationPr xmlns:a=\"$NS_DRAWING\" xmlns:r=\"$NS_DOC_RELS\" xmlns:p=\"$NS_PRESENTATION\"/>"
        )
        entry(
            zip, "ppt/viewProps.xml",
            XML_DECL + "<p:viewPr xmlns:a=\"$NS_DRAWING\" xmlns:r=\"$NS_DOC_RELS\" xmlns:p=\"$NS_PRESENTATION\">" +
                "<p:normalViewPr><p:restoredLeft sz=\"15620\"/><p:restoredTop sz=\"94660\"/></p:normalViewPr>" +
                "<p:gridSpacing cx=\"76200\" cy=\"76200\"/></p:viewPr>"
        )
        entry(
            zip, "ppt/tableStyles.xml",
            XML_DECL + "<a:tblStyleLst xmlns:a=\"$NS_DRAWING\" def=\"{5C22544A-7EE6-4342-B048-85BDC9FD1C3A}\"/>"
        )

        slides.forEachIndexed { index, (title, bullets) ->
            val number = index + 1
            entry(zip, "ppt/slides/slide$number.xml", slideXml(title, bullets))
            entry(
                zip, "ppt/slides/_rels/slide$number.xml.rels",
                XML_DECL + "<Relationships xmlns=\"$NS_PACKAGE_RELS\">" +
                    "<Relationship Id=\"rId1\" Type=\"$REL_SLIDE_LAYOUT\" Target=\"../slideLayouts/slideLayout1.xml\"/></Relationships>"
            )
        }
    }

    /** Слайды: # Заголовок открывает новый слайд, --- тоже, строки - буллиты. */
    private fun parseSlides(markdown: String): List<Pair<String, List<String>>> {
        val slides = ArrayList<Pair<String, List<String>>>()
        var title: String? = null
        val bullets = ArrayList<String>()

        fun flush() {
            if (title == null && bullets.isEmpty()) return
            slides += (title ?: "Слайд ${slides.size + 1}") to bullets.toList()
            title = null
            bullets.clear()
        }

        for (raw in markdown.replace("\r\n", "\n").replace('\r', '\n').split('\n')) {
            val line = raw.trim()
            when {
                line.isEmpty() -> Unit
                line == "---" || line == "***" || line == "___" -> flush()
                line.startsWith("#") -> {
                    if (title != null || bullets.isNotEmpty()) flush()
                    title = line.dropWhile { it == '#' }.trim()
                }
                line.startsWith("- ") || line.startsWith("* ") || line.startsWith("+ ") ->
                    bullets += line.drop(2).trim()
                line.matches(NUMBERED) -> bullets += line
                title == null -> title = line
                else -> bullets += line
            }
        }
        flush()
        return slides
    }

    private fun slideXml(title: String, bullets: List<String>): String {
        val tree = StringBuilder()
        tree.append("<p:cSld><p:spTree>")
        tree.append(grpSpPr())
        tree.append("<p:sp><p:nvSpPr><p:cNvPr id=\"2\" name=\"Title 1\"/>" +
            "<p:cNvSpPr><a:spLocks noGrp=\"1\"/></p:cNvSpPr><p:nvPr/></p:nvSpPr>")
        tree.append("<p:spPr><a:xfrm><a:off x=\"457200\" y=\"274638\"/>" +
            "<a:ext cx=\"11277600\" cy=\"1143000\"/></a:xfrm>" +
            "<a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></p:spPr>")
        tree.append("<p:txBody><a:bodyPr/><a:lstStyle/><a:p><a:r>" +
            "<a:rPr lang=\"ru-RU\" sz=\"3600\" b=\"1\" dirty=\"0\"/>" +
            "<a:t>${escapeXml(title)}</a:t></a:r></a:p></p:txBody></p:sp>")
        if (bullets.isNotEmpty()) {
            tree.append("<p:sp><p:nvSpPr><p:cNvPr id=\"3\" name=\"Content 2\"/>" +
                "<p:cNvSpPr><a:spLocks noGrp=\"1\"/></p:cNvSpPr><p:nvPr/></p:nvSpPr>")
            tree.append("<p:spPr><a:xfrm><a:off x=\"457200\" y=\"1600200\"/>" +
                "<a:ext cx=\"11277600\" cy=\"4800600\"/></a:xfrm>" +
                "<a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></p:spPr>")
            tree.append("<p:txBody><a:bodyPr/><a:lstStyle/>")
            for (bullet in bullets) {
                tree.append("<a:p><a:pPr marL=\"342900\" indent=\"-342900\">" +
                    "<a:buFont typeface=\"Arial\"/><a:buChar char=\"•\"/></a:pPr>" +
                    "<a:r><a:rPr lang=\"ru-RU\" sz=\"2000\" dirty=\"0\"/>" +
                    "<a:t>${escapeXml(bullet)}</a:t></a:r></a:p>")
            }
            tree.append("</p:txBody></p:sp>")
        }
        tree.append("</p:spTree></p:cSld><p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr>")
        return XML_DECL + "<p:sld xmlns:a=\"$NS_DRAWING\" xmlns:r=\"$NS_DOC_RELS\" " +
            "xmlns:p=\"$NS_PRESENTATION\">$tree</p:sld>"
    }

    private fun slideMasterXml(): String =
        XML_DECL + "<p:sldMaster xmlns:a=\"$NS_DRAWING\" xmlns:r=\"$NS_DOC_RELS\" " +
            "xmlns:p=\"$NS_PRESENTATION\"><p:cSld><p:spTree>${grpSpPr()}</p:spTree></p:cSld>" +
            "<p:clrMap bg1=\"lt1\" tx1=\"dk1\" bg2=\"lt2\" tx2=\"dk2\" accent1=\"accent1\" " +
            "accent2=\"accent2\" accent3=\"accent3\" accent4=\"accent4\" accent5=\"accent5\" " +
            "accent6=\"accent6\" hlink=\"hlink\" folHlink=\"folHlink\"/>" +
            "<p:sldLayoutIdLst><p:sldLayoutId id=\"2147483649\" r:id=\"rId1\"/></p:sldLayoutIdLst>" +
            "</p:sldMaster>"

    private fun slideLayoutXml(): String =
        XML_DECL + "<p:sldLayout xmlns:a=\"$NS_DRAWING\" xmlns:r=\"$NS_DOC_RELS\" " +
            "xmlns:p=\"$NS_PRESENTATION\" type=\"blank\" preserve=\"1\">" +
            "<p:cSld name=\"Blank\"><p:spTree>${grpSpPr()}</p:spTree></p:cSld>" +
            "<p:clrMapOvr><a:masterClrMapping/></p:clrMapOvr></p:sldLayout>"

    private fun grpSpPr(): String =
        "<p:nvGrpSpPr><p:cNvPr id=\"1\" name=\"\"/><p:cNvGrpSpPr/><p:nvPr/></p:nvGrpSpPr>" +
            "<p:grpSpPr><a:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"0\" cy=\"0\"/>" +
            "<a:chOff x=\"0\" y=\"0\"/><a:chExt cx=\"0\" cy=\"0\"/></a:xfrm></p:grpSpPr>"

    private fun themeXml(): String =
        XML_DECL + "<a:theme xmlns:a=\"$NS_DRAWING\" name=\"Falke Theme\"><a:themeElements>" +
            "<a:clrScheme name=\"Falke\">" +
            "<a:dk1><a:sysClr val=\"windowText\" lastClr=\"000000\"/></a:dk1>" +
            "<a:lt1><a:sysClr val=\"window\" lastClr=\"FFFFFF\"/></a:lt1>" +
            "<a:dk2><a:srgbClr val=\"1F1F1F\"/></a:dk2>" +
            "<a:lt2><a:srgbClr val=\"EEEEEE\"/></a:lt2>" +
            "<a:accent1><a:srgbClr val=\"1D4ED8\"/></a:accent1>" +
            "<a:accent2><a:srgbClr val=\"4C8DFF\"/></a:accent2>" +
            "<a:accent3><a:srgbClr val=\"A5A5A5\"/></a:accent3>" +
            "<a:accent4><a:srgbClr val=\"FFC000\"/></a:accent4>" +
            "<a:accent5><a:srgbClr val=\"5B9BD5\"/></a:accent5>" +
            "<a:accent6><a:srgbClr val=\"70AD47\"/></a:accent6>" +
            "<a:hlink><a:srgbClr val=\"0563C1\"/></a:hlink>" +
            "<a:folHlink><a:srgbClr val=\"954F72\"/></a:folHlink>" +
            "</a:clrScheme>" +
            "<a:fontScheme name=\"Falke\">" +
            "<a:majorFont><a:latin typeface=\"Calibri Light\"/><a:ea typeface=\"\"/><a:cs typeface=\"\"/></a:majorFont>" +
            "<a:minorFont><a:latin typeface=\"Calibri\"/><a:ea typeface=\"\"/><a:cs typeface=\"\"/></a:minorFont>" +
            "</a:fontScheme>" +
            "<a:fmtScheme name=\"Falke\">" +
            "<a:fillStyleLst>" +
            "<a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill>" +
            "<a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill>" +
            "<a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill>" +
            "</a:fillStyleLst>" +
            "<a:lnStyleLst>" +
            "<a:ln w=\"9525\" cap=\"flat\" cmpd=\"sng\" algn=\"ctr\"><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill><a:prstDash val=\"solid\"/></a:ln>" +
            "<a:ln w=\"25400\" cap=\"flat\" cmpd=\"sng\" algn=\"ctr\"><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill><a:prstDash val=\"solid\"/></a:ln>" +
            "<a:ln w=\"38100\" cap=\"flat\" cmpd=\"sng\" algn=\"ctr\"><a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill><a:prstDash val=\"solid\"/></a:ln>" +
            "</a:lnStyleLst>" +
            "<a:effectStyleLst>" +
            "<a:effectStyle><a:effectLst/></a:effectStyle>" +
            "<a:effectStyle><a:effectLst/></a:effectStyle>" +
            "<a:effectStyle><a:effectLst/></a:effectStyle>" +
            "</a:effectStyleLst>" +
            "<a:bgFillStyleLst>" +
            "<a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill>" +
            "<a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill>" +
            "<a:solidFill><a:schemeClr val=\"phClr\"/></a:solidFill>" +
            "</a:bgFillStyleLst>" +
            "</a:fmtScheme></a:themeElements></a:theme>"

    // ---------------- Общие утилиты ----------------

    private fun splitPipeRow(line: String): List<String> {
        var value = line.trim()
        if (value.startsWith("|")) value = value.substring(1)
        if (value.endsWith("|")) value = value.dropLast(1)
        return value.split('|').map { it.trim() }
    }

    private fun isSeparatorRow(row: List<String>): Boolean =
        row.isNotEmpty() && row.all { it.matches(Regex("^:?-{3,}:?$")) }

    private fun escapeXml(value: String): String = buildString(value.length) {
        for (ch in value) {
            when (ch) {
                '&' -> append("&amp;")
                '<' -> append("&lt;")
                '>' -> append("&gt;")
                '"' -> append("&quot;")
                '\'' -> append("&apos;")
                '\t', '\n', '\r' -> append(ch)
                else -> if (ch.code >= 0x20) append(ch)
            }
        }
    }
}
