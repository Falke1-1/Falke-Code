package com.example.subq_code

import com.example.subq_code.tools.LegacyOfficeReader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.Charset

/**
 * v3.8.3: нативное чтение старых Office-форматов .doc/.xls.
 * Реальных документов в репозитории нет, поэтому OLE2-контейнер,
 * поток Word и BIFF8-записи Excel собираются синтетически.
 */
class LegacyOfficeReaderTest {

    private val cp1251: Charset = Charset.forName("windows-1251")

    // ---------------- Сборка OLE2 Compound File ----------------

    private class Stream(val name: String, val data: ByteArray)

    private fun buildOle(streams: List<Stream>): ByteArray {
        val sectorSize = 512
        // Потоки минимум по 4096 байт, чтобы шли обычными секторами (miniCutoff).
        val padded = streams.map { stream ->
            val rounded = ((stream.data.size + sectorSize - 1) / sectorSize) * sectorSize
            stream.name to stream.data.copyOf(maxOf(rounded, 4096))
        }
        val totalSectors = 2 + padded.sumOf { it.second.size / sectorSize }
        val fat = IntArray(totalSectors) { -1 } // FREESECT
        fat[0] = -3 // FATSECT
        fat[1] = -2 // каталог в одном секторе
        val starts = ArrayList<Int>()
        var next = 2
        for ((_, bytes) in padded) {
            val count = bytes.size / sectorSize
            starts += next
            for (i in 0 until count) {
                fat[next + i] = if (i == count - 1) -2 else next + i + 1
            }
            next += count
        }

        val header = ByteArray(512)
        byteArrayOf(
            0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte(),
            0xA1.toByte(), 0xB1.toByte(), 0x1A, 0xE1.toByte()
        ).copyInto(header)
        putU16(header, 24, 0x003E)
        putU16(header, 26, 3)
        putU16(header, 28, 0xFFFE)
        putU16(header, 30, 9)
        putU16(header, 32, 6)
        putI32(header, 40, 0)
        putI32(header, 44, 1) // секторов FAT
        putI32(header, 48, 1) // первый сектор каталога
        putI32(header, 56, 4096) // miniCutoff
        putI32(header, 60, -2) // mini-FAT отсутствует
        putI32(header, 64, 0)
        putI32(header, 68, -2) // DIFAT отсутствует
        putI32(header, 72, 0)
        for (i in 0 until 109) putI32(header, 76 + i * 4, if (i == 0) 0 else -1)

        val fatSector = ByteArray(512)
        fat.forEachIndexed { index, value -> putI32(fatSector, index * 4, value) }

        val directory = ByteArray(512)
        writeDirEntry(directory, 0, "Root Entry", type = 5, start = -2, size = 0)
        putI32(directory, 76, 1) // root.child = первая запись
        padded.forEachIndexed { index, (name, bytes) ->
            writeDirEntry(directory, 128 * (index + 1), name, type = 2, start = starts[index], size = bytes.size)
            if (index < padded.size - 1) putI32(directory, 128 * (index + 1) + 72, index + 2)
        }

        val out = ByteArrayOutputStream()
        out.write(header)
        out.write(fatSector)
        out.write(directory)
        padded.forEach { (_, bytes) -> out.write(bytes) }
        return out.toByteArray()
    }

    private fun writeDirEntry(target: ByteArray, offset: Int, name: String, type: Int, start: Int, size: Int) {
        val nameBytes = name.toByteArray(Charsets.UTF_16LE)
        nameBytes.copyInto(target, offset)
        putU16(target, offset + 64, nameBytes.size + 2)
        target[offset + 66] = type.toByte()
        target[offset + 67] = 1
        putI32(target, offset + 68, -1)
        putI32(target, offset + 72, -1)
        putI32(target, offset + 76, -1)
        putI32(target, offset + 116, start)
        putI32(target, offset + 120, size)
    }

    // ---------------- Сборка Word .doc ----------------

    private fun makeDoc(text: String, compressed: Boolean): ByteArray {
        val textOffset = 1024
        val word = ByteArray(4096)
        putU16(word, 0, 0xA5EC)
        putU16(word, 0x0A, 0x0200) // текст в 1Table
        val stored = if (compressed) text.toByteArray(cp1251) else text.toByteArray(Charsets.UTF_16LE)
        stored.copyInto(word, textOffset)

        val clx = ByteArrayOutputStream()
        clx.write(0x02) // Pcdt
        clx.writeI32(4 * 2 + 8) // n+1 CP + n PCD
        clx.writeI32(0)
        clx.writeI32(text.length)
        clx.write(byteArrayOf(0, 0))
        clx.writeI32(if (compressed) (textOffset * 2) or 0x40000000 else textOffset)
        clx.write(byteArrayOf(0, 0))

        val table = ByteArray(4096)
        clx.toByteArray().copyInto(table, 0)
        putI32(word, 0x01A2, 0)
        putI32(word, 0x01A6, clx.size())

        return buildOle(listOf(Stream("WordDocument", word), Stream("1Table", table)))
    }

    // ---------------- Сборка Excel .xls (BIFF8) ----------------

    private fun makeXls(): ByteArray {
        val globals = ByteArrayOutputStream()
        writeRecord(globals, 0x0809, bofData(0x0005)) // глобальная секция

        val sst = ByteArrayOutputStream()
        sst.writeI32(2)
        sst.writeI32(2)
        for (value in listOf("Имя", "Значение")) {
            sst.write(u16(value.length))
            sst.write(1) // строки в UTF-16
            sst.write(value.toByteArray(Charsets.UTF_16LE))
        }
        writeRecord(globals, 0x00FC, sst.toByteArray())

        // BOUNDSHEET: 4 offset + 2 grbit + 1 cch + 1 flags + имя.
        val sheetName = "Лист1"
        val boundsheetLength = 4 + 2 + 1 + 1 + sheetName.length * 2
        val sheetOffset = globals.size() + (4 + boundsheetLength) + 4
        val boundsheet = ByteArray(boundsheetLength)
        putI32(boundsheet, 0, sheetOffset)
        boundsheet[6] = sheetName.length.toByte()
        boundsheet[7] = 1
        sheetName.toByteArray(Charsets.UTF_16LE).copyInto(boundsheet, 8)
        writeRecord(globals, 0x0085, boundsheet)
        writeRecord(globals, 0x000A, ByteArray(0)) // EOF глобальной секции

        val sheet = ByteArrayOutputStream()
        writeRecord(sheet, 0x0809, bofData(0x0010)) // лист

        writeRecord(sheet, 0x00FD, cellData(row = 0, col = 0, tail = u32(0))) // LABELSST
        writeRecord(sheet, 0x00FD, cellData(row = 1, col = 0, tail = u32(1)))
        val number = cellData(row = 0, col = 1, tail = byteArrayOf())
        val numberRecord = number + longBytes(42.5.toRawBits())
        writeRecord(sheet, 0x0203, numberRecord) // NUMBER
        writeRecord(sheet, 0x027E, cellData(row = 1, col = 1, tail = u32(100 shl 2 or 2))) // RK = 100
        val mulrk = ByteArrayOutputStream()
        mulrk.write(u16(2)) // строка
        mulrk.write(u16(0)) // первая колонка
        mulrk.write(u16(0))
        mulrk.write(u32((1.5.toRawBits() ushr 32).toInt() and 0xFFFFFFFC.toInt()))
        mulrk.write(u16(0))
        mulrk.write(u32((7 shl 2) or 2))
        mulrk.write(u16(1)) // последняя колонка
        writeRecord(sheet, 0x00BD, mulrk.toByteArray()) // MULRK

        writeRecord(sheet, 0x000A, ByteArray(0)) // EOF листа

        return buildOle(listOf(Stream("Workbook", globals.toByteArray() + sheet.toByteArray())))
    }

    private fun cellData(row: Int, col: Int, tail: ByteArray): ByteArray =
        u16(row) + u16(col) + u16(0) + tail

    private fun bofData(type: Int): ByteArray {
        val data = ByteArray(16)
        putU16(data, 0, 0x0600)
        putU16(data, 2, type)
        return data
    }

    private fun writeRecord(out: ByteArrayOutputStream, id: Int, data: ByteArray) {
        out.write(u16(id))
        out.write(u16(data.size))
        out.write(data)
    }

    // ---------------- Тесты ----------------

    @Test
    fun docUtf16TextIsExtracted() {
        val root = createTempDir(prefix = "subq-legacy-doc")
        val file = File(root, "Задание.doc")
        file.writeBytes(makeDoc("Практическая работа\rВторой абзац\r", compressed = false))

        val text = LegacyOfficeReader.read(file)
        assertEquals("Практическая работа\nВторой абзац", text)
    }

    @Test
    fun docCompressedCp1251PieceIsDecoded() {
        val root = createTempDir(prefix = "subq-legacy-doc-cp1251")
        val file = File(root, "Сжатый.doc")
        file.writeBytes(makeDoc("Сжатый текст\r", compressed = true))

        assertEquals("Сжатый текст", LegacyOfficeReader.read(file))
    }

    @Test
    fun xlsCellsAreRebuiltAsTable() {
        val root = createTempDir(prefix = "subq-legacy-xls")
        val file = File(root, "Оценки.xls")
        file.writeBytes(makeXls())

        val text = LegacyOfficeReader.read(file)
        assertEquals("Имя | 42.5\nЗначение | 100\n1.5 | 7", text)
    }

    @Test
    fun brokenOleFallsBackToReadableText() {
        val magic = byteArrayOf(
            0xD0.toByte(), 0xCF.toByte(), 0x11, 0xE0.toByte(),
            0xA1.toByte(), 0xB1.toByte(), 0x1A, 0xE1.toByte()
        )
        val payload = "Повреждённый документ с текстом задания".toByteArray(Charsets.UTF_16LE)
        val file = File(createTempDir(prefix = "subq-legacy-broken"), "broken.doc")
        file.writeBytes(magic + ByteArray(64) + payload + ByteArray(64))

        val text = LegacyOfficeReader.read(file)
        assertTrue(text, text.contains("Повреждённый документ с текстом задания"))
    }

    @Test
    fun outputIsCappedLikeReadFile() {
        val longText = "А".repeat(70_000)
        val file = File(createTempDir(prefix = "subq-legacy-long"), "long.doc")
        file.writeBytes(longText.toByteArray(Charsets.UTF_16LE))

        val text = LegacyOfficeReader.read(file)
        assertTrue(text.length.toString(), text.length <= LegacyOfficeReader.MAX_OUTPUT + 20)
        assertTrue(text, text.endsWith("… (обрезано)"))
    }

    @Test
    fun garbageDoesNotCrash() {
        val root = createTempDir(prefix = "subq-legacy-garbage")
        val noisy = ByteArray(2048) { (it * 37).toByte() }
        // На мусоре не падаем и не зависаем: вывод ограничен.
        val text = LegacyOfficeReader.read(File(root, "junk.xls").apply { writeBytes(noisy) })
        assertTrue(text.length.toString(), text.length <= LegacyOfficeReader.MAX_OUTPUT + 20)
        // Одни нули не содержат читаемого текста.
        assertEquals("", LegacyOfficeReader.read(ByteArray(4096), "doc"))
    }

    // ---------------- Утилиты записи ----------------

    private fun putU16(target: ByteArray, offset: Int, value: Int) {
        target[offset] = value.toByte()
        target[offset + 1] = (value ushr 8).toByte()
    }

    private fun putI32(target: ByteArray, offset: Int, value: Int) {
        target[offset] = value.toByte()
        target[offset + 1] = (value ushr 8).toByte()
        target[offset + 2] = (value ushr 16).toByte()
        target[offset + 3] = (value ushr 24).toByte()
    }

    private fun u16(value: Int): ByteArray = ByteArray(2).also { putU16(it, 0, value) }

    private fun u32(value: Int): ByteArray = ByteArray(4).also { putI32(it, 0, value) }

    private fun longBytes(value: Long): ByteArray = ByteArray(8) { index ->
        (value ushr (index * 8)).toByte()
    }

    private fun ByteArrayOutputStream.writeI32(value: Int) {
        write(u32(value))
    }
}
