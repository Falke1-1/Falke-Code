package com.example.subq_code.tools

import android.app.SearchManager
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings
import com.example.subq_code.data.CurrentDateContext
import com.example.subq_code.data.ExternalStorage
import com.example.subq_code.data.GitManager
import com.example.subq_code.data.StorageMount
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.zip.CRC32
import java.util.zip.ZipInputStream
import kotlin.concurrent.thread

/**
 * Личный стиль учебных Java-работ пользователя (практики 6–11), выделенный по сданным
 * исходникам: транслит, классические циклы и минимум «сахара».
 */
internal const val STUDENT_JAVA_STYLE =
    "Личный стиль учебных Java-работ пользователя (соблюдай его в решении): " +
        "имена переменных и методов — русский транслит в lowerCamelCase (mas, summa, proizv, kol, " +
        "sred, razn, otvet, chislo1, vernyOtvet, podKorn), массивы mas, размеры n и m, счётчики i, j, k; " +
        "Scanner sc = new Scanner(System.in); Random rnd = new Random(); " +
        "только классические циклы for (int i = 0; i < n; i++), while и do while, без enhanced-for, " +
        "лямбд и Stream API; счётчик объявляй прямо в заголовке цикла, а не отдельным int i; " +
        "ветвления if/else (часто вложенные) и switch с case на одной строке и break; " +
        "накопители вручную: sum = sum + x; kol = kol + 1; proizv = proizv * x; " +
        "модуль через x * (-1), а не Math.abs; " +
        "вывод System.out.println(\"Подпись: \" + значение), часто подпись и значение отдельными " +
        "строками, приглашения «Введите ...: », на неверный ввод шутливое «Шарик ты балбес!», " +
        "выводи только то, что просит задание, без лишних строк; ЗАПРЕЩЕНО выводить на экран " +
        "сгенерированный массив (Random) или промежуточные значения, если в задании прямо не сказано " +
        "вывести исходный массив — выводи ТОЛЬКО итоговые значения, перечисленные в задании / блоке " +
        "«Выходные данные»; " +
        "скобка { на той же строке, отступ ровно 4 пробела на уровень, } else { вместе, без пустой " +
        "строки сразу после { класса — main идёт следующей строкой, и вообще не вставляй пустые строки " +
        "между операторами и блоками: код идёт подряд, как в pract6–Pr11; внутри выражений только " +
        "одиночные пробелы, без выравнивания пробелами; " +
        "комментарии минимальные: одна // строка с заданием сверху (не две-три) или редкие строчные " +
        "пометки, без Javadoc и академических блоков; без try/catch, List, Map и лямбд; массивы int[], " +
        "int[][], double[]; вспомогательные public static методы после main только если действительно " +
        "нужны. " +
        "Просто и линейно: каждая переменная видна, без «умного» сахара."

/**
 * Жёсткое ограничение учебных решений стандартом Java 8: проект NetBeans собирается
 * с source/target 1.8, поэтому API и синтаксис Java 9+ не компилируются.
 */
internal const val STUDENT_JAVA8_RULE =
    "СОВМЕСТИМОСТЬ С JAVA 8 (JDK 1.8) ОБЯЗАТЕЛЬНА: запрещены методы и синтаксис Java 9+ — " +
        "String.repeat, List.of, Set.of, Map.of, var, Files.readString, Files.writeString, " +
        "InputStream.readAllBytes, String.isBlank, String.strip, Optional.isEmpty, text blocks, " +
        "switch-выражения, records и sealed-классы. Разрешены только классический синтаксис и " +
        "стандартная библиотека Java 8: for, while, StringBuilder, Arrays.asList, Collections, " +
        "Scanner, Math, String.format."

/**
 * Типовой шаблон методичек преподавателя (практики 2–8), чтобы при чтении нового .docx
 * быстро отделить теорию от задания и правильно собрать структуру проекта.
 */
internal const val TEACHER_TASK_PATTERN =
    "Шаблон методичек преподавателя: в начале идёт название «Практическая работа N <тема>» и теория с " +
        "примерами кода (if/switch/for/while) — теорию НЕ решай, это не задание. Затем раздел «Задание» " +
        "с «Группа А», «Группа Б» или нумерованными «Задание 1.2 …». У каждого пункта обычно есть блоки " +
        "«Входные данные», «Выходные данные», «Условия и ограничения», «Математическая модель» и " +
        "«Блок-схема»: реализуй математическую модель буквально, а выводи ровно то, что указано в " +
        "«Выходные данные». В одной работе 5–15 отдельных задач, сгруппированных в «Группа А» (лёгкий, " +
        "базовый уровень) и «Группа Б» (тяжёлый, повышенный уровень); вариантов по номерам в этих " +
        "методичках нет. Выбор задач: если пользователь назвал группу или сложность («сделай Группу А», " +
        "«лёгкий уровень», «сделай Группу Б», «тяжёлый уровень») — решай все задачи только из этой " +
        "группы; если не уточнил — по умолчанию решай «Группу А» (лёгкий уровень); если попросили «всю " +
        "работу» — решай обе группы. Ввод: «вводится с клавиатуры» — Scanner, «случайные " +
        "числа»/«Random» — Random, иногда оба. Структура классов в NetBeans: КАЖДУЮ задачу (А1, А2, Б1 …) " +
        "оформляй отдельным .java классом со своим public static void main в том же пакете " +
        "src/<pkg_path>/, чтобы любую задачу можно было запустить в NetBeans через Shift+F6 «Выполнить " +
        "файл»; файлы создавай через write_file, имена классов отражают группу и номер (A1, A2, B1 …), " +
        "и КАЖДЫЙ файл начинается со строки package <pkg>; (первая строка, до import). " +
        "Консольный ввод-вывод с приглашениями «Введите …: » и подписями " +
        "System.out.println(\"Подпись: \" + значение). Жёсткий запрет на лишний вывод: ЗАПРЕЩЕНО " +
        "печатать сгенерированный массив (Random) или промежуточные значения, если в задании прямо не " +
        "сказано вывести исходный массив; выводи ТОЛЬКО те итоговые значения, которые перечислены в " +
        "задании / блоке «Выходные данные»."

/**
 * Режим «На защиту»: после решения учебной работы студент должен уметь
 * объяснить преподавателю, что делает каждая переменная и конструкция.
 */
internal const val DEFENSE_SHEET_RULE =
    "РЕЖИМ «НА ЗАЩИТУ» (только для практических/лабораторных по Java/NetBeans): после создания " +
        ".java файлов проекта ВСЕГДА добавляй в финальный ответ компактный блок " +
        "«🎓 На защиту (кратко)» — по 2–3 простых предложения на каждую решённую задачу " +
        "простым студенческим языком: что делает каждая переменная (mas, summa, kol, proizv и т.п.), " +
        "как работает условие if/else или цикл for/while (что меняется на каждой итерации), " +
        "и как ответить преподавателю, если он спросит «как это работает». Без лишней теории, " +
        "без markdown-таблиц, коротко и по делу."

/**
 * Реальные инструменты разработки: песочница проекта + внешние папки пользователя
 * (при разрешении) + безопасный shell + Git + интернет и запуск приложений телефона.
 * Любой путь канонизируется и проходит через SandboxGuard, системные разделы
 * Android закрыты на уровне кода.
 */
class ToolExecutor(
    projectRoot: File,
    private val externalRoots: List<File> = emptyList(),
    private val git: GitManager? = null,
    private val storageMounts: List<StorageMount> = emptyList(),
    private val appContext: Context? = null,
    /** Голосовой чат: один быстрый поисковый проход и короткие ответы страниц. */
    private val voiceMode: Boolean = false
) {

    private val root: File = projectRoot.canonicalFile.also { it.mkdirs() }

    private fun allowedRoots(): List<File> = listOf(root) + externalRoots

    private fun inside(file: File, dir: File): Boolean =
        file == dir || file.path.startsWith(dir.path + File.separator)

    private fun resolve(path: String): File {
        val trimmed = path.trim().ifBlank { "." }
        val candidate = if (trimmed.startsWith("/") || Regex("""^[A-Za-z]:[\\/]""").containsMatchIn(trimmed)) {
            File(trimmed)
        } else {
            File(root, trimmed)
        }
        val canonical = candidate.canonicalFile
        if (inside(canonical, root)) return canonical
        // Вне проекта: внешние папки пользователя, USB OTG-флешки и /storage/emulated/0.
        SandboxGuard.checkPath(canonical.path, allowedRoots())
        return canonical
    }

    private fun isOutsideProject(path: String): Boolean {
        if (path.isBlank()) return false
        val candidate = if (path.startsWith("/")) File(path) else File(root, path)
        val canonical = runCatching { candidate.canonicalFile }.getOrNull() ?: return false
        return !inside(canonical, root)
    }

    // ---------------- Исполнение ----------------

    fun execute(name: String, argumentsJson: String): String = try {
        val args = runCatching { JSONObject(argumentsJson.ifBlank { "{}" }) }.getOrDefault(JSONObject())
        when (name) {
            "write_file" -> writeFile(args.getString("path"), args.optString("content", ""))
            "read_file" -> readFile(args.getString("path"))
            "edit_file" -> editFile(
                args.getString("path"),
                args.getString("old_string"),
                args.optString("new_string", "")
            )
            "list_files" -> listFiles(args.optString("path", "."))
            "list_storages" -> listStorages()
            "create_netbeans_project" -> createNetbeansProject(
                args.getString("base_dir"),
                args.getString("project_name"),
                args.optString("package_name").takeIf { it.isNotBlank() },
                args.optString("main_class").takeIf { it.isNotBlank() },
                args.getString("java_code")
            )
            "search_text" -> searchText(
                args.getString("query"),
                args.optString("path", "."),
                args.optInt("max_results", 120)
            )
            "delete_file" -> deleteFile(args.getString("path"))
            "run_shell" -> runShell(
                args.getString("command"),
                args.optInt("timeout_sec", 20)
            )
            "run_termux" -> runTermux(
                args.getString("command"),
                args.optInt("timeout_sec", 60)
            )
            "web_search" -> webSearch(args.getString("query"))
            "fetch_url" -> fetchUrl(args.getString("url"))
            "launch_app" -> launchApp(
                args.getString("app_name"),
                args.optString("query").takeIf { it.isNotBlank() },
                args.optString("uri").takeIf { it.isNotBlank() }
            )
            "git_clone" -> gitClone(args.optString("path", "/sdcard/Download/falke-sync"))
            "git_init" -> gitTool("git_init")
            "git_status" -> gitTool("git_status")
            "git_diff" -> gitTool("git_diff")
            "git_commit" -> gitTool("git_commit", args.optString("message", "Update from Falke Code"))
            "git_log" -> gitTool("git_log", limit = args.optInt("limit", 10))
            "git_push" -> gitTool("git_push")
            "git_pull" -> gitTool("git_pull")
            "git_restore" -> gitTool("git_restore")
            else -> "Неизвестный инструмент: $name"
        }
    } catch (e: SecurityException) {
        "Ошибка безопасности: ${e.message}"
    } catch (e: Exception) {
        "Ошибка инструмента $name: ${e.message ?: e.javaClass.simpleName}"
    }

    private fun writeFile(path: String, content: String): String {
        val trimmedPath = path.trim()
        if (trimmedPath.startsWith("content://")) {
            val context = appContext
                ?: return "Запись в SAF-документ недоступна: нет контекста приложения"
            val uri = Uri.parse(trimmedPath)
            val extension = officeExtension(uri, context.contentResolver)
                ?: return "Через SAF можно записать только Office-документ (.docx/.xlsx/.pptx): $path"
            return if (OfficeDocumentWriter.write(context.contentResolver, uri, extension, content)) {
                "Записан Office-документ ($extension) через SAF: $path"
            } else {
                "Не удалось открыть SAF-документ на запись: $path"
            }
        }
        val file = resolve(path)
        if (file == root) return "Нельзя записать файл поверх корня проекта"
        if (file.isDirectory) return "Это папка, а не файл: $path"
        file.parentFile?.mkdirs()
        if (OfficeDocumentWriter.isOfficePath(file.name)) {
            OfficeDocumentWriter.write(file, content)
            return "Записан Office-документ ${display(file)} (${file.length()} байт)"
        }
        val text = if (file.extension.equals("java", ignoreCase = true)) {
            prepareStudentJavaFile(file, content)
        } else {
            content
        }
        file.writeText(text)
        return "Записан ${display(file)} (${text.length} символов)"
    }

    /** Расширение Office-документа для SAF-URI: из имени файла или из MIME-типа. */
    private fun officeExtension(uri: Uri, resolver: ContentResolver): String? {
        val fromName = uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase(Locale.ROOT)
        if (fromName != null && OfficeDocumentWriter.isOffice(fromName)) return fromName
        return when (resolver.getType(uri)?.lowercase(Locale.ROOT)) {
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> "docx"
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" -> "xlsx"
            "application/vnd.openxmlformats-officedocument.presentationml.presentation" -> "pptx"
            else -> null
        }
    }

    /**
     * Для .java внутри учебного NetBeans-проекта (рядом с src лежит nbproject):
     * гарантирует строку package <pkg>; и прогоняет код через нормализацию стиля.
     * Обычные проекты не трогает.
     */
    private fun prepareStudentJavaFile(file: File, content: String): String {
        val srcDir = generateSequence(file.parentFile) { it.parentFile }
            .firstOrNull { it.name == "src" } ?: return content
        val projectDir = srcDir.parentFile ?: return content
        if (!File(projectDir, "nbproject").isDirectory) return content
        val parent = file.parentFile ?: return content
        val pkg = parent.toRelativeString(srcDir)
            .replace('\\', '/')
            .trim('/')
            .replace('/', '.')
        if (pkg.isEmpty() || !pkg.split('.').all { it.matches(Regex("""[A-Za-z_][A-Za-z0-9_]*""")) }) {
            return content
        }
        var code = content.replace("\r\n", "\n")
        val packageLine = Regex("""(?m)^\s*package\s+[\w.]+\s*;""")
        if (!packageLine.containsMatchIn(code)) {
            code = "package $pkg;\n\n$code"
        }
        return normalizeStudentCode(code)
    }

    private fun readFile(path: String): String {
        val file = resolve(path)
        if (!file.isFile) return "Файл не найден: $path"
        when (file.extension.lowercase(Locale.ROOT)) {
            "docx" -> return readDocx(file)
            "doc", "xls" -> return readLegacyOffice(file)
        }
        val text = file.readText()
        return if (text.length > 60_000) text.take(60_000) + "\n… (обрезано)" else text
    }

    /**
     * Чтение Word .docx без внешних библиотек: .docx это zip, текст задания
     * лежит в word/document.xml. Параграфы разбиваются по </w:p>, теги
     * вырезаются, XML-сущности декодируются.
     */
    private fun readDocx(file: File): String {
        val xml = runCatching {
            ZipInputStream(file.inputStream().buffered()).use { zip ->
                var entry = zip.nextEntry
                var document: String? = null
                while (entry != null) {
                    if (entry.name == "word/document.xml") {
                        document = zip.readBytes().toString(Charsets.UTF_8)
                        break
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
                document
            }
        }.getOrNull() ?: return "Не удалось прочитать .docx: файл повреждён или это не Word-документ"
        val text = docxXmlToText(xml)
        if (text.isBlank()) return "Документ пуст: ${file.name}"
        return if (text.length > 60_000) text.take(60_000) + "\n… (обрезано)" else text
    }

    private fun docxXmlToText(xml: String): String {
        var s = xml.replace("\r\n", "\n").replace('\r', '\n')
        s = s.replace(Regex("<w:tab[^>]*/>"), "\t")
        s = s.replace(Regex("<w:br[^>]*/>"), "\n")
        s = s.replace("</w:p>", "\n")
        s = s.replace(Regex("(?s)<[^>]+>"), "")
        s = decodeHtmlEntities(s)
        return s.replace(Regex("[ \\t]+\\n"), "\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    /**
     * Старые бинарные Office 97-2003 (.doc/.xls) читаются нативно через
     * LegacyOfficeReader: OLE2-контейнер, поток WordDocument или Workbook
     * и BIFF8-записи Excel. Внешние утилиты и Apache POI не нужны.
     */
    private fun readLegacyOffice(file: File): String {
        val text = LegacyOfficeReader.read(file)
        if (text.isBlank()) {
            return "Не удалось извлечь текст из ${file.name}: файл повреждён или не содержит " +
                "читаемого текста. Пересохраните документ как .docx/.xlsx или .txt и повторите."
        }
        return text
    }

    private fun editFile(path: String, oldString: String, newString: String): String {
        if (oldString.isEmpty()) return "old_string не может быть пустым"
        val file = resolve(path)
        if (!file.isFile) return "Файл не найден: $path"
        val text = file.readText()
        val index = text.indexOf(oldString)
        if (index < 0) return "Фрагмент не найден в $path. Файл не изменён."
        if (text.indexOf(oldString, index + 1) >= 0) {
            return "Фрагмент встречается несколько раз в $path. Уточните old_string. Файл не изменён."
        }
        file.writeText(text.replaceRange(index, index + oldString.length, newString))
        return "Отредактирован ${display(file)}"
    }

    private fun deleteFile(path: String): String {
        val file = resolve(path)
        if (file == root) return "Нельзя удалить корень проекта"
        if (!file.exists()) return "Файл не найден: $path"
        if (file.isDirectory && !file.listFiles().isNullOrEmpty()) {
            return "Папка не пуста: $path. Удаляйте файлы по одному."
        }
        val ok = file.delete()
        return if (ok) "Удалён ${display(file)}" else "Не удалось удалить $path"
    }

    private fun listFiles(path: String): String {
        val dir = resolve(path)
        if (!dir.isDirectory) return "Папка не найдена: $path"
        val files = dir.walkTopDown()
            .onEnter { it.name != ".git" }
            .filter { it.isFile }
            .take(400)
            .map { display(it) }
            .toList()
        return if (files.isEmpty()) "Папка пуста" else files.joinToString("\n")
    }

    private fun listStorages(): String {
        val mounts = storageMounts
        if (mounts.isEmpty()) return "Накопители не найдены: /storage пуст или недоступен"
        val lines = mounts.map { mount ->
            "${mount.path}  ·  ${mount.label}  ·  свободно " +
                "${ExternalStorage.formatSize(mount.freeBytes)} из ${ExternalStorage.formatSize(mount.totalBytes)}"
        }
        val allowed = externalRoots.joinToString(", ") { it.absolutePath }
        return lines.joinToString("\n") +
            (if (allowed.isNotBlank()) "\n\nРазрешённые внешние папки: $allowed" else "") +
            "\n\nИспользуйте абсолютные пути, например read_file(\"/storage/<UUID>/Задание.pdf\")."
    }

    // ---------------- Учебные проекты NetBeans ----------------

    /**
     * Приводит учебный код к плотному стилю практик: без пустой строки сразу после `{` класса,
     * без двойных пустых строк и хвостовых пробелов.
     */
    private fun normalizeStudentCode(text: String): String {
        val out = ArrayList<String>()
        var afterClassBrace = false
        val classBrace = Regex("""^\s*(?:public\s+)?(?:final\s+|abstract\s+)?class\s+\w+.*\{\s*$""")
        for (raw in text.split("\n")) {
            val line = raw.trimEnd()
            if (afterClassBrace && line.isBlank()) {
                afterClassBrace = false
                continue
            }
            afterClassBrace = classBrace.containsMatchIn(line)
            if (line.isBlank() && out.isNotEmpty() && out.last().isBlank()) continue
            out.add(line)
        }
        return out.joinToString("\n").trimEnd()
    }

    /**
     * Создаёт отдельную папку полноценного проекта Apache NetBeans (Java 8 / Ant):
     * build.xml, manifest.mf, src/<pkg>/<Class>.java, nbproject и минимальный
     * рабочий build-impl.xml, чтобы преподаватель открыл папку в NetBeans и нажал F6.
     * Структура повторяет реальный учебный проект NetBeans 8.2.
     */
    private fun createNetbeansProject(
        baseDirPath: String,
        rawName: String,
        packageName: String?,
        mainClass: String?,
        javaCode: String
    ): String {
        val projectName = rawName.trim()
        if (projectName.isEmpty() || projectName.contains('/') || projectName.contains('\\') ||
            projectName.contains("..")
        ) {
            return "Некорректное имя проекта: «$rawName». Используйте буквы, цифры, пробел, _ или -."
        }
        val baseDir = resolve(baseDirPath)
        if (baseDir.exists() && !baseDir.isDirectory) return "base_dir не папка: $baseDirPath"
        baseDir.mkdirs()
        val projectDir = File(baseDir, projectName)
        if (projectDir.exists() && projectDir.listFiles()?.isNotEmpty() == true) {
            return "Папка уже существует и не пуста: ${display(projectDir)}. Выберите другое имя проекта."
        }

        val publicClass = Regex("""public\s+(?:final\s+|abstract\s+)?class\s+(\w+)""")
            .find(javaCode)?.groupValues?.get(1)
        val classSimple = publicClass
            ?: mainClass?.substringAfterLast('.')?.takeIf { it.matches(Regex("""\w+""")) }
            ?: "Main"
        val codePackage = Regex("""(?m)^\s*package\s+([\w.]+)\s*;""")
            .find(javaCode)?.groupValues?.get(1)
        val pkg = (packageName
            ?: codePackage
            ?: mainClass?.substringBeforeLast('.', "")?.takeIf { it.isNotBlank() }
            ?: projectName.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9_]"), ""))
            .trim().trim('.')
        if (pkg.isEmpty() || !pkg.split('.').all { it.matches(Regex("""[A-Za-z_][A-Za-z0-9_]*""")) }) {
            return "Некорректное имя пакета: «$pkg»"
        }
        val pkgPath = pkg.replace('.', '/')
        val mainClassFqn = "$pkg.$classSimple"

        var code = javaCode.replace("\r\n", "\n")
        val packageLine = Regex("""(?m)^\s*package\s+[\w.]+\s*;""")
        code = if (packageLine.containsMatchIn(code)) {
            packageLine.replaceFirst(code, "package $pkg;")
        } else {
            "package $pkg;\n\n$code"
        }
        code = normalizeStudentCode(code)
        if (!code.endsWith("\n")) code += "\n"

        fun ant(text: String) = text.replace("@D@", "$")

        val buildXml = """
            |<?xml version="1.0" encoding="UTF-8"?>
            |<!-- Учебный проект NetBeans (Java 8 / Ant), сгенерирован Falke Code. -->
            |<project name="$projectName" default="default" basedir=".">
            |    <description>Builds, tests, and runs the project $projectName.</description>
            |    <import file="nbproject/build-impl.xml"/>
            |</project>
        """.trimMargin() + "\n"

        val manifestMf = "Manifest-Version: 1.0\nX-COMMENT: Main-Class will be added automatically by build\n\n"

        val projectXml = """
            |<?xml version="1.0" encoding="UTF-8"?>
            |<project xmlns="http://www.netbeans.org/ns/project/1">
            |    <type>org.netbeans.modules.java.j2seproject</type>
            |    <configuration>
            |        <data xmlns="http://www.netbeans.org/ns/j2se-project/3">
            |            <name>$projectName</name>
            |            <source-roots>
            |                <root id="src.dir"/>
            |            </source-roots>
            |            <test-roots>
            |                <root id="test.src.dir"/>
            |            </test-roots>
            |        </data>
            |    </configuration>
            |</project>
        """.trimMargin() + "\n"

        val projectProperties = ant(
            """
            |annotation.processing.enabled=true
            |annotation.processing.enabled.in.editor=false
            |annotation.processing.processor.options=
            |annotation.processing.processors.list=
            |annotation.processing.run.all.processors=true
            |annotation.processing.source.output=@D@{build.generated.sources.dir}/ap-source-output
            |build.classes.dir=@D@{build.dir}/classes
            |build.classes.excludes=**/*.java,**/*.form
            |# This directory is removed when the project is cleaned:
            |build.dir=build
            |build.generated.dir=@D@{build.dir}/generated
            |build.generated.sources.dir=@D@{build.dir}/generated-sources
            |# Only compile against the classpath explicitly listed here:
            |build.sysclasspath=ignore
            |build.test.classes.dir=@D@{build.dir}/test/classes
            |build.test.results.dir=@D@{build.dir}/test/results
            |debug.classpath=@D@{run.classpath}
            |debug.test.classpath=@D@{run.test.classpath}
            |dist.archive.excludes=
            |# This directory is removed when the project is cleaned:
            |dist.dir=dist
            |dist.jar=@D@{dist.dir}/$projectName.jar
            |dist.javadoc.dir=@D@{dist.dir}/javadoc
            |excludes=
            |includes=**
            |jar.compress=false
            |javac.classpath=
            |# Space-separated list of extra javac options
            |javac.compilerargs=
            |javac.deprecation=false
            |javac.external.vm=true
            |javac.processorpath=@D@{javac.classpath}
            |javac.source=1.8
            |javac.target=1.8
            |javac.test.classpath=@D@{javac.classpath}:@D@{build.classes.dir}
            |javac.test.processorpath=@D@{javac.test.classpath}
            |javadoc.additionalparam=
            |javadoc.author=false
            |javadoc.encoding=@D@{source.encoding}
            |javadoc.noindex=false
            |javadoc.nonavbar=false
            |javadoc.notree=false
            |javadoc.private=false
            |javadoc.splitindex=true
            |javadoc.use=true
            |javadoc.version=false
            |javadoc.windowtitle=
            |main.class=$mainClassFqn
            |manifest.file=manifest.mf
            |meta.inf.dir=@D@{src.dir}/META-INF
            |mkdist.disabled=true
            |platform.active=default_platform
            |run.classpath=@D@{javac.classpath}:@D@{build.classes.dir}
            |# Space-separated list of JVM arguments used when running the project.
            |run.jvmargs=
            |run.test.classpath=@D@{javac.test.classpath}:@D@{build.test.classes.dir}
            |source.encoding=UTF-8
            |src.dir=src
            |test.src.dir=test
        """.trimMargin()
        ) + "\n"

        val buildImpl = ant(
            """
            |<?xml version="1.0" encoding="UTF-8"?>
            |<!-- Минимальный рабочий Ant-скрипт проекта NetBeans (Java 8).
            |     NetBeans вызывает отсюда цели run (F6), jar (сборка) и clean. -->
            |<project name="$projectName-impl" basedir=".." default="default">
            |    <property file="nbproject/private/private.properties"/>
            |    <property file="nbproject/project.properties"/>
            |
            |    <target name="-init">
            |        <mkdir dir="@D@{build.classes.dir}"/>
            |        <mkdir dir="@D@{dist.dir}"/>
            |    </target>
            |
            |    <target name="compile" depends="-init">
            |        <javac srcdir="@D@{src.dir}" destdir="@D@{build.classes.dir}"
            |               source="@D@{javac.source}" target="@D@{javac.target}"
            |               encoding="@D@{source.encoding}" includeantruntime="false"
            |               debug="true" deprecation="@D@{javac.deprecation}">
            |            <classpath>
            |                <pathelement location="@D@{build.classes.dir}"/>
            |            </classpath>
            |        </javac>
            |        <copy todir="@D@{build.classes.dir}">
            |            <fileset dir="@D@{src.dir}" excludes="**/*.java"/>
            |        </copy>
            |    </target>
            |
            |    <target name="jar" depends="compile">
            |        <jar destfile="@D@{dist.jar}" basedir="@D@{build.classes.dir}" manifest="@D@{manifest.file}">
            |            <manifest>
            |                <attribute name="Main-Class" value="@D@{main.class}"/>
            |            </manifest>
            |        </jar>
            |    </target>
            |
            |    <target name="run" depends="jar">
            |        <java classname="@D@{main.class}" fork="true" failonerror="true">
            |            <classpath>
            |                <pathelement location="@D@{build.classes.dir}"/>
            |            </classpath>
            |        </java>
            |    </target>
            |
            |    <target name="clean">
            |        <delete dir="@D@{build.dir}"/>
            |        <delete dir="@D@{dist.dir}"/>
            |    </target>
            |
            |    <target name="default" depends="jar"/>
            |</project>
        """.trimMargin()
        ) + "\n"

        val privateProperties = "compile.on.save=true\n"

        fun crc32(text: String): String {
            val crc = CRC32()
            crc.update(text.toByteArray(Charsets.UTF_8))
            return "%08x".format(crc.value)
        }
        val genfilesProperties = buildString {
            appendLine("build.xml.data.CRC32=${crc32(buildXml)}")
            appendLine("build.xml.script.CRC32=${crc32(buildXml)}")
            appendLine("build.xml.stylesheet.CRC32=8064a381@1.80.1.48")
            appendLine("# This file is used by a NetBeans-based IDE to track changes in generated files such as build-impl.xml.")
            appendLine("# Do not edit this file. You may delete it but then the IDE will never regenerate such files for you.")
            appendLine("nbproject/build-impl.xml.data.CRC32=${crc32(buildImpl)}")
            appendLine("nbproject/build-impl.xml.script.CRC32=${crc32(buildImpl)}")
            appendLine("nbproject/build-impl.xml.stylesheet.CRC32=830a3534@1.80.1.48")
        }

        val written = mutableListOf<String>()
        fun write(relative: String, content: String) {
            val target = File(projectDir, relative)
            target.parentFile?.mkdirs()
            target.writeText(content)
            written += relative.replace('\\', '/')
        }
        write("build.xml", buildXml)
        write("manifest.mf", manifestMf)
        write("src/$pkgPath/$classSimple.java", code)
        write("nbproject/project.xml", projectXml)
        write("nbproject/project.properties", projectProperties)
        write("nbproject/genfiles.properties", genfilesProperties)
        write("nbproject/private/private.properties", privateProperties)
        write("nbproject/build-impl.xml", buildImpl)

        val hasMain = Regex("""static\s+void\s+main\s*\(""").containsMatchIn(javaCode)
        return buildString {
            appendLine("Создан проект NetBeans «$projectName»: ${display(projectDir)}")
            appendLine("Главный класс: $mainClassFqn")
            appendLine("Файлы (${written.size}):")
            written.forEach { appendLine("  • $it") }
            if (!hasMain) append("Внимание: в коде нет main(String[] args), запуск по F6 не сработает.")
        }.trimEnd()
    }

    private fun searchText(query: String, path: String, maxResults: Int): String {
        if (query.isBlank()) return "Пустой поисковый запрос"
        val dir = resolve(path)
        if (!dir.exists()) return "Путь не найден: $path"
        val limit = maxResults.coerceIn(1, 400)
        val matches = mutableListOf<String>()
        val files = if (dir.isFile) sequenceOf(dir) else dir.walkTopDown()
            .onEnter { it.name != ".git" }
            .filter { it.isFile && it.length() < 2_000_000 }
        for (file in files) {
            if (matches.size >= limit) break
            val lines = runCatching { file.readLines() }.getOrNull() ?: continue
            lines.forEachIndexed { index, line ->
                if (matches.size < limit && line.contains(query, ignoreCase = true)) {
                    matches += "${display(file)}:${index + 1}: ${line.trim().take(240)}"
                }
            }
        }
        return if (matches.isEmpty()) "Совпадений не найдено: $query"
        else "Найдено совпадений: ${matches.size}\n" + matches.joinToString("\n")
    }

    private fun runShell(command: String, timeoutSec: Int): String {
        val guardError = SandboxGuard.validateCommand(command, allowedRoots())
        if (guardError != null) throw SecurityException(guardError)
        val timeout = timeoutSec.coerceIn(1, 120)
        val process = ProcessBuilder("/system/bin/sh", "-c", command)
            .directory(root)
            .redirectErrorStream(true)
            .start()
        val output = StringBuilder()
        val reader = thread(start = true, isDaemon = true) {
            runCatching {
                process.inputStream.bufferedReader().use { input ->
                    val buffer = CharArray(4096)
                    while (output.length < MAX_SHELL_OUTPUT) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.append(buffer, 0, read)
                    }
                }
            }
        }
        val finished = process.waitFor(timeout.toLong(), TimeUnit.SECONDS)
        if (!finished) {
            process.destroyForcibly()
            reader.join(1500)
            return "Таймаут $timeout с. Команда остановлена.\n${output.toString().take(4_000)}"
        }
        reader.join(2_000)
        val exit = runCatching { process.exitValue() }.getOrDefault(-1)
        val text = output.toString().trim().ifEmpty { "(нет вывода)" }
        return "\$ $command\n$text\n[код выхода $exit]"
    }

    /**
     * Запуск кода и тестов прямо на Android через Termux RUN_COMMAND:
     * javac, python, ./gradlew test, node. Проект синхронизируется в
     * /storage/emulated/0/Download/FalkeCode/<проект>, результат возвращается в чат.
     */
    private fun runTermux(command: String, timeoutSec: Int): String {
        val context = appContext
            ?: return "Termux недоступен: нет контекста Android"
        return TermuxRunner.runCaptured(
            context = context,
            command = command,
            projectDir = root,
            projectName = root.name,
            timeoutMs = timeoutSec.coerceIn(5, 300) * 1000L
        )
    }

    private fun gitClone(path: String): String {
        val manager = git ?: return "Git недоступен в этом проекте"
        val target = resolve(path.ifBlank { "/sdcard/Download/falke-sync" })
        return runCatching { manager.cloneTo(target) }.getOrElse { error ->
            val reason = error.message?.lineSequence()?.firstOrNull()?.takeIf { it.isNotBlank() }
                ?: error.javaClass.simpleName
            "Git clone не выполнен: $reason"
        }
    }

    private fun gitTool(name: String, message: String = "", limit: Int = 10): String {
        val manager = git ?: return "Git недоступен в этом проекте"
        // Пустой репозиторий, отключённая OTG-флешка или rejected push дают JGit-исключение:
        // агент должен получить текст ошибки, а не оборванный стрим.
        return runCatching {
            when (name) {
                "git_init" -> manager.init()
                "git_status" -> manager.status()
                "git_diff" -> manager.diff()
                "git_commit" -> manager.commit(message)
                "git_log" -> manager.log(limit)
                "git_push" -> manager.push()
                "git_pull" -> manager.pull()
                "git_restore" -> manager.restore()
                else -> "Неизвестная git-команда: $name"
            }
        }.getOrElse { error ->
            val reason = error.message?.lineSequence()?.firstOrNull()?.takeIf { it.isNotBlank() }
                ?: error.javaClass.simpleName
            "Git $name не выполнен: $reason"
        }
    }

    // ---------------- Интернет и приложения ----------------

    private fun httpGet(url: String): String? = runCatching {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", BROWSER_UA)
            .header("Accept-Language", "ru-RU,ru;q=0.9,en;q=0.8")
            .build()
        httpClient.newCall(request).execute().use { response ->
            // Первый сетевой ответ уточняет дату по HTTP-заголовку Date, если часы устройства сбиты.
            CurrentDateContext.observeHttpDate(response.header("Date"))
            if (!response.isSuccessful) return@use null
            val reader = response.body?.charStream() ?: return@use null
            // Читаем с ограничением: длинная страница не должна целиком оседать в памяти.
            val out = StringBuilder()
            val chunk = CharArray(8192)
            while (out.length < MAX_HTTP_CHARS) {
                val read = reader.read(chunk, 0, minOf(chunk.size, MAX_HTTP_CHARS - out.length))
                if (read < 0) break
                out.append(chunk, 0, read)
            }
            out.toString()
        }
    }.getOrNull()

    private fun webSearch(query: String): String {
        if (query.isBlank()) return "Пустой поисковый запрос"
        // Перед любым поиском сверяем актуальную дату/год и автоматически подставляем год
        // в запросы о свежих версиях SDK, моделей, новостей и документации.
        val dateBefore = CurrentDateContext.current()
        val queryFirst = CurrentDateContext.applyToQuery(query, dateBefore)
        var html = httpGet(searchUrl(queryFirst))
            ?: return "Поиск недоступен: проверьте подключение к интернету"
        // Первый ответ уже мог уточнить дату по заголовку Date — если год изменился,
        // повторяем запрос с актуальным годом, чтобы не опираться на прошлые годы.
        val dateAfter = CurrentDateContext.current()
        val effectiveQuery = CurrentDateContext.applyToQuery(query, dateAfter)
        if (effectiveQuery != queryFirst) {
            val retried = httpGet(searchUrl(effectiveQuery))
            if (retried != null) html = retried
        }
        // Один проход DuckDuckGo без обхода сайтов; в голосовом режиме top-3, чтобы ответ был быстрым.
        val hits = parseDuckDuckGo(html).take(if (voiceMode) 3 else 5)
        if (hits.isEmpty()) return "По запросу «$effectiveQuery» ничего не найдено"
        return buildString {
            append(
                "Результаты поиска «$effectiveQuery» " +
                    "(актуальная дата: ${dateAfter.iso}, год ${dateAfter.year}, источник: ${dateAfter.source}):\n"
            )
            hits.forEachIndexed { index, hit ->
                append("\n${index + 1}. ${hit.title}\n   ${hit.link}\n")
                if (hit.snippet.isNotBlank()) append("   ${hit.snippet}\n")
            }
        }.trim()
    }

    private fun searchUrl(query: String): String =
        "https://html.duckduckgo.com/html/?q=" + URLEncoder.encode(query, "UTF-8")

    private data class SearchHit(val title: String, val link: String, val snippet: String)

    private fun parseDuckDuckGo(html: String): List<SearchHit> {
        val linkRegex = Regex(
            """<a[^>]*class="result__a"[^>]*href="([^"]+)"[^>]*>(.*?)</a>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        val snippets = Regex(
            """<a[^>]*class="result__snippet"[^>]*>(.*?)</a>""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        ).findAll(html).map { htmlToText(it.groupValues[1]) }.toList()
        return linkRegex.findAll(html).mapIndexedNotNull { index, match ->
            val link = decodeDdgLink(match.groupValues[1])
            val title = htmlToText(match.groupValues[2])
            if (title.isBlank() || !link.startsWith("http")) {
                null
            } else {
                SearchHit(title, link, snippets.getOrElse(index) { "" })
            }
        }.toList()
    }

    private fun decodeDdgLink(raw: String): String {
        val href = raw.replace("&amp;", "&")
        val target = Regex("[?&]uddg=([^&]+)").find(href)?.groupValues?.get(1)
        return if (target != null) {
            runCatching { URLDecoder.decode(target, "UTF-8") }.getOrDefault(href)
        } else {
            href
        }
    }

    private fun fetchUrl(url: String): String {
        val target = url.trim().let {
            if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it"
        }
        if (target.length <= 8) return "Укажите URL страницы"
        val html = httpGet(target)
            ?: return "Не удалось загрузить $target (нет сети или страница недоступна)"
        val text = htmlToText(html).take(if (voiceMode) 2500 else 6000)
        return if (text.isBlank()) {
            "На странице нет читаемого текста: $target"
        } else {
            "Текст страницы $target:\n\n$text"
        }
    }

    /** Очистка HTML: скрипты, стили и теги убираются, сущности декодируются. */
    private fun htmlToText(html: String): String {
        var s = html.replace(
            Regex("(?is)<(script|style|noscript|svg|head|template)[^>]*>.*?</\\1>"),
            " "
        )
        s = s.replace(Regex("(?i)<br\\s*/?>|</p>|</div>|</li>|</tr>|</h[1-6]>"), "\n")
        s = s.replace(Regex("(?s)<[^>]+>"), " ")
        s = decodeHtmlEntities(s).replace('\u00A0', ' ')
        return s
            .replace(Regex("[ \\t\\r\\f\\u000B]+"), " ")
            .replace(Regex(" ?\\n ?"), "\n")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()
    }

    private fun decodeHtmlEntities(text: String): String {
        val named = mapOf(
            "amp" to "&", "lt" to "<", "gt" to ">", "quot" to "\"", "apos" to "'", "nbsp" to " ",
            "ndash" to "–", "mdash" to "—", "laquo" to "«", "raquo" to "»", "hellip" to "…",
            "middot" to "·", "rsquo" to "’", "lsquo" to "‘", "ldquo" to "“", "rdquo" to "”"
        )
        return Regex("&(#x?[0-9a-fA-F]+|[a-zA-Z]+);").replace(text) { match ->
            val entity = match.groupValues[1]
            if (entity.startsWith("#")) {
                val code = if (entity.startsWith("#x", ignoreCase = true)) {
                    entity.drop(2).toIntOrNull(16)
                } else {
                    entity.drop(1).toIntOrNull()
                }
                code?.takeIf { it in 1..0x10FFFF }
                    ?.let { String(Character.toChars(it)) }
                    ?: match.value
            } else {
                named[entity.lowercase(Locale.ROOT)] ?: match.value
            }
        }
    }

    /**
     * Открытие приложения, раздела или контента: [query] ищет трек/видео/канал/адрес
     * внутри приложения, [uri] открывает готовый диплинк (tg://, https://, tel:, mailto:).
     */
    private fun launchApp(appName: String, query: String?, uri: String?): String {
        val context = appContext ?: return "Запуск приложений недоступен: нет контекста Android"
        val pm = context.packageManager
        val installed = runCatching { pm.getInstalledApplications(0) }.getOrDefault(emptyList())
        val match = resolveInstalledApp(pm, installed, appName)
        val pkg = match?.packageName
        val label = match?.let { pm.getApplicationLabel(it).toString() } ?: appName

        // Прямой диплинк/URL: привязываем к приложению только если оно реально умеет этот адрес.
        if (!uri.isNullOrBlank()) {
            val view = Intent(Intent.ACTION_VIEW, Uri.parse(uri.trim()))
            if (pkg != null && pm.resolveActivity(Intent(view).setPackage(pkg), 0) != null) {
                view.setPackage(pkg)
            }
            return if (startIntent(context, view)) {
                "Открыто по ссылке: $uri"
            } else {
                "Не удалось открыть ссылку $uri"
            }
        }

        // Умная маршрутизация: трек, видео, канал, маршрут, раздел настроек.
        if (!query.isNullOrBlank()) {
            routedQuery(context, pkg, query.trim())?.let { return it }
        }

        val target = match ?: return "Приложение «$appName» не найдено на телефоне"
        val intent = pm.getLaunchIntentForPackage(target.packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            ?: return "У «$label» нет экрана запуска (${target.packageName})"
        return runCatching {
            context.startActivity(intent)
            "Открыто: $label (${target.packageName})"
        }.getOrElse { "Не удалось запустить $label: ${it.message}" }
    }

    private fun resolveInstalledApp(
        pm: PackageManager,
        installed: List<ApplicationInfo>,
        appName: String
    ): ApplicationInfo? {
        val query = appName.trim().lowercase(Locale.ROOT)
        if (query.isBlank()) return null
        val aliasPackage = APP_ALIASES[query]
        return aliasPackage?.let { pkg -> installed.firstOrNull { it.packageName == pkg } }
            ?: installed.firstOrNull { it.packageName.equals(query, ignoreCase = true) }
            ?: installed.firstOrNull { it.packageName.lowercase(Locale.ROOT).contains(query) }
            ?: installed.firstOrNull {
                pm.getApplicationLabel(it).toString().lowercase(Locale.ROOT).contains(query)
            }
    }

    /** Контентные интенты популярных приложений; null означает обычный запуск. */
    private fun routedQuery(context: Context, pkg: String?, query: String): String? {
        if (query.isBlank()) return null
        return when {
            pkg == "org.telegram.messenger" || (pkg == null && query.startsWith("@")) ->
                openTelegramTarget(context, query)
            pkg == "com.google.android.youtube" -> openYouTubeSearch(context, query)
            pkg == "ru.yandex.music" || (pkg == null && looksLikeMusic(query)) ->
                playMusicSearch(context, query)
            pkg == "ru.yandex.yandexmaps" || pkg == "ru.yandex.yandexnavi" ||
                (pkg == null && looksLikeMapRequest(query)) -> openMapSearch(context, query)
            pkg == "com.android.settings" -> openSettingsSection(context, query)
            else -> null
        }
    }

    private fun looksLikeMusic(query: String): Boolean {
        val q = query.lowercase(Locale.ROOT)
        return listOf("трек", "песн", "музык").any { q.contains(it) } ||
            q.startsWith("включи") || q.startsWith("play ")
    }

    private fun looksLikeMapRequest(query: String): Boolean {
        val q = query.lowercase(Locale.ROOT)
        return listOf("маршрут", "карт", "адрес", "найди на карте", "пробк").any { q.contains(it) }
    }

    private fun openTelegramTarget(context: Context, query: String): String? {
        val domain = query
            .removePrefix("https://t.me/")
            .removePrefix("http://t.me/")
            .removePrefix("@")
            .trim()
            .substringBefore(' ')
        if (domain.isBlank()) return null
        val explicit = query.startsWith("@") || query.contains("t.me/")
        if (!explicit && !domain.matches(Regex("[A-Za-z0-9_]{3,}"))) return null
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("tg://resolve?domain=" + Uri.encode(domain)))
        return if (startIntent(context, intent)) "Telegram: открыт @$domain" else null
    }

    private fun openYouTubeSearch(context: Context, query: String): String? {
        val search = Intent(Intent.ACTION_SEARCH)
            .setPackage("com.google.android.youtube")
            .putExtra(SearchManager.QUERY, query)
        if (startIntent(context, search)) return "YouTube: ищу «$query»"
        val web = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(query))
        )
        return if (startIntent(context, web)) "YouTube (браузер): «$query»" else null
    }

    private fun playMusicSearch(context: Context, query: String): String? {
        val play = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH)
            .putExtra(SearchManager.QUERY, query)
            .setPackage("ru.yandex.music")
        if (startIntent(context, play)) return "Яндекс Музыка: включаю «$query»"
        val web = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://music.yandex.ru/search?text=" + Uri.encode(query))
        ).setPackage("ru.yandex.music")
        if (startIntent(context, web)) return "Яндекс Музыка: поиск «$query»"
        val browser = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://music.yandex.ru/search?text=" + Uri.encode(query))
        )
        return if (startIntent(context, browser)) "Музыка (браузер): «$query»" else null
    }

    private fun openMapSearch(context: Context, query: String): String? {
        val maps = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("yandexmaps://maps.yandex.ru/?text=" + Uri.encode(query))
        )
        if (startIntent(context, maps)) return "Яндекс Карты: «$query»"
        val geo = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + Uri.encode(query)))
        if (startIntent(context, geo)) return "Карты: «$query»"
        val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://yandex.ru/maps/?text=" + Uri.encode(query)))
        return if (startIntent(context, web)) "Карты (браузер): «$query»" else null
    }

    private fun openSettingsSection(context: Context, query: String): String? {
        val q = query.lowercase(Locale.ROOT)
        val action = when {
            listOf("вайфай", "wifi", "wi-fi", "сет").any { q.contains(it) } -> Settings.ACTION_WIFI_SETTINGS
            listOf("блютуз", "bluetooth", "блю").any { q.contains(it) } -> Settings.ACTION_BLUETOOTH_SETTINGS
            listOf("батар", "battery", "энерг").any { q.contains(it) } -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            listOf("прилож", "app").any { q.contains(it) } -> Settings.ACTION_APPLICATION_SETTINGS
            else -> null
        } ?: return null
        return if (startIntent(context, Intent(action))) "Открыты настройки: $action" else null
    }

    private fun startIntent(context: Context, intent: Intent): Boolean = runCatching {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        true
    }.getOrDefault(false)

    private fun display(file: File): String =
        if (inside(file, root)) file.relativeTo(root).path.replace(File.separatorChar, '/')
        else file.absolutePath

    // ---------------- Разрешения ----------------

    /**
     * Деструктивные команды (rm -rf, git reset --hard, git push --force и т.п.)
     * требуют подтверждения пользователя всегда, даже в режиме «Полный доступ».
     */
    fun isDestructive(name: String, argumentsJson: String): Boolean {
        if (name != "run_shell" && name != "run_termux") return false
        val command = runCatching {
            JSONObject(argumentsJson.ifBlank { "{}" }).optString("command")
        }.getOrDefault("")
        return DestructiveCommandGuard.isDestructive(command)
    }

    /** Действия, которые в режиме «Спрашивать» требуют подтверждения пользователя. */
    fun requiresApproval(name: String, argumentsJson: String): Boolean = when {
        isDestructive(name, argumentsJson) -> true
        name in setOf(
            "run_shell", "run_termux", "delete_file", "git_restore", "git_push", "git_pull",
            "git_clone", "launch_app"
        ) -> true
        name == "write_file" || name == "edit_file" -> runCatching {
            isOutsideProject(JSONObject(argumentsJson.ifBlank { "{}" }).optString("path"))
        }.getOrDefault(false)
        else -> false
    }

    fun approvalReason(name: String, argumentsJson: String): String {
        if (isDestructive(name, argumentsJson)) {
            val command = runCatching {
                JSONObject(argumentsJson.ifBlank { "{}" }).optString("command")
            }.getOrDefault("")
            val reasons = DestructiveCommandGuard.reasons(command)
            return "Деструктивная команда требует подтверждения: " + reasons.joinToString("; ")
        }
        return when (name) {
            "run_shell" -> "Выполнение команды в shell проекта"
            "run_termux" -> "Выполнение команды в Termux на телефоне"
            "delete_file" -> "Удаление файла"
            "git_restore" -> "Откат изменений Git"
            "git_push" -> "Отправка коммитов на удалённый сервер"
            "git_pull" -> "Загрузка изменений из удалённого репозитория"
            "git_clone" -> "Клонирование репозитория Git в папку"
            "launch_app" -> "Запуск приложения на телефоне"
            "write_file", "edit_file" -> "Запись за пределы песочницы проекта"
            else -> "Действие повышенного доступа"
        }
    }

    // ---------------- Схемы инструментов ----------------

    fun toolDefinitions(): JSONArray = JSONArray().apply {
        put(
            tool(
                "read_file", "Прочитать файл проекта, внешней папки или USB OTG-флешки (Word .docx/.doc и Excel .xls читаются как обычный текст)",
                JSONObject().apply { put("path", stringProperty("Путь относительно проекта или абсолютный путь в /storage/... (/storage/emulated/0, /storage/<UUID>)")) },
                listOf("path")
            )
        )
        put(
            tool(
                "write_file", "Создать или перезаписать файл (для .docx/.xlsx/.pptx собирается настоящий Office-документ: Markdown для Word, таблица и формулы для Excel, слайды для PowerPoint)",
                JSONObject().apply {
                    put("path", stringProperty("Путь файла (или content:// URI Office-документа через SAF)"))
                    put("content", stringProperty("Полное содержимое (для Office: текст, таблица или слайды)"))
                },
                listOf("path", "content")
            )
        )
        put(
            tool(
                "edit_file", "Заменить уникальный фрагмент в файле",
                JSONObject().apply {
                    put("path", stringProperty("Путь файла"))
                    put("old_string", stringProperty("Точный существующий фрагмент"))
                    put("new_string", stringProperty("Новый фрагмент"))
                },
                listOf("path", "old_string", "new_string")
            )
        )
        put(
            tool(
                "list_storages", "Показать подключённые накопители: USB OTG-флешку, SD-карту и внутреннюю память (/storage/...)",
                JSONObject(),
                emptyList()
            )
        )
        put(
            tool(
                "create_netbeans_project",
                "Создать готовый проект Apache NetBeans (Java 8 / Ant) для учебной практической или " +
                    "лабораторной работы: отдельная папка с build.xml, src/<пакет>/<Класс>.java, nbproject " +
                    "и рабочим build-impl.xml (открывается в NetBeans и запускается по F6). " +
                    "ЖЁСТКОЕ ПРАВИЛО: вызывай ТОЛЬКО когда пользователь прямо просит выполнить практическую " +
                    "или лабораторную работу по Java / NetBeans. НИКОГДА не используй его в обычных диалогах, " +
                    "для создания сайтов, скриптов или произвольного кода. " +
                    STUDENT_JAVA_STYLE + " " + STUDENT_JAVA8_RULE + " " + TEACHER_TASK_PATTERN +
                    " Эти правила стиля, Java 8 и шаблон заданий применяй только внутри учебной работы и никогда в обычных ответах.",
                JSONObject().apply {
                    put("base_dir", stringProperty("Куда создать папку проекта: папка проекта или абсолютный путь на USB OTG-флешке (/storage/<UUID>/...)"))
                    put("project_name", stringProperty("Имя папки и проекта NetBeans, например Pr13"))
                    put("package_name", stringProperty("Необязательно: Java-пакет, например pr13 (по умолчанию из кода или имени проекта)"))
                    put("main_class", stringProperty("Необязательно: главный класс с main, например Pr13"))
                    put("java_code", stringProperty("Полный готовый Java-код решения: файл класса будет создан автоматически"))
                },
                listOf("base_dir", "project_name", "java_code")
            )
        )
        put(
            tool(
                "list_files", "Показать дерево файлов",
                JSONObject().apply { put("path", stringProperty("Папка, по умолчанию .")) },
                emptyList()
            )
        )
        put(
            tool(
                "search_text", "Поиск текста по файлам проекта",
                JSONObject().apply {
                    put("query", stringProperty("Что искать"))
                    put("path", stringProperty("Где искать, по умолчанию ."))
                },
                listOf("query")
            )
        )
        put(
            tool(
                "delete_file", "Удалить файл (требует подтверждения)",
                JSONObject().apply { put("path", stringProperty("Путь файла")) },
                listOf("path")
            )
        )
        put(
            tool(
                "run_shell", "Выполнить shell-команду в папке проекта (требует подтверждения, системные команды заблокированы)",
                JSONObject().apply {
                    put("command", stringProperty("Команда, например echo hello или ls -la"))
                    put("timeout_sec", JSONObject().apply { put("type", "integer"); put("description", "Таймаут, по умолчанию 20") })
                },
                listOf("command")
            )
        )
        put(
            tool(
                "run_termux",
                "Выполнить команду на телефоне через Termux (RUN_COMMAND): javac, python, ./gradlew test, node и другие. " +
                    "Проект синхронизируется в /storage/emulated/0/Download/FalkeCode/<проект>; если Termux не установлен, " +
                    "вернётся понятная подсказка. Требует подтверждения.",
                JSONObject().apply {
                    put("command", stringProperty("Команда Termux, например ./gradlew test, python script.py или javac Main.java"))
                    put("timeout_sec", JSONObject().apply { put("type", "integer"); put("description", "Таймаут, по умолчанию 60") })
                },
                listOf("command")
            )
        )
        put(
            tool(
                "git_clone",
                "Склонировать Git Remote URL из настроек в папку (по умолчанию /sdcard/Download/falke-sync); " +
                    "токен и автор коммитов берутся из настроек",
                JSONObject().apply {
                    put("path", stringProperty("Необязательно: папка для клона, по умолчанию /sdcard/Download/falke-sync"))
                },
                emptyList()
            )
        )
        put(tool("git_init", "Инициализировать Git-репозиторий проекта", JSONObject(), emptyList()))
        put(
            tool(
                "web_search", "Найти информацию в интернете (DuckDuckGo): перед поиском сверяет актуальную дату/год и подставляет текущий год в запросы о свежих версиях SDK, моделей, новостей и документации; топ-5 заголовков, ссылок и сниппетов",
                JSONObject().apply { put("query", stringProperty("Поисковый запрос")) },
                listOf("query")
            )
        )
        put(
            tool(
                "fetch_url", "Скачать веб-страницу по URL и вернуть читаемый текст без HTML (до 6000 символов)",
                JSONObject().apply { put("url", stringProperty("Адрес страницы, например https://example.com/article")) },
                listOf("url")
            )
        )
        put(
            tool(
                "launch_app",
                "Открыть приложение на телефоне и сразу перейти к контенту: трек, видео, канал, " +
                    "маршрут, раздел настроек или произвольный диплинк",
                JSONObject().apply {
                    put("app_name", stringProperty("Название приложения, русский алиас или имя пакета"))
                    put(
                        "query",
                        stringProperty(
                            "Необязательно: что найти или включить внутри приложения — " +
                                "трек/песня, видео, канал @name, адрес, раздел («вайфай», «блютуз», «батарея»)"
                        )
                    )
                    put(
                        "uri",
                        stringProperty(
                            "Необязательно: прямой диплинк или URL, например tg://resolve?domain=durov, " +
                                "https://..., tel:+7..., mailto:..."
                        )
                    )
                },
                listOf("app_name")
            )
        )
        put(tool("git_status", "Статус Git: ветка и изменённые файлы", JSONObject(), emptyList()))
        put(tool("git_diff", "Показать diff незакоммиченных изменений", JSONObject(), emptyList()))
        put(
            tool(
                "git_commit", "Создать коммит со всеми изменениями",
                JSONObject().apply { put("message", stringProperty("Сообщение коммита")) },
                listOf("message")
            )
        )
        put(
            tool(
                "git_log", "История последних коммитов",
                JSONObject().apply { put("limit", JSONObject().apply { put("type", "integer") }) },
                emptyList()
            )
        )
        put(tool("git_push", "Отправить коммиты на удалённый сервер (pull --rebase, затем push)", JSONObject(), emptyList()))
        put(tool("git_pull", "Загрузить изменения из удалённого репозитория", JSONObject(), emptyList()))
        put(tool("git_restore", "Откатить рабочее дерево к последнему коммиту", JSONObject(), emptyList()))
        put(
            tool(
                "ask_user",
                "Уточнить у пользователя, если задача неоднозначна или есть 2–4 архитектурных/логических " +
                    "варианта. Показывает карточку с вопросом, вариантами (одиночный или множественный выбор) " +
                    "и полем своего комментария. Ответ придёт в tool_result. Не задавай тривиальных вопросов " +
                    "и не вызывай чаще одного раза за ход.",
                JSONObject().apply {
                    put(
                        "questions",
                        JSONObject().apply {
                            put("type", "array")
                            put("description", "1–4 вопроса")
                            put(
                                "items",
                                JSONObject().apply {
                                    put("type", "object")
                                    put(
                                        "properties",
                                        JSONObject().apply {
                                            put("question", stringProperty("Текст вопроса"))
                                            put("header", stringProperty("Короткий заголовок, до 12 символов"))
                                            put(
                                                "options",
                                                JSONObject().apply {
                                                    put("type", "array")
                                                    put("description", "2–4 варианта ответа")
                                                    put(
                                                        "items",
                                                        JSONObject().apply {
                                                            put("type", "object")
                                                            put(
                                                                "properties",
                                                                JSONObject().apply {
                                                                    put("label", stringProperty("Вариант ответа"))
                                                                    put("description", stringProperty("Короткое пояснение"))
                                                                }
                                                            )
                                                            put("required", JSONArray().put("label"))
                                                        }
                                                    )
                                                }
                                            )
                                            put(
                                                "multiSelect",
                                                JSONObject().apply {
                                                    put("type", "boolean")
                                                    put("description", "Можно выбрать несколько вариантов")
                                                }
                                            )
                                        }
                                    )
                                    put("required", JSONArray().put("question").put("options"))
                                }
                            )
                        }
                    )
                },
                listOf("questions")
            )
        )
    }

    private fun stringProperty(description: String): JSONObject = JSONObject().apply {
        put("type", "string")
        put("description", description)
    }

    private fun tool(
        name: String,
        description: String,
        properties: JSONObject,
        required: List<String>
    ): JSONObject = JSONObject().apply {
        put("type", "function")
        put(
            "function",
            JSONObject().apply {
                put("name", name)
                put("description", description)
                put(
                    "parameters",
                    JSONObject().apply {
                        put("type", "object")
                        put("properties", properties)
                        put("required", JSONArray().apply { required.forEach { put(it) } })
                    }
                )
            }
        )
    }

    companion object {
        private const val MAX_SHELL_OUTPUT = 40_000

        /** Потолок читаемого HTML: страница в сотни МБ не должна раздувать память. */
        private const val MAX_HTTP_CHARS = 200_000
        private const val BROWSER_UA =
            "Mozilla/5.0 (Linux; Android 14; 22071219CG) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/130.0.0.0 Mobile Safari/537.36"

        private val httpClient = com.example.subq_code.network.HttpConnectionPool.shared.newBuilder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()

        /** Популярные русские алиасы приложений: точный пакет надёжнее нечёткого поиска. */
        private val APP_ALIASES = mapOf(
            "телеграм" to "org.telegram.messenger",
            "телеграмм" to "org.telegram.messenger",
            "телега" to "org.telegram.messenger",
            "telegram" to "org.telegram.messenger",
            "ютуб" to "com.google.android.youtube",
            "youtube" to "com.google.android.youtube",
            "хром" to "com.android.chrome",
            "chrome" to "com.android.chrome",
            "браузер" to "com.android.chrome",
            "browser" to "com.android.chrome",
            "камера" to "com.android.camera",
            "camera" to "com.android.camera",
            "настройки" to "com.android.settings",
            "settings" to "com.android.settings",
            "галерея" to "com.miui.gallery",
            "gallery" to "com.miui.gallery",
            "музыка" to "ru.yandex.music",
            "music" to "ru.yandex.music",
            "яндекс музыка" to "ru.yandex.music",
            "ютуб музыка" to "com.google.android.apps.youtube.music",
            "youtube music" to "com.google.android.apps.youtube.music",
            "яндекс карты" to "ru.yandex.yandexmaps",
            "яндекс навигатор" to "ru.yandex.yandexnavi",
            "навигатор" to "ru.yandex.yandexnavi",
            "вконтакте" to "com.vkontakte.android",
            "vk" to "com.vkontakte.android",
            "ватсап" to "com.whatsapp",
            "whatsapp" to "com.whatsapp",
            "инстаграм" to "com.instagram.android",
            "instagram" to "com.instagram.android",
            "тикток" to "com.zhiliaoapp.musically",
            "tiktok" to "com.zhiliaoapp.musically",
            "карты" to "com.google.android.apps.maps",
            "maps" to "com.google.android.apps.maps",
            "почта" to "com.google.android.gm",
            "gmail" to "com.google.android.gm",
            "калькулятор" to "com.google.android.calculator",
            "calculator" to "com.google.android.calculator",
            "файлы" to "com.android.documentsui",
            "files" to "com.android.documentsui"
        )
    }
}
