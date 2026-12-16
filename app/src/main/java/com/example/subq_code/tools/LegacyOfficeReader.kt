package com.example.subq_code.tools

import java.io.ByteArrayOutputStream
import java.io.File
import java.math.BigDecimal
import java.nio.charset.Charset
import java.util.Locale
import java.util.TreeMap

/**
 * Нативное чтение старых бинарных файлов Microsoft Office 97-2003 (.doc/.xls)
 * прямо на устройстве: OLE2 Compound File + текстовый поток Word или BIFF8-записи Excel.
 * Без Apache POI и внешних утилит (antiword/catdoc).
 */
object LegacyOfficeReader {

    /** Как и обычный read_file: больше 60 000 символов в контекст не отдаём. */
    const val MAX_OUTPUT = 60_000

    /** Не читаем в память больше 48 МБ: документ Word/Excel такого размера уже аномален. */
    private const val MAX_INPUT = 48 * 1024 * 1024

    private val CP1251: Charset =
        runCatching { Charset.forName("windows-1251") }.getOrDefault(Charsets.ISO_8859_1)

    /**
     * Текст файла .doc/.xls. Пустая строка означает, что в документе не нашлось
     * читаемого текста; исключения наружу не выходят.
     */
    fun read(file: File): String {
        val bytes = runCatching { readCapped(file) }.getOrNull() ?: return ""
        return read(bytes, file.extension)
    }

    /** То же для потока SAF/DocumentFile, когда файла на диске нет. */
    fun read(bytes: ByteArray, extension: String): String {
        if (bytes.isEmpty()) return ""
        val ole = OleReader.parse(bytes)
        val ext = extension.lowercase(Locale.ROOT).trimStart('.')
        val text = runCatching {
            when (ext) {
                "doc" -> docText(ole)
                    .ifBlank { fallbackText(ole?.stream("WordDocument") ?: bytes) }
                "xls" -> xlsText(ole)
                    .ifBlank { fallbackText(ole?.stream("Workbook") ?: ole?.stream("Book") ?: bytes) }
                else -> ""
            }
        }.getOrDefault("")
        return limit(text)
    }

    private fun readCapped(file: File): ByteArray {
        if (file.length() <= MAX_INPUT) return file.readBytes()
        val buffer = ByteArray(MAX_INPUT)
        var read = 0
        file.inputStream().use { input ->
            while (read < MAX_INPUT) {
                val count = input.read(buffer, read, MAX_INPUT - read)
                if (count <= 0) break
                read += count
            }
        }
        return buffer.copyOf(read)
    }

    private fun limit(text: String): String {
        val clean = text.trim()
        return if (clean.length > MAX_OUTPUT) clean.take(MAX_OUTPUT) + "\n… (обрезано)" else clean
    }

    // ---------------- Word .doc ----------------

    private fun docText(ole: OleReader?): String {
        val word = ole?.stream("WordDocument") ?: return ""
        if (word.size < 0x1AA) return ""
        // FibBase.wIdent: 0xA5EC у Word 97-2003.
        if (word.u16(0) != 0xA5EC) return ""
        val flags = word.u16(0x0A)
        val tableName = if (flags and 0x0200 != 0) "1Table" else "0Table"
        val table = ole.stream(tableName) ?: return ""
        val fcClx = word.i32(0x01A2)
        val lcbClx = word.i32(0x01A6)
        if (fcClx < 0 || lcbClx <= 0 || fcClx.toLong() + lcbClx > table.size) return ""
        val clx = table.copyOfRange(fcClx, fcClx + lcbClx)

        var pos = 0
        while (pos < clx.size) {
            when (clx[pos].toInt() and 0xFF) {
                // Prc: свойство Word, пропускаем.
                0x01 -> {
                    if (pos + 3 > clx.size) return ""
                    pos += 3 + clx.u16(pos + 1)
                }
                // Pcdt: таблица кусков текста.
                0x02 -> {
                    if (pos + 5 > clx.size) return ""
                    val lcb = clx.i32(pos + 1)
                    pos += 5
                    if (lcb <= 0 || pos.toLong() + lcb > clx.size) return ""
                    return cleanWordText(piecesToText(word, clx, pos, lcb))
                }
                else -> return ""
            }
        }
        return ""
    }

    /**
     * Поток WordDocument хранит текст кусками: таблица PlcPcd даёт границы символов (CP)
     * и позицию в файле. Сжатые куски (fCompressed) - однобайтовые в Windows-1251,
     * остальные - UTF-16LE (основной формат для кириллицы в Word 97-2003).
     */
    private fun piecesToText(word: ByteArray, clx: ByteArray, start: Int, length: Int): String {
        val end = start + length
        if ((length - 4) % 12 != 0) return ""
        val count = (length - 4) / 12
        val pcdBase = start + (count + 1) * 4
        val text = StringBuilder()
        for (index in 0 until count) {
            val cpStart = clx.i32(start + index * 4)
            val cpEnd = clx.i32(start + (index + 1) * 4)
            val chars = cpEnd - cpStart
            if (chars <= 0) continue
            val pcd = pcdBase + index * 8
            if (pcd + 8 > end) break
            val fcRaw = clx.i32(pcd + 2)
            val compressed = fcRaw and 0x40000000 != 0
            val fc = if (compressed) (fcRaw and 0x3FFFFFFF) / 2 else fcRaw and 0x3FFFFFFF
            if (fc < 0 || fc >= word.size) continue
            if (compressed) {
                val slice = word.safeSlice(fc, chars)
                text.append(String(slice, CP1251))
            } else {
                val slice = word.safeSlice(fc, chars * 2)
                text.append(String(slice, Charsets.UTF_16LE))
            }
        }
        return text.toString()
    }

    private fun cleanWordText(raw: String): String {
        val out = StringBuilder(raw.length)
        var inFieldInstruction = false
        for (ch in raw) {
            when {
                ch == '\u0013' -> inFieldInstruction = true
                ch == '\u0014' -> inFieldInstruction = false
                ch == '\u0015' -> inFieldInstruction = false
                inFieldInstruction -> Unit
                ch == '\r' -> out.append('\n')
                ch == '\u0007' -> out.append('\t')
                ch == '\n' || ch == '\t' -> out.append(ch)
                ch.code < 0x20 -> Unit
                ch == '\u00A0' -> out.append(' ')
                else -> out.append(ch)
            }
        }
        return out.toString()
            .replace(Regex("[ \\t]{2,}"), " ")
            .replace(Regex(" *\\n *"), "\n")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    // ---------------- Excel .xls ----------------

    private fun xlsText(ole: OleReader?): String {
        val book = ole?.stream("Workbook") ?: ole?.stream("Book") ?: return ""
        // BIFF8 начинается с BOF 0x0809 и версии 0x0600; BIFF5 и старше уйдут в fallback.
        if (book.u16(0) != 0x0809 || book.u16(4) < 0x0600) return ""

        val sst = ArrayList<String>()
        val sheets = ArrayList<Pair<String, Int>>()
        var pos = 0
        var inGlobals = true
        while (pos + 4 <= book.size && inGlobals) {
            val id = book.u16(pos)
            val len = book.u16(pos + 2)
            val data = pos + 4
            if (data + len > book.size) break
            when (id) {
                0x00FC -> { // SST
                    val segments = ArrayList<ByteArray>()
                    segments += book.copyOfRange(data, data + len)
                    var next = data + len
                    while (next + 4 <= book.size && book.u16(next) == 0x003C) { // CONTINUE
                        val contLen = book.u16(next + 2)
                        if (next + 4 + contLen > book.size) break
                        segments += book.copyOfRange(next + 4, next + 4 + contLen)
                        next += 4 + contLen
                    }
                    pos = next
                    parseSst(segments, sst)
                    continue
                }
                0x0085 -> { // BOUNDSHEET
                    val offset = book.i32(data)
                    val nameLength = book.u8(data + 6)
                    val nameFlags = book.u8(data + 7)
                    val name = if (nameLength > 0) {
                        val byteCount = if (nameFlags and 0x01 != 0) nameLength * 2 else nameLength
                        val slice = book.safeSlice(data + 8, byteCount)
                        if (nameFlags and 0x01 != 0) {
                            String(slice, Charsets.UTF_16LE)
                        } else {
                            String(slice, Charsets.ISO_8859_1)
                        }
                    } else {
                        ""
                    }
                    sheets += name to offset
                }
                0x000A -> inGlobals = false // EOF глобальной секции
            }
            pos = data + len
        }

        val builder = StringBuilder()
        val multiple = sheets.count { it.second > 0 } > 1
        for ((name, offset) in sheets) {
            if (offset <= 0 || offset >= book.size) continue
            val rows = readSheet(book, offset, sst)
            if (rows.isEmpty()) continue
            if (multiple && name.isNotBlank()) builder.append("===== ").append(name).append(" =====\n")
            val maxCol = rows.values.maxOfOrNull { row -> row.keys.maxOrNull() ?: 0 } ?: 0
            for ((rowIndex, row) in rows) {
                val cells = (0..maxCol).map { col -> row[col].orEmpty() }
                val line = cells.joinToString(" | ").trimEnd(' ', '|').trimEnd()
                if (line.isNotEmpty()) builder.append(line).append('\n')
            }
            builder.append('\n')
        }
        // Если листов не нашли, но строки в SST есть - отдаём хотя бы их.
        if (builder.isBlank() && sst.isNotEmpty()) {
            return sst.filter { it.isNotBlank() }.joinToString("\n")
        }
        return builder.toString().trim()
    }

    private fun readSheet(book: ByteArray, offset: Int, sst: List<String>): TreeMap<Int, TreeMap<Int, String>> {
        val rows = TreeMap<Int, TreeMap<Int, String>>()
        fun put(row: Int, col: Int, value: String) {
            if (value.isEmpty()) return
            rows.getOrPut(row) { TreeMap() }[col] = value
        }
        var pendingStringCell: Pair<Int, Int>? = null
        var pos = offset
        var guard = 0
        while (pos + 4 <= book.size && guard < 2_000_000) {
            guard++
            val id = book.u16(pos)
            val len = book.u16(pos + 2)
            val data = pos + 4
            if (data + len > book.size) break
            when (id) {
                0x000A -> break // EOF листа
                0x00FD -> { // LABELSST
                    if (len >= 10) {
                        val row = book.u16(data)
                        val col = book.u16(data + 2)
                        val index = book.i32(data + 6)
                        put(row, col, sst.getOrElse(index) { "" })
                    }
                }
                0x0204 -> { // LABEL (BIFF8)
                    if (len >= 8) {
                        val row = book.u16(data)
                        val col = book.u16(data + 2)
                        put(row, col, readUnicodeString(book, data + 6, data + len))
                    }
                }
                0x0203 -> { // NUMBER
                    if (len >= 14) {
                        val row = book.u16(data)
                        val col = book.u16(data + 2)
                        val bits = book.longAt(data + 6)
                        put(row, col, formatNumber(java.lang.Double.longBitsToDouble(bits)))
                    }
                }
                0x027E -> { // RK
                    if (len >= 10) {
                        val row = book.u16(data)
                        val col = book.u16(data + 2)
                        put(row, col, formatNumber(rkToDouble(book.i32(data + 6))))
                    }
                }
                0x00BD -> { // MULRK
                    if (len >= 6) {
                        val row = book.u16(data)
                        val firstCol = book.u16(data + 2)
                        val count = (len - 6) / 6
                        for (i in 0 until count) {
                            val rk = book.i32(data + 4 + i * 6 + 2)
                            put(row, firstCol + i, formatNumber(rkToDouble(rk)))
                        }
                    }
                }
                0x0006 -> { // FORMULA с кэшированным значением
                    if (len >= 14) {
                        val row = book.u16(data)
                        val col = book.u16(data + 2)
                        val type = book.u8(data + 6)
                        if (book.u16(data + 12) == 0xFFFF) {
                            when (type) {
                                0 -> pendingStringCell = row to col
                                1 -> put(row, col, if (book.u8(data + 8) != 0) "ИСТИНА" else "ЛОЖЬ")
                                3 -> Unit
                                else -> put(row, col, "ошибка")
                            }
                        } else {
                            val bits = book.longAt(data + 6)
                            put(row, col, formatNumber(java.lang.Double.longBitsToDouble(bits)))
                        }
                    }
                }
                0x0207 -> { // STRING: кэшированное текстовое значение предыдущей FORMULA
                    val cell = pendingStringCell
                    if (cell != null && len >= 3) {
                        put(cell.first, cell.second, readUnicodeString(book, data, data + len))
                    }
                    pendingStringCell = null
                }
                0x0205 -> { // BOOLERR
                    if (len >= 8) {
                        val row = book.u16(data)
                        val col = book.u16(data + 2)
                        val value = book.u8(data + 6)
                        val isError = book.u8(data + 7)
                        put(
                            row, col,
                            if (isError != 0) "ошибка" else if (value != 0) "ИСТИНА" else "ЛОЖЬ"
                        )
                    }
                }
            }
            pos = data + len
        }
        return rows
    }

    /** SST: shared string table. Строки могут продолжаться в CONTINUE-записях. */
    private fun parseSst(segments: List<ByteArray>, out: MutableList<String>) {
        val reader = SegmentReader(segments)
        reader.u32() // cstTotal
        val unique = reader.u32() ?: 0L
        var count = 0L
        while (count < unique && reader.hasMore()) {
            val cch = reader.u16() ?: break
            val flags = reader.u8() ?: break
            val high = flags and 0x01 != 0
            val rich = flags and 0x08 != 0
            val ext = flags and 0x04 != 0
            val runs = if (rich) reader.u16() ?: 0 else 0
            val extSize = if (ext) (reader.u32()?.toInt() ?: 0) else 0
            out += reader.readChars(cch, high)
            reader.skip(runs * 4)
            reader.skip(extSize)
            count++
        }
    }

    /** XLUnicodeString без rich/ext: cch u16, флаги, символы. */
    private fun readUnicodeString(book: ByteArray, start: Int, end: Int): String {
        if (start + 3 > end) return ""
        val cch = book.u16(start)
        val flags = book.u8(start + 2)
        val high = flags and 0x01 != 0
        val charsStart = start + 3
        val byteCount = if (high) cch * 2 else cch
        if (charsStart + byteCount > end) return ""
        val slice = book.copyOfRange(charsStart, charsStart + byteCount)
        return if (high) String(slice, Charsets.UTF_16LE) else String(slice, Charsets.ISO_8859_1)
    }

    private fun rkToDouble(rk: Int): Double {
        val value = if (rk and 0x02 != 0) {
            (rk shr 2).toDouble()
        } else {
            java.lang.Double.longBitsToDouble((rk.toLong() and 0xFFFFFFFCL) shl 32)
        }
        return if (rk and 0x01 != 0) value / 100.0 else value
    }

    private fun formatNumber(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return value.toString()
        return if (value == Math.rint(value) && Math.abs(value) < 1e15) {
            value.toLong().toString()
        } else {
            BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()
        }
    }

    /**
     * Чтение SST-строк через границы CONTINUE-записей: в начале новой записи
     * идёт байт флагов (fHighByte), символы между записями не разрезаются.
     */
    private class SegmentReader(private val segments: List<ByteArray>) {
        private var segment = 0
        private var pos = 0

        fun hasMore(): Boolean =
            segment < segments.size && (pos < segments[segment].size || segment < segments.size - 1)

        private fun ensure(): Boolean {
            while (segment < segments.size && pos >= segments[segment].size) {
                segment++
                pos = 0
            }
            return segment < segments.size
        }

        fun u8(): Int? {
            if (!ensure()) return null
            return segments[segment][pos++].toInt() and 0xFF
        }

        fun u16(): Int? {
            val low = u8() ?: return null
            val high = u8() ?: return null
            return low or (high shl 8)
        }

        fun u32(): Long? {
            val low = u16() ?: return null
            val high = u16() ?: return null
            return (low.toLong() and 0xFFFFFFFFL) or (high.toLong() shl 16)
        }

        fun skip(count: Int) {
            var left = count
            while (left > 0 && ensure()) {
                val take = minOf(left, segments[segment].size - pos)
                pos += take
                left -= take
            }
        }

        fun readChars(cch: Int, initialHigh: Boolean): String {
            val builder = StringBuilder(cch)
            var high = initialHigh
            var left = cch
            while (left > 0) {
                if (!ensure()) break
                // Начало CONTINUE-записи внутри строки: новый байт флагов.
                if (pos == 0 && segment > 0) {
                    high = (u8() ?: break) and 0x01 != 0
                    if (!ensure()) break
                }
                val current = segments[segment]
                if (high) {
                    if (pos + 2 > current.size) break
                    val code = (current[pos].toInt() and 0xFF) or
                        ((current[pos + 1].toInt() and 0xFF) shl 8)
                    builder.append(code.toChar())
                    pos += 2
                } else {
                    builder.append((current[pos].toInt() and 0xFF).toChar())
                    pos++
                }
                left--
            }
            return builder.toString()
        }
    }

    // ---------------- Fallback для повреждённых файлов ----------------

    /**
     * Если OLE2-структура нестандартная, вытаскиваем читаемые куски текста
     * в UTF-16LE (основной формат Word) или Windows-1251 - без крашей.
     */
    private fun fallbackText(bytes: ByteArray): String {
        val utf16 = utf16Runs(bytes)
        val letters16 = utf16.count { it.isLetter() }
        if (letters16 >= 20) return utf16
        val single = cp1251Runs(bytes)
        return if (single.count { it.isLetter() } > letters16) single else utf16
    }

    private fun utf16Runs(bytes: ByteArray): String {
        val runs = ArrayList<String>()
        val current = StringBuilder()
        var index = 0
        while (index + 1 < bytes.size) {
            val code = (bytes[index].toInt() and 0xFF) or ((bytes[index + 1].toInt() and 0xFF) shl 8)
            val ch = code.toChar()
            if (isReadableChar(ch)) {
                current.append(ch)
            } else {
                if (current.length >= 5) runs += current.toString().trim()
                current.clear()
            }
            index += 2
        }
        if (current.length >= 5) runs += current.toString().trim()
        return runs.joinToString("\n")
    }

    private fun cp1251Runs(bytes: ByteArray): String {
        val runs = ArrayList<String>()
        val current = StringBuilder()
        for (byte in bytes) {
            val ch = String(byteArrayOf(byte), CP1251)[0]
            if (isReadableChar(ch)) {
                current.append(ch)
            } else {
                if (current.length >= 12) runs += current.toString().trim()
                current.clear()
            }
        }
        if (current.length >= 12) runs += current.toString().trim()
        return runs.joinToString("\n")
    }

    private fun isReadableChar(ch: Char): Boolean = when {
        ch == '\n' || ch == '\r' || ch == '\t' -> true
        ch.code < 0x20 -> false
        ch.isLetterOrDigit() -> true
        ch in " .,;:!?()-–—\"'«»№%+/=*_[]{}<>@#$&|\\~^`" -> true
        else -> false
    }

    // ---------------- OLE2 Compound File ----------------

    private const val END_OF_CHAIN = -2
    private const val FREE_SECT = -1
    private const val FAT_SECT = -3

    private class DirEntry(val name: String, val type: Int, val start: Int, val size: Long)

    /** Минимальный разбор OLE2: FAT/DIFAT, каталог, mini-FAT и mini-поток. */
    private class OleReader(source: ByteArray) {
        private val data = source
        private val sectorSize: Int
        private val miniSectorSize: Int
        private val miniCutoff: Int
        private val fat: IntArray
        private val miniFat: IntArray
        private val directory: List<DirEntry>
        private val miniStream: ByteArray

        init {
            require(data.size >= 512)
            require(OLE_MAGIC.indices.all { data[it] == OLE_MAGIC[it] })
            sectorSize = 1 shl data.u16(30)
            miniSectorSize = 1 shl data.u16(32)
            require(sectorSize in 128..65536 && miniSectorSize in 16..sectorSize)
            miniCutoff = data.i32(56).let { if (it <= 0) 4096 else it }
            val fatSectorCount = data.i32(44)
            val firstDirSector = data.i32(48)
            val firstMiniFat = data.i32(60)
            val miniFatCount = data.i32(64)
            val firstDifat = data.i32(68)
            val difatCount = data.i32(72)

            // Список секторов FAT: 109 записей в заголовке + цепочка DIFAT.
            val fatSectors = ArrayList<Int>()
            for (i in 0 until 109) {
                val sector = data.i32(76 + i * 4)
                if (sector >= 0) fatSectors += sector
            }
            var difat = firstDifat
            var guard = 0
            val perDifat = sectorSize / 4 - 1
            while (difat >= 0 && guard <= difatCount) {
                val sector = sector(difat) ?: break
                for (i in 0 until perDifat) {
                    val entry = sector.i32(i * 4)
                    if (entry >= 0) fatSectors += entry
                }
                difat = sector.i32(perDifat * 4)
                guard++
            }

            val fatEntries = fatSectors.size * (sectorSize / 4)
            fat = IntArray(fatEntries) { FREE_SECT }
            var index = 0
            for (sectorIndex in fatSectors) {
                val sector = sector(sectorIndex) ?: continue
                for (i in 0 until sectorSize / 4) {
                    if (index < fat.size) fat[index++] = sector.i32(i * 4)
                }
            }
            if (fatSectorCount > 0 && fatSectors.isEmpty()) require(false)

            val dirBytes = chain(firstDirSector, fat) { sector(it) } ?: ByteArray(0)
            directory = buildList {
                var offset = 0
                while (offset + 128 <= dirBytes.size) {
                    val type = dirBytes[offset + 66].toInt() and 0xFF
                    if (type == 0) break
                    val nameLength = dirBytes.u16(offset + 64)
                    val nameChars = ((nameLength - 2).coerceAtLeast(0)) / 2
                    val name = String(
                        dirBytes.safeSlice(offset, nameChars * 2),
                        Charsets.UTF_16LE
                    )
                    add(
                        DirEntry(
                            name = name,
                            type = type,
                            start = dirBytes.i32(offset + 116),
                            size = dirBytes.i32(offset + 120).toLong() and 0xFFFFFFFFL
                        )
                    )
                    offset += 128
                }
            }

            val root = directory.firstOrNull { it.type == 5 }
            val miniBytes = if (root != null && root.start >= 0 && root.size > 0) {
                chain(root.start, fat) { sector(it) } ?: ByteArray(0)
            } else {
                ByteArray(0)
            }
            miniStream = if (root != null) {
                miniBytes.copyOf(minOf(root.size, miniBytes.size.toLong()).toInt())
            } else {
                miniBytes
            }

            miniFat = if (firstMiniFat >= 0 && miniFatCount > 0) {
                val bytes = chain(firstMiniFat, fat) { sector(it) } ?: ByteArray(0)
                IntArray(bytes.size / 4) { bytes.i32(it * 4) }
            } else {
                IntArray(0)
            }
        }

        fun stream(name: String): ByteArray? {
            val entry = directory.firstOrNull {
                it.type == 2 && it.name.equals(name, ignoreCase = true)
            } ?: return null
            val size = entry.size.coerceIn(0, MAX_INPUT.toLong()).toInt()
            if (size == 0) return ByteArray(0)
            val content = if (entry.size < miniCutoff) {
                chain(entry.start, miniFat) { miniSector(it) }
            } else {
                chain(entry.start, fat) { sector(it) }
            } ?: return null
            return content.copyOf(minOf(size, content.size))
        }

        private fun sector(index: Int): ByteArray? {
            if (index < 0) return null
            val offset = (index + 1) * sectorSize
            if (offset < 0 || offset.toLong() + sectorSize > data.size) return null
            return data.copyOfRange(offset, offset + sectorSize)
        }

        private fun miniSector(index: Int): ByteArray? {
            if (index < 0) return null
            val offset = index * miniSectorSize
            if (offset.toLong() + miniSectorSize > miniStream.size) return null
            return miniStream.copyOfRange(offset, offset + miniSectorSize)
        }

        private fun chain(start: Int, table: IntArray, read: (Int) -> ByteArray?): ByteArray? {
            if (start < 0) return null
            val out = ByteArrayOutputStream()
            val seen = HashSet<Int>()
            var current = start
            while (current >= 0 && current < table.size && seen.add(current)) {
                val chunk = read(current) ?: break
                out.write(chunk)
                current = table[current]
            }
            return out.toByteArray()
        }

        companion object {
            fun parse(data: ByteArray): OleReader? = runCatching { OleReader(data) }.getOrNull()
        }
    }

    private val OLE_MAGIC = byteArrayOf(
        0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte(),
        0xA1.toByte(), 0xB1.toByte(), 0x1A, 0xE1.toByte()
    )
}

private fun ByteArray.u8(offset: Int): Int =
    if (offset in indices) this[offset].toInt() and 0xFF else 0

private fun ByteArray.u16(offset: Int): Int =
    if (offset >= 0 && offset + 2 <= size) {
        (this[offset].toInt() and 0xFF) or ((this[offset + 1].toInt() and 0xFF) shl 8)
    } else {
        0
    }

private fun ByteArray.i32(offset: Int): Int =
    if (offset >= 0 && offset + 4 <= size) {
        (this[offset].toInt() and 0xFF) or
            ((this[offset + 1].toInt() and 0xFF) shl 8) or
            ((this[offset + 2].toInt() and 0xFF) shl 16) or
            ((this[offset + 3].toInt() and 0xFF) shl 24)
    } else {
        0
    }

private fun ByteArray.longAt(offset: Int): Long =
    if (offset >= 0 && offset + 8 <= size) {
        (i32(offset).toLong() and 0xFFFFFFFFL) or (i32(offset + 4).toLong() shl 32)
    } else {
        0L
    }

private fun ByteArray.safeSlice(start: Int, count: Int): ByteArray {
    if (start < 0 || count <= 0 || start >= size) return ByteArray(0)
    return copyOfRange(start, minOf(start + count, size))
}
