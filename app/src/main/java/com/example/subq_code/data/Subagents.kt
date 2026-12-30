package com.example.subq_code.data

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import com.example.subq_code.network.LlmHttpException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject

/** Роли нативных субагентов Falke Code в духе OpenCode. */
enum class SubagentRole(val id: String, val label: String, val title: String) {
    EXPLORE("explore", "EXPLORE", "Разведчик"),
    CODER("coder", "CODER", "Исполнитель"),
    REVIEWER("reviewer", "REVIEWER", "Ревьюер");

    companion object {
        /**
         * Разбор идентификатора роли из аргументов инструмента.
         * Псевдоним `general` оставлен для совместимости и ведёт к [CODER].
         * Неизвестная роль возвращает null, чтобы вызывающий код показал понятную ошибку.
         */
        fun fromId(id: String?): SubagentRole? {
            val key = id?.trim()?.lowercase().orEmpty()
            if (key.isEmpty()) return null
            if (key == "general") return CODER
            return entries.firstOrNull { it.id == key }
        }
    }
}

enum class SubagentStatus(val label: String) {
    WAITING("ожидает"),
    RUNNING("работает"),
    DONE("готово"),
    ERROR("ошибка"),
    SKIPPED("пропущен")
}

/** Живая строка панели прогресса субагентов. */
data class SubagentProgress(
    val role: SubagentRole,
    val status: SubagentStatus = SubagentStatus.WAITING,
    val detail: String = ""
)

/** Вызов инструмента, который вернула модель-субагент. */
data class SubagentToolCall(
    val id: String,
    val name: String,
    val arguments: String
)

/** Запрос одного шага субагента к языковой модели. */
data class SubagentModelRequest(
    val role: SubagentRole,
    val model: String,
    val messages: JSONArray,
    val tools: JSONArray?,
    val reasoningEffort: String?,
    val promptCacheKey: String,
    /** Ограничение max_tokens: задаётся только для шага Fixing у Reviewer. */
    val maxTokens: Int? = null
)

data class SubagentModelResponse(
    val content: String,
    val toolCalls: List<SubagentToolCall> = emptyList(),
    val promptTokens: Int = 0,
    val cachedTokens: Int = 0,
    val completionTokens: Int = 0
)

/** Шлюз к LLM: в приложении — [com.example.subq_code.network.SubagentLlmGateway], в тестах — фейк. */
interface SubagentModelGateway {
    suspend fun complete(request: SubagentModelRequest): SubagentModelResponse
}

/** Задача одному субагенту, разобранная из аргументов spawn_subagent. */
data class SubagentCall(
    val role: SubagentRole,
    val task: String,
    val context: String = ""
)

/** Изменённый субагентом файл: путь и число строк (0 — если подсчитать не удалось). */
data class SubagentChangedFile(val path: String, val lines: Int = 0)

/** Итог работы одного субагента. */
data class SubagentCallResult(
    val role: SubagentRole,
    val ok: Boolean,
    val summary: String,
    val files: List<SubagentChangedFile> = emptyList(),
    val elapsedMs: Long = 0L,
    val error: String? = null
)

/** Снимок панели субагентов для UI. */
data class SubagentPanelState(
    val active: Boolean,
    val elapsedMs: Long = 0L,
    val promptTokens: Int = 0,
    val cachedTokens: Int = 0,
    val cacheHitPercent: Float = 0f,
    val parallelLimit: Int = BatteryPolicy.MAX,
    val batteryPercent: Int = -1,
    val batteryNotice: String? = null,
    val modelId: String = "",
    val agents: List<SubagentProgress> = emptyList(),
    val files: List<SubagentChangedFile> = emptyList()
)

/** Склонение слова «строка» для количества строк: 1 строка, 2 строки, 5 строк. */
fun russianLinesWord(count: Int): String {
    val mod100 = count % 100
    val mod10 = count % 10
    return when {
        mod100 in 11..14 -> "строк"
        mod10 == 1 -> "строка"
        mod10 in 2..4 -> "строки"
        else -> "строк"
    }
}

/** Снимок батареи и режима энергосбережения. */
data class BatterySnapshot(
    val percent: Int,
    val powerSaveMode: Boolean
) {
    val lowBattery: Boolean get() = percent in 0 until BatteryPolicy.LOW
    val parallelism: Int get() = BatteryPolicy.parallelism(percent, powerSaveMode)
    val notice: String? get() = BatteryPolicy.notice(percent, powerSaveMode)
}

/**
 * Жёсткая политика батареи для субагентов: энергосбережение или заряд меньше 15%
 * снижают параллелизм с 3 до 1 последовательного воркера.
 */
object BatteryPolicy {
    const val LOW = 15
    const val MAX = 3
    const val LOW_POWER = 1
    const val LOW_BATTERY_PERCENT = LOW
    const val MAX_PARALLELISM = MAX
    const val LOW_POWER_PARALLELISM = LOW_POWER

    fun parallelism(percent: Int, powerSaveMode: Boolean): Int {
        val low = percent in 0 until LOW
        return if (powerSaveMode || low) LOW_POWER else MAX
    }

    fun notice(percent: Int, powerSaveMode: Boolean): String? {
        val low = percent in 0 until LOW
        return when {
            powerSaveMode && low ->
                "Энергосбережение включено, заряд $percent%: параллелизм снижен до 1 воркера"
            powerSaveMode ->
                "Энергосбережение включено: параллелизм снижен до 1 воркера"
            low ->
                "Заряд $percent% (меньше 15%): параллелизм снижен до 1 воркера"
            else -> null
        }
    }
}

/** Чтение состояния батареи через Android BatteryManager / PowerManager. */
object BatteryGuard {
    fun snapshot(context: Context): BatterySnapshot {
        val powerSave = runCatching {
            (context.getSystemService(Context.POWER_SERVICE) as? PowerManager)?.isPowerSaveMode ?: false
        }.getOrDefault(false)

        var percent = runCatching {
            (context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager)
                ?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
        }.getOrDefault(-1)

        if (percent !in 0..100) {
            val intent = runCatching {
                context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            }.getOrNull()
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            percent = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        }
        return BatterySnapshot(percent = percent, powerSaveMode = powerSave)
    }
}

/**
 * Жёсткое правило анимаций панели субагентов: анимация идёт строго при активной
 * панели, статусе RUNNING и заряде выше 20%.
 */
object SubagentAnimationPolicy {
    fun shouldAnimate(
        status: SubagentStatus,
        batteryPercent: Int,
        panelActive: Boolean
    ): Boolean = panelActive &&
        status == SubagentStatus.RUNNING &&
        batteryPercent > 20
}

/**
 * Чистит ответы субагентов от сырой разметки вызова инструментов, которую
 * некоторые модели печатают текстом (DSML/XML-теги <｜DSML｜...>, <tool_call> и т.п.).
 * В финальный ответ и сводки такая служебная разметка попадать не должна.
 */
object SubagentOutputSanitizer {
    private val pairedDsml = Regex("""(?is)<｜[^>]*>.*?</｜[^>]*>""")
    private val pairedToolTags =
        Regex("""(?is)<(tool_call|tool_calls|function_calls|invoke|parameter)[^>]*>.*?</\1>""")
    private val strayTags =
        Regex("""(?is)</?(?:｜[^>]*|dsml[^>]*|tool_call|tool_calls|function_calls|invoke|parameter)[^>]*>""")
    private val extraBlankLines = Regex("""\n{3,}""")

    fun clean(raw: String): String {
        var text = raw.replace("\r\n", "\n")
        text = pairedDsml.replace(text, "")
        text = pairedToolTags.replace(text, "")
        text = strayTags.replace(text, "")
        text = extraBlankLines.replace(text, "\n\n")
        return text.trim()
    }
}

/**
 * Описание и разбор нативного инструмента spawn_subagent.
 * Поддерживает как одиночный вызов (agent/task/context), так и пакет
 * независимых вызовов в массиве subagents.
 */
object SubagentTool {
    const val NAME = "spawn_subagent"
    const val MAX_TASK_CHARS = 6000
    const val MAX_CONTEXT_CHARS = 4000

    fun definition(): JSONObject = JSONObject().apply {
        put("type", "function")
        put(
            "function",
            JSONObject().apply {
                put("name", NAME)
                put(
                    "description",
                    "Запускает субагента (explore, coder или reviewer) в изолированном контексте. " +
                        "Передай цель, нужные файлы и ограничения; субагент вернёт только сжатую сводку. " +
                        "Несколько независимых задач можно запустить одним вызовом через массив subagents — они выполнятся параллельно до 3 штук. " +
                        "ОБЯЗАТЕЛЕН для задач создания/изменения проекта, приложения, сайта, набора модулей, файлов и тестов: не выполняй такую работу самостоятельно. " +
                        "reviewer вызывай только ПОСЛЕ coder и передавай ему пути изменённых файлов."
                )
                put(
                    "parameters",
                    JSONObject().apply {
                        put("type", "object")
                        put(
                            "properties",
                            JSONObject().apply {
                                put(
                                    "agent",
                                    JSONObject().apply {
                                        put("type", "string")
                                        put("enum", JSONArray().put("explore").put("coder").put("reviewer"))
                                        put(
                                            "description",
                                            "Роль субагента: explore — разведка и чтение, coder — правки файлов, reviewer — локальная проверка синтаксиса."
                                        )
                                    }
                                )
                                put(
                                    "task",
                                    JSONObject().apply {
                                        put("type", "string")
                                        put("description", "Конкретная задача субагенту.")
                                    }
                                )
                                put(
                                    "context",
                                    JSONObject().apply {
                                        put("type", "string")
                                        put("description", "Сжатый контекст: файлы, ограничения, критерии готовности.")
                                    }
                                )
                                put(
                                    "subagents",
                                    JSONObject().apply {
                                        put("type", "array")
                                        put(
                                            "description",
                                            "Пакет независимых задач для параллельного запуска. Если задан, поля agent/task/context верхнего уровня игнорируются."
                                        )
                                        put(
                                            "items",
                                            JSONObject().apply {
                                                put("type", "object")
                                                put(
                                                    "properties",
                                                    JSONObject().apply {
                                                        put(
                                                            "agent",
                                                            JSONObject().apply {
                                                                put("type", "string")
                                                                put(
                                                                    "enum",
                                                                    JSONArray().put("explore").put("coder").put("reviewer")
                                                                )
                                                            }
                                                        )
                                                        put("task", JSONObject().apply { put("type", "string") })
                                                        put("context", JSONObject().apply { put("type", "string") })
                                                    }
                                                )
                                                put("required", JSONArray().put("agent").put("task"))
                                            }
                                        )
                                    }
                                )
                            }
                        )
                    }
                )
            }
        )
    }

    /**
     * Разбор JSON-аргументов инструмента в список вызовов.
     * Бросает [IllegalArgumentException] с понятным русским сообщением.
     */
    fun parse(argumentsJson: String): List<SubagentCall> {
        val raw = argumentsJson.trim()
        if (raw.isEmpty()) throw IllegalArgumentException("$NAME: пустые аргументы")
        val obj = try {
            JSONObject(raw)
        } catch (e: Exception) {
            throw IllegalArgumentException("$NAME: некорректный JSON аргументов")
        }
        val array = obj.optJSONArray("subagents")
        if (array != null) {
            if (array.length() == 0) {
                throw IllegalArgumentException("$NAME: пустой список subagents")
            }
            val calls = ArrayList<SubagentCall>(array.length())
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index)
                    ?: throw IllegalArgumentException("$NAME: элемент subagents #${index + 1} должен быть объектом")
                calls += parseCall(item, "subagents #${index + 1}: ")
            }
            return calls
        }
        val agent = obj.stringOrEmpty("agent")
        val task = obj.stringOrEmpty("task")
        if (agent.isEmpty() && task.isEmpty()) {
            throw IllegalArgumentException("$NAME: укажи agent и task или массив subagents")
        }
        return listOf(parseCall(obj, ""))
    }

    private fun parseCall(obj: JSONObject, where: String): SubagentCall {
        val rawAgent = obj.stringOrEmpty("agent")
        if (rawAgent.isEmpty()) {
            throw IllegalArgumentException("$NAME: ${where}не указана роль agent")
        }
        val role = SubagentRole.fromId(rawAgent)
            ?: throw IllegalArgumentException(
                "$NAME: ${where}неизвестная роль «$rawAgent». Доступны: explore, coder, reviewer"
            )
        val task = obj.stringOrEmpty("task")
        if (task.isEmpty()) {
            throw IllegalArgumentException("$NAME: ${where}пустая задача task для роли ${role.id}")
        }
        val context = obj.stringOrEmpty("context")
        return SubagentCall(
            role = role,
            task = task.take(MAX_TASK_CHARS),
            context = context.take(MAX_CONTEXT_CHARS)
        )
    }

    private fun JSONObject.stringOrEmpty(name: String): String {
        if (!has(name) || isNull(name)) return ""
        return optString(name).trim()
    }
}

/** Системные промпты нативных субагентов Falke Code. */
object SubagentPrompts {
    const val STYLE_RULE =
        "Стиль Pro Terminal, без эмодзи. Мысли тезисно и структурированно, без цикличных повторов и воды. " +
            "Передавай только сжатые технические сводки и диффы, без полной истории чата."

    /**
     * Правило структуры веб-проектов для чистого предпросмотра «Смотреть ▶»:
     * фронтенд + при необходимости бэкенд, который читает порт из PORT.
     */
    const val WEB_APP_STRUCTURE_RULE =
        "ПРИ СОЗДАНИИ МИНИ-ИГР И ВЕБ-ПРИЛОЖЕНИЙ пиши код чисто и структурированно: " +
            "index.html (разметка и подключение файлов), при необходимости style.css (стили) и " +
            "app.js (логика); для бэкенда — server.py, app.py или server.js в корне проекта, " +
            "который берёт порт из переменной окружения PORT (например, os.environ.get('PORT') " +
            "или process.env.PORT). Не сваливай всё в один файл и не разрывай большой файл на " +
            "несколько блоков. Живой предпросмотр поднимает локальный HTTP-сервер 127.0.0.1 на " +
            "папке проекта, отдаёт index.html и все ресурсы (style.css, app.js, json, картинки, " +
            "аудио) и проксирует /api/* на локальный бэкенд (если server.py / app.py / server.js " +
            "запущен) либо отвечает mock-роутером {ok:true,mock:true}. Если фронтенд ходит в /api/*, " +
            "предусмотри корректную обработку mock-ответа."

    /** Актуальная дата и год + жёсткое правило добавляются в конец каждого системного промпта. */
    fun withCurrentDateContext(prompt: String): String =
        prompt + "\n\n" + CurrentDateContext.promptBlock()

    const val MAIN_AGENT_INSTRUCTION =
        "Субагенты (инструмент spawn_subagent) выполняют изолированные подзадачи в отдельном контексте " +
            "и возвращают только сжатую сводку. Роли: explore — разведка кода, документации и API " +
            "(чтение файлов и веб-поиск, без изменений); coder — написание и правка файлов проекта и тестов; " +
            "reviewer — мгновенная локальная проверка синтаксиса изменённых файлов с одной попыткой исправления.\n" +
            "ЖЁСТКОЕ ПРАВИЛО ВЫБОРА:\n" +
            "- Приветствия, «что умеешь?», простые вопросы, объяснения и короткие советы: отвечай САМ, " +
            "без вызова инструментов и без субагентов.\n" +
            "- Любая задача создать/изменить проект, приложение, сайт, калькулятор, набор модулей, файлы " +
            "или тесты (например: «создай проект консольного калькулятора на Python с модулями и тестами»): " +
            "ОБЯЗАТЕЛЬНО делегируй субагентам через spawn_subagent, не выполняй всю работу самостоятельно.\n" +
            "- Для задачи с модулями и тестами вызови spawn_subagent с массивом subagents: " +
            "{\"subagents\":[{\"agent\":\"coder\",\"task\":\"...\",\"context\":\"...\"}]} " +
            "(при необходимости добавь explore в тот же массив). После ответа coder вызови отдельный " +
            "spawn_subagent для reviewer с перечнем изменённых файлов.\n" +
            "- Несколько независимых задач запускай одним вызовом spawn_subagent с массивом subagents: " +
            "они выполнятся параллельно (до 3) с учётом батареи.\n" +
            "Передавай только цель, нужные файлы и ограничения, без полной истории чата. " +
            "Не давай пользователю финальный ответ, пока не получишь сводки субагентов и не сверишь результат."

    const val EXPLORE_PROMPT =
        "Ты — субагент EXPLORE (Разведчик) Falke Code. $STYLE_RULE\n" +
            "Изучай код проекта и внешнюю документацию через read_file, list_files, search_text, " +
            "web_search и fetch_url. Не изменяй файлы. Верни сжатую техническую сводку: факты, " +
            "нужные файлы и строки, ссылки, риски.\n" + WEB_APP_STRUCTURE_RULE

    const val CODER_PROMPT =
        "Ты — субагент CODER (Исполнитель) Falke Code. $STYLE_RULE\n" +
            "Выполняй задачу в песочнице проекта инструментами read_file, write_file, edit_file, " +
            "list_files, search_text и run_shell. Работай строго в рамках задачи и не удаляй файлы " +
            "без необходимости. В конце дай краткую сводку: какие файлы изменены, что проверено, " +
            "открытые вопросы.\n" + WEB_APP_STRUCTURE_RULE

    const val REVIEWER_PROMPT =
        "Ты — субагент REVIEWER (Ревьюер) Falke Code. $STYLE_RULE\n" +
            "Проверяй синтаксис и корректность изменённых файлов. При ошибке исправь её точечно " +
            "одним вызовом write_file или edit_file, не переписывая файл целиком. Верни краткий отчёт: " +
            "что проверено и что исправлено.\n" + WEB_APP_STRUCTURE_RULE

    const val REVIEWER_FIX_PROMPT =
        "Ты — субагент REVIEWER (Ревьюер) Falke Code. $STYLE_RULE\n" +
            "Локальная проверка нашла синтаксическую ошибку. Исправь только её одним вызовом " +
            "write_file или edit_file с корректными аргументами. Не переписывай проект целиком " +
            "и верни только вызов инструмента.\n" + WEB_APP_STRUCTURE_RULE
}

/** Наборы инструментов, доступные каждой роли субагента. */
object SubagentToolSets {
    val EXPLORE = setOf("read_file", "list_files", "search_text", "web_search", "fetch_url")
    val CODER = setOf("read_file", "write_file", "edit_file", "list_files", "search_text", "run_shell")
    val REVIEWER = setOf("read_file", "write_file", "edit_file", "list_files", "search_text", "run_shell")

    fun forRole(role: SubagentRole): Set<String> = when (role) {
        SubagentRole.EXPLORE -> EXPLORE
        SubagentRole.CODER -> CODER
        SubagentRole.REVIEWER -> REVIEWER
    }
}

/**
 * Runtime нативных субагентов Falke Code.
 *
 * Главный агент вызывает инструмент [SubagentTool.NAME], runtime запускает
 * субагентов в изолированном контексте под [Semaphore] (не больше
 * [BatteryPolicy.MAX] одновременно; при энергосбережении или заряде меньше 15%
 * — строго по одному). Между главным агентом и субагентами передаются только
 * сжатые сводки и список изменённых файлов.
 *
 * Роли:
 * - EXPLORE — разведка кода и документации (только чтение и веб-поиск);
 * - CODER — написание и правка файлов проекта;
 * - REVIEWER — локальная проверка синтаксиса целевых файлов; при ошибке ровно
 *   одна попытка Fixing той же моделью субагента, затем повторная проверка.
 */
class SubagentRuntime(
    private val gateway: SubagentModelGateway,
    private val modelId: String,
    private val toolRunner: suspend (name: String, arguments: String) -> String,
    private val battery: BatterySnapshot = BatterySnapshot(percent = -1, powerSaveMode = false),
    private val projectName: String = "",
    private val toolDefinitions: JSONArray? = null,
    private val onUpdate: (SubagentPanelState) -> Unit = {},
    private val lineCountProvider: (String) -> Int = { 0 },
    private val localValidator: (String) -> SyntaxCheckResult = { path -> SyntaxCheckResult(true, path) },
    private val fileReader: (String) -> String? = { null }
) {
    private val parallelism: Int =
        BatteryPolicy.parallelism(battery.percent, battery.powerSaveMode)
    private val semaphore = Semaphore(parallelism)
    private val lock = Any()

    private val progress = linkedMapOf<SubagentRole, SubagentProgress>().apply {
        SubagentRole.entries.forEach { put(it, SubagentProgress(it)) }
    }
    private val runningByRole = mutableMapOf<SubagentRole, Int>()
    private val errorDetailByRole = mutableMapOf<SubagentRole, String>()
    private val globalFiles = linkedMapOf<String, Int>()

    private var started = false
    private var finished = false
    private var startedNanos = 0L
    private var finishedElapsedMs: Long? = null
    private var promptTokensTotal = 0
    private var cachedTokensTotal = 0
    private var completionTokensTotal = 0

    private data class RoleOutcome(
        val ok: Boolean,
        val summary: String,
        val error: String? = null,
        val detail: String
    )

    private data class ValidationPass(
        val results: List<SyntaxCheckResult>,
        val elapsedMs: Long
    ) {
        val errors: List<SyntaxCheckResult> get() = results.filter { !it.ok }
    }

    /**
     * Запускает все переданные вызовы параллельно под [Semaphore].
     * Повторные вызовы [run] в рамках одного хода дополняют ту же панель.
     */
    suspend fun run(calls: List<SubagentCall>): List<SubagentCallResult> {
        if (calls.isEmpty()) return emptyList()
        synchronized(lock) {
            if (!started) {
                started = true
                startedNanos = System.nanoTime()
            }
            emitLocked()
        }
        return coroutineScope {
            calls.map { call -> async { runCall(call) } }.awaitAll()
        }
    }

    /**
     * Завершает ход главного агента: помечает зависшие RUNNING как ERROR
     * «Остановлено» при отмене и снимает флаг active. Публикует состояние только
     * если [run] действительно запускался.
     */
    fun finishTurn(cancelled: Boolean) {
        synchronized(lock) {
            if (finished) return
            finished = true
            if (!started) return
            if (cancelled) {
                progress.entries.forEach { (role, item) ->
                    if (item.status == SubagentStatus.RUNNING) {
                        progress[role] = SubagentProgress(role, SubagentStatus.ERROR, "Остановлено")
                    }
                }
            }
            finishedElapsedMs = if (startedNanos != 0L) {
                ((System.nanoTime() - startedNanos) / 1_000_000L).coerceAtLeast(0L)
            } else {
                0L
            }
            runningByRole.clear()
            emitLocked()
        }
    }

    private suspend fun runCall(call: SubagentCall): SubagentCallResult {
        return semaphore.withPermit {
            val callStartedNanos = System.nanoTime()
            val callFiles = linkedMapOf<String, Int>()
            val role = call.role
            beginCall(role, startDetail(role))

            val outcome: RoleOutcome
            val failed: Boolean
            try {
                val result = when (role) {
                    SubagentRole.EXPLORE -> runExplore(call, callFiles)
                    SubagentRole.CODER -> runCoder(call, callFiles)
                    SubagentRole.REVIEWER -> runReviewer(call, callFiles)
                }
                outcome = result
                failed = !result.ok
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val message = errorMessage(e)
                endCall(role, SubagentStatus.ERROR, compactLine(message, 60).ifBlank { "Ошибка" })
                return@withPermit SubagentCallResult(
                    role = role,
                    ok = false,
                    summary = "",
                    files = callFiles.map { SubagentChangedFile(it.key, it.value) },
                    elapsedMs = elapsedSince(callStartedNanos),
                    error = message
                )
            }

            val elapsed = elapsedSince(callStartedNanos)
            val result = SubagentCallResult(
                role = role,
                ok = outcome.ok,
                summary = outcome.summary,
                files = callFiles.map { SubagentChangedFile(it.key, it.value) },
                elapsedMs = elapsed,
                error = outcome.error
            )
            if (failed) {
                endCall(role, SubagentStatus.ERROR, outcome.detail.ifBlank { "Ошибка" })
            } else {
                endCall(role, SubagentStatus.DONE, outcome.detail.ifBlank { "Готово" })
            }
            result
        }
    }

    private suspend fun runExplore(
        call: SubagentCall,
        callFiles: MutableMap<String, Int>
    ): RoleOutcome {
        val summary = runAgent(
            role = SubagentRole.EXPLORE,
            systemPrompt = SubagentPrompts.EXPLORE_PROMPT,
            userPrompt = buildString {
                append("Проект: ").append(projectName.ifBlank { "не указан" }).append("\n\n")
                append("Задача:\n").append(call.task.take(SubagentTool.MAX_TASK_CHARS)).append("\n")
                if (call.context.isNotBlank()) {
                    append("\nКонтекст:\n").append(call.context.take(SubagentTool.MAX_CONTEXT_CHARS)).append("\n")
                }
                append("\nВерни сжатую техническую сводку: факты, пути к файлам, ссылки, риски.")
            },
            toolNames = SubagentToolSets.EXPLORE,
            maxRounds = EXPLORE_MAX_ROUNDS,
            effort = "low",
            callFiles = callFiles
        )
        return RoleOutcome(
            ok = true,
            summary = summary,
            detail = compactLine(summary, 60).ifBlank { "Готово" }
        )
    }

    private suspend fun runCoder(
        call: SubagentCall,
        callFiles: MutableMap<String, Int>
    ): RoleOutcome {
        val summary = runAgent(
            role = SubagentRole.CODER,
            systemPrompt = SubagentPrompts.CODER_PROMPT,
            userPrompt = buildString {
                append("Проект: ").append(projectName.ifBlank { "не указан" }).append("\n\n")
                append("Задача:\n").append(call.task.take(SubagentTool.MAX_TASK_CHARS)).append("\n")
                if (call.context.isNotBlank()) {
                    append("\nКонтекст:\n").append(call.context.take(SubagentTool.MAX_CONTEXT_CHARS)).append("\n")
                }
                append("\nСоздавай и правь файлы инструментами write_file и edit_file. ")
                append("В конце дай краткую сводку: какие файлы изменены, что проверено, открытые вопросы.")
            },
            toolNames = SubagentToolSets.CODER,
            maxRounds = CODER_MAX_ROUNDS,
            effort = "medium",
            callFiles = callFiles
        )
        return RoleOutcome(
            ok = true,
            summary = summary,
            detail = if (callFiles.isNotEmpty()) {
                "Файлов изменено: ${callFiles.size}"
            } else {
                compactLine(summary, 60).ifBlank { "Готово" }
            }
        )
    }

    private suspend fun runReviewer(
        call: SubagentCall,
        callFiles: MutableMap<String, Int>
    ): RoleOutcome {
        val globalChanged = synchronized(lock) { globalFiles.keys.toList() }
        val targetFiles = extractReviewerFiles(call, globalChanged)
        if (targetFiles.isEmpty()) {
            return RoleOutcome(
                ok = false,
                summary = "",
                error = REVIEWER_NO_FILES,
                detail = "Нет файлов"
            )
        }

        updateDetail(SubagentRole.REVIEWER, "Локальная проверка")
        val first = runLocalValidation(targetFiles)
        var totalMs = first.elapsedMs
        if (first.errors.isEmpty()) {
            return RoleOutcome(
                ok = true,
                summary = "Локальная проверка: OK ($totalMs мс)",
                detail = "OK · $totalMs мс"
            )
        }

        val firstError = first.errors.first()
        val errorText = syntaxErrorLine(firstError)
        val fixPath = firstError.path.ifBlank { targetFiles.first() }
        updateDetail(SubagentRole.REVIEWER, "Fixing: $errorText")

        val fragment = buildCodeFragment(fixPath, firstError.line)
        val fixMessages = JSONArray().apply {
            put(
                JSONObject().put("role", "system")
                    .put("content", SubagentPrompts.withCurrentDateContext(SubagentPrompts.REVIEWER_FIX_PROMPT))
            )
            put(
                JSONObject().put("role", "user").put(
                    "content",
                    buildString {
                        append("Файл: ").append(fixPath).append("\n")
                        append("Ошибка: ").append(errorText).append("\n")
                        if (fragment.isNotBlank()) {
                            append("\nФрагмент кода вокруг строки ошибки:\n").append(fragment).append("\n")
                        }
                        append("\nИсправь ошибку одним вызовом write_file или edit_file. ")
                        append("Верни только вызов инструмента.")
                    }
                )
            )
        }
        val fixTools = filteredTools(SubagentToolSets.REVIEWER)?.takeIf { it.length() > 0 }
        val fixResponse = withTimeoutOrNull(FIX_TIMEOUT_MS) {
            completeWithRetry(
                SubagentModelRequest(
                    role = SubagentRole.REVIEWER,
                    model = modelId,
                    messages = fixMessages,
                    tools = fixTools,
                    reasoningEffort = "low",
                    promptCacheKey = "falke-subagent-${SubagentRole.REVIEWER.id}",
                    maxTokens = FIX_MAX_TOKENS
                )
            )
        }
        if (fixResponse != null) {
            recordUsage(fixResponse)
            val changedBefore = callFiles.keys.toSet()
            for (toolCall in fixResponse.toolCalls) {
                val result = runTool(toolCall.name, toolCall.arguments)
                noteChangedFile(toolCall.name, toolCall.arguments, result, callFiles)
            }
            if (callFiles.keys == changedBefore) {
                // Модель вернула исправление текстом в fenced-блоке — записываем сами.
                val fenced = extractFencedCode(fixResponse.content)
                if (fenced != null) {
                    val args = JSONObject().put("path", fixPath).put("content", fenced).toString()
                    val result = runTool("write_file", args)
                    noteChangedFile("write_file", args, result, callFiles)
                }
            }
        }

        updateDetail(SubagentRole.REVIEWER, "Повторная локальная проверка")
        val revalidateFiles = (targetFiles + callFiles.keys).distinct()
        val second = runLocalValidation(revalidateFiles)
        totalMs += second.elapsedMs
        val remaining = second.errors
        return if (remaining.isEmpty()) {
            RoleOutcome(
                ok = true,
                summary = "Локальная проверка: OK после Fixing ($totalMs мс)",
                detail = "OK · $totalMs мс"
            )
        } else {
            val bugs = remaining.map { syntaxErrorLine(it) }
            RoleOutcome(
                ok = false,
                summary = "Локальная проверка: остались ошибки (${bugs.size})",
                error = "Локальная проверка: остались ошибки (${bugs.size}): " +
                    bugs.joinToString("; ").take(1000),
                detail = "Осталось ошибок: ${bugs.size}"
            )
        }
    }

    private suspend fun runAgent(
        role: SubagentRole,
        systemPrompt: String,
        userPrompt: String,
        toolNames: Set<String>,
        maxRounds: Int,
        effort: String?,
        callFiles: MutableMap<String, Int>
    ): String {
        val messages = JSONArray().apply {
            put(
                JSONObject().put("role", "system")
                    .put("content", SubagentPrompts.withCurrentDateContext(systemPrompt))
            )
            put(JSONObject().put("role", "user").put("content", userPrompt))
        }
        val tools = filteredTools(toolNames)?.takeIf { it.length() > 0 }
        var lastText = ""
        var rounds = 0
        while (rounds < maxRounds) {
            val response = completeWithRetry(
                SubagentModelRequest(
                    role = role,
                    model = modelId,
                    messages = messages,
                    tools = tools,
                    reasoningEffort = effort,
                    promptCacheKey = "falke-subagent-${role.id}",
                    maxTokens = null
                )
            )
            recordUsage(response)
            val content = SubagentOutputSanitizer.clean(response.content)
            lastText = content
            if (response.toolCalls.isEmpty()) return content
            messages.put(
                JSONObject().apply {
                    put("role", "assistant")
                    put("content", content)
                    put(
                        "tool_calls",
                        JSONArray().apply {
                            response.toolCalls.forEach { call ->
                                put(
                                    JSONObject().apply {
                                        put("id", call.id)
                                        put("type", "function")
                                        put(
                                            "function",
                                            JSONObject().apply {
                                                put("name", call.name)
                                                put("arguments", call.arguments.ifBlank { "{}" })
                                            }
                                        )
                                    }
                                )
                            }
                        }
                    )
                }
            )
            for (call in response.toolCalls) {
                val result = runTool(call.name, call.arguments)
                noteChangedFile(call.name, call.arguments, result, callFiles)
                messages.put(
                    JSONObject().apply {
                        put("role", "tool")
                        put("tool_call_id", call.id)
                        put("content", compressToolResult(result))
                    }
                )
            }
            rounds++
        }
        // Раунды закончились на вызове инструментов: просим итоговую сводку без инструментов.
        messages.put(
            JSONObject().put("role", "user")
                .put("content", "Дай краткую итоговую сводку по выполненной работе без вызова инструментов.")
        )
        val tail = completeWithRetry(
            SubagentModelRequest(
                role = role,
                model = modelId,
                messages = messages,
                tools = null,
                reasoningEffort = effort,
                promptCacheKey = "falke-subagent-${role.id}",
                maxTokens = null
            )
        )
        recordUsage(tail)
        return SubagentOutputSanitizer.clean(tail.content).ifBlank { lastText }
    }

    private suspend fun completeWithRetry(request: SubagentModelRequest): SubagentModelResponse {
        var attempt = 0
        while (true) {
            try {
                return gateway.complete(request)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val retryable = e is LlmHttpException && e.retryable
                if (retryable && attempt < MAX_HTTP_RETRIES) {
                    attempt++
                    delay(if (attempt == 1) 1500L else 3500L)
                    continue
                }
                throw e
            }
        }
    }

    private suspend fun runTool(name: String, arguments: String): String = try {
        toolRunner(name, arguments.ifBlank { "{}" })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        "Ошибка инструмента $name: ${e.message ?: e.javaClass.simpleName}"
    }

    private fun noteChangedFile(
        name: String,
        arguments: String,
        result: String,
        callFiles: MutableMap<String, Int>
    ) {
        if (name != "write_file" && name != "edit_file") return
        val succeeded = result.startsWith("Записан") || result.startsWith("Отредактирован")
        if (!succeeded) return
        val path = runCatching {
            JSONObject(arguments.ifBlank { "{}" }).optString("path")
        }.getOrNull()
            ?.trim()
            ?.replace('\\', '/')
            ?.removePrefix("./")
            ?.takeIf { it.isNotEmpty() }
            ?: return
        val lines = runCatching { lineCountProvider(path) }.getOrDefault(0).coerceAtLeast(0)
        callFiles[path] = lines
        synchronized(lock) {
            globalFiles[path] = lines
        }
    }

    private fun recordUsage(response: SubagentModelResponse) {
        synchronized(lock) {
            promptTokensTotal += response.promptTokens.coerceAtLeast(0)
            cachedTokensTotal += response.cachedTokens.coerceAtLeast(0)
            completionTokensTotal += response.completionTokens.coerceAtLeast(0)
        }
    }

    private fun beginCall(role: SubagentRole, detail: String) {
        synchronized(lock) {
            runningByRole[role] = (runningByRole[role] ?: 0) + 1
            errorDetailByRole.remove(role)
            progress[role] = SubagentProgress(role, SubagentStatus.RUNNING, detail)
            emitLocked()
        }
    }

    private fun endCall(role: SubagentRole, status: SubagentStatus, detail: String) {
        synchronized(lock) {
            val remaining = ((runningByRole[role] ?: 1) - 1).coerceAtLeast(0)
            runningByRole[role] = remaining
            if (status == SubagentStatus.ERROR) {
                errorDetailByRole[role] = detail
            }
            if (remaining > 0) return
            val error = errorDetailByRole.remove(role)
            val finalStatus = if (error != null) SubagentStatus.ERROR else status
            val finalDetail = error ?: detail
            progress[role] = SubagentProgress(role, finalStatus, finalDetail)
            emitLocked()
        }
    }

    private fun updateDetail(role: SubagentRole, detail: String) {
        synchronized(lock) {
            val current = progress[role] ?: return
            if (current.status != SubagentStatus.RUNNING) return
            progress[role] = current.copy(detail = detail)
            emitLocked()
        }
    }

    /** Вызывается строго под [lock]. */
    private fun emitLocked() {
        if (!started) return
        onUpdate(buildStateLocked())
    }

    /** Вызывается строго под [lock]. */
    private fun buildStateLocked(): SubagentPanelState {
        val elapsedMs = finishedElapsedMs ?: if (started && startedNanos != 0L) {
            ((System.nanoTime() - startedNanos) / 1_000_000L).coerceAtLeast(0L)
        } else {
            0L
        }
        val cacheHitPercent = if (promptTokensTotal > 0) {
            (cachedTokensTotal * 100f / promptTokensTotal).coerceIn(0f, 100f)
        } else {
            0f
        }
        return SubagentPanelState(
            active = started && !finished,
            elapsedMs = elapsedMs,
            promptTokens = promptTokensTotal,
            cachedTokens = cachedTokensTotal,
            cacheHitPercent = cacheHitPercent,
            parallelLimit = parallelism,
            batteryPercent = battery.percent,
            batteryNotice = battery.notice,
            modelId = modelId,
            agents = progress.values.toList(),
            files = globalFiles.map { (path, lines) -> SubagentChangedFile(path, lines) }
        )
    }

    private fun startDetail(role: SubagentRole): String = when (role) {
        SubagentRole.EXPLORE -> "Изучает материалы"
        SubagentRole.CODER -> "Выполняет задачу"
        SubagentRole.REVIEWER -> "Локальная проверка"
    }

    private fun elapsedSince(startNanos: Long): Long =
        ((System.nanoTime() - startNanos) / 1_000_000L).coerceAtLeast(0L)

    private fun errorMessage(e: Exception): String {
        val raw = e.message?.trim().orEmpty()
        return raw.ifBlank { e.javaClass.simpleName.ifBlank { "Неизвестная ошибка" } }
    }

    private fun extractReviewerFiles(call: SubagentCall, globalChanged: List<String>): List<String> {
        val result = linkedSetOf<String>()
        fun normalize(raw: String): String =
            raw.trim().replace('\\', '/').removePrefix("./").trim()

        fun scan(text: String) {
            reviewerFileRegex.findAll(text).forEach { match ->
                val path = normalize(match.value)
                if (path.isNotEmpty()) result += path
            }
        }
        scan(call.task)
        scan(call.context)
        globalChanged.forEach { path ->
            val normalized = normalize(path)
            if (normalized.isNotEmpty()) result += normalized
        }
        return result.toList()
    }

    private fun runLocalValidation(paths: List<String>): ValidationPass {
        val started = System.nanoTime()
        val results = paths.map { path ->
            try {
                val result = localValidator(path)
                if (result.path.isBlank()) result.copy(path = path) else result
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                SyntaxCheckResult(
                    false,
                    path,
                    message = "Ошибка проверки: ${e.message ?: e.javaClass.simpleName}"
                )
            }
        }
        val elapsed = ((System.nanoTime() - started) / 1_000_000L).coerceAtLeast(0L)
        return ValidationPass(results, elapsed)
    }

    private fun syntaxErrorLine(result: SyntaxCheckResult): String {
        val message = result.message.trim()
        if (message.startsWith("line ", ignoreCase = true) ||
            message.startsWith("IndentationError", ignoreCase = true)
        ) {
            return message
        }
        val line = result.line
        return if (line != null && line > 0) {
            "line $line: ${message.ifBlank { "синтаксическая ошибка" }}"
        } else {
            message.ifBlank { "синтаксическая ошибка" }
        }
    }

    private fun extractFencedCode(text: String): String? {
        val match = Regex("""(?s)```[^\n`]*\n(.*?)```""").find(text) ?: return null
        return match.groupValues[1].trimEnd().takeIf { it.isNotBlank() }
    }

    private fun buildCodeFragment(path: String, line: Int?): String {
        val content = fileReader(path) ?: return ""
        if (content.isEmpty()) return ""
        val lines = content.replace("\r\n", "\n").replace('\r', '\n').split("\n")
        if (lines.isEmpty()) return ""
        val center = ((line ?: 1) - 1).coerceIn(0, lines.size - 1)
        val from = (center - 5).coerceAtLeast(0)
        val to = (center + 5).coerceAtMost(lines.size - 1)
        return (from..to).joinToString("\n") { idx -> "${idx + 1}: ${lines[idx]}" }
    }

    private fun filteredTools(names: Set<String>): JSONArray? {
        val all = toolDefinitions ?: return null
        val filtered = JSONArray()
        for (index in 0 until all.length()) {
            val item = all.optJSONObject(index) ?: continue
            val name = item.optJSONObject("function")?.optString("name").orEmpty()
            if (name in names) filtered.put(item)
        }
        return filtered
    }

    private fun compressToolResult(result: String): String {
        val text = result.trim()
        return if (text.length <= TOOL_RESULT_LIMIT) {
            text
        } else {
            text.take(TOOL_RESULT_LIMIT) + "\n… (обрезано, всего ${text.length} символов)"
        }
    }

    companion object {
        const val EXPLORE_MAX_ROUNDS = 4
        const val CODER_MAX_ROUNDS = 8
        const val TOOL_RESULT_LIMIT = 4000
        const val FIX_MAX_TOKENS = 900
        const val FIX_TIMEOUT_MS = 25_000L
        const val MAX_HTTP_RETRIES = 2

        const val REVIEWER_NO_FILES =
            "Reviewer: не найдены файлы для проверки. Вызови reviewer после coder или укажи путь в задаче."

        private val reviewerFileRegex = Regex(
            """[A-Za-z0-9_./\\-]+\.(?:tsx|jsx|kts|json|html|java|txt|css|py|js|ts|kt|md|sh)\b""",
            RegexOption.IGNORE_CASE
        )

        /** Обрезает строку прогресса по границе слова, чтобы заголовки не рвались на полслове. */
        fun compactLine(text: String, maxLength: Int): String {
            val clean = text.replace(Regex("""\s+"""), " ").trim()
            if (clean.length <= maxLength) return clean
            val cut = clean.take(maxLength)
            val lastSpace = cut.lastIndexOf(' ')
            val base = if (lastSpace > maxLength / 2) cut.substring(0, lastSpace) else cut
            return base.trimEnd(' ', ',', ';', ':', '.', '-') + "…"
        }
    }
}
