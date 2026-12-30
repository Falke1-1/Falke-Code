package com.example.subq_code

import com.example.subq_code.data.BatterySnapshot
import com.example.subq_code.data.SubagentCall
import com.example.subq_code.data.SubagentCallResult
import com.example.subq_code.data.SubagentChangedFile
import com.example.subq_code.data.SubagentModelGateway
import com.example.subq_code.data.SubagentModelRequest
import com.example.subq_code.data.SubagentModelResponse
import com.example.subq_code.data.SubagentPanelState
import com.example.subq_code.data.SubagentPrompts
import com.example.subq_code.data.SubagentRole
import com.example.subq_code.data.SubagentRuntime
import com.example.subq_code.data.SubagentStatus
import com.example.subq_code.data.SubagentToolCall
import com.example.subq_code.data.SyntaxCheckResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger

/** Проверки рантайма субагентов: параллелизм, батарея, Reviewer/Fixing, отмена хода. */
class SubagentRuntimeTest {

    private class FakeGateway(
        private val handler: suspend (SubagentModelRequest) -> SubagentModelResponse
    ) : SubagentModelGateway {
        val requests: MutableList<SubagentModelRequest> = Collections.synchronizedList(ArrayList())
        override suspend fun complete(request: SubagentModelRequest): SubagentModelResponse {
            requests += request
            return handler(request)
        }
    }

    private fun toolDefinition(name: String): JSONObject = JSONObject().apply {
        put("type", "function")
        put(
            "function",
            JSONObject().apply {
                put("name", name)
                put("description", name)
                put("parameters", JSONObject().put("type", "object"))
            }
        )
    }

    private fun toolDefinitions(vararg names: String): JSONArray = JSONArray().apply {
        names.forEach { put(toolDefinition(it)) }
    }

    private fun SubagentPanelState.agent(role: SubagentRole) = agents.first { it.role == role }

    @Test
    fun parallelRunAggregatesUsageAndPanelState() = runBlocking {
        val active = AtomicInteger(0)
        val maxActive = AtomicInteger(0)
        val gateway = FakeGateway { request ->
            val now = active.incrementAndGet()
            maxActive.accumulateAndGet(now) { a, b -> maxOf(a, b) }
            delay(80)
            active.decrementAndGet()
            SubagentModelResponse(
                content = "Сводка ${request.role.id}",
                promptTokens = 100,
                cachedTokens = 40,
                completionTokens = 10
            )
        }
        val updates: MutableList<SubagentPanelState> = Collections.synchronizedList(ArrayList())
        val runtime = SubagentRuntime(
            gateway = gateway,
            modelId = "subq-savant-1.5",
            toolRunner = { _, _ -> "ok" },
            battery = BatterySnapshot(percent = 80, powerSaveMode = false),
            onUpdate = { updates += it }
        )

        val calls = listOf(
            SubagentCall(SubagentRole.EXPLORE, "найди A"),
            SubagentCall(SubagentRole.EXPLORE, "найди B"),
            SubagentCall(SubagentRole.CODER, "поправь C")
        )
        val results = runtime.run(calls)
        assertEquals(3, results.size)
        assertTrue(results.all { it.ok })
        assertEquals(1, results.count { it.role == SubagentRole.CODER })
        assertEquals(2, results.count { it.role == SubagentRole.EXPLORE })
        assertEquals(3, maxActive.get())
        assertTrue("Панель должна быть активна во время run", updates.any { it.active })
        assertTrue(updates.all { it.modelId == "subq-savant-1.5" })
        assertTrue(updates.all { it.parallelLimit == 3 })

        runtime.finishTurn(cancelled = false)
        val last = updates.last()
        assertFalse(last.active)
        assertEquals(300, last.promptTokens)
        assertEquals(120, last.cachedTokens)
        assertEquals(40f, last.cacheHitPercent, 0.01f)
        assertEquals(2, last.agents.count { it.status == SubagentStatus.DONE })
        assertEquals(SubagentStatus.DONE, last.agent(SubagentRole.EXPLORE).status)
        assertEquals("Сводка explore", last.agent(SubagentRole.EXPLORE).detail)
        assertEquals("Сводка coder", last.agent(SubagentRole.CODER).detail)
        assertEquals(SubagentStatus.WAITING, last.agent(SubagentRole.REVIEWER).status)
        assertTrue(last.elapsedMs >= 0L)
    }

    @Test
    fun lowBatteryAndPowerSaveForceSequentialRun() = runBlocking {
        fun runWith(battery: BatterySnapshot): Int {
            val active = AtomicInteger(0)
            val maxActive = AtomicInteger(0)
            val gateway = FakeGateway {
                val now = active.incrementAndGet()
                maxActive.accumulateAndGet(now) { a, b -> maxOf(a, b) }
                delay(40)
                active.decrementAndGet()
                SubagentModelResponse(content = "готово")
            }
            val runtime = SubagentRuntime(
                gateway = gateway,
                modelId = "m",
                toolRunner = { _, _ -> "ok" },
                battery = battery
            )
            runBlocking {
                runtime.run(
                    listOf(
                        SubagentCall(SubagentRole.EXPLORE, "a"),
                        SubagentCall(SubagentRole.EXPLORE, "b"),
                        SubagentCall(SubagentRole.CODER, "c")
                    )
                )
            }
            return maxActive.get()
        }

        assertEquals(1, runWith(BatterySnapshot(percent = 10, powerSaveMode = false)))
        assertEquals(1, runWith(BatterySnapshot(percent = 90, powerSaveMode = true)))
        assertEquals(3, runWith(BatterySnapshot(percent = 50, powerSaveMode = false)))

        val notices = mutableListOf<SubagentPanelState>()
        val runtime = SubagentRuntime(
            gateway = FakeGateway { SubagentModelResponse(content = "ok") },
            modelId = "m",
            toolRunner = { _, _ -> "ok" },
            battery = BatterySnapshot(percent = 12, powerSaveMode = false),
            onUpdate = { notices += it }
        )
        runtime.run(listOf(SubagentCall(SubagentRole.EXPLORE, "a")))
        runtime.finishTurn(false)
        assertEquals(1, notices.last().parallelLimit)
        assertEquals(12, notices.last().batteryPercent)
        assertTrue(notices.last().batteryNotice.orEmpty().contains("12%"))
    }

    @Test
    fun coderRecordsChangedFilesCompressesToolResultAndUsesRoleRequest() = runBlocking {
        val longResult = "Записан файл src/Hello.kt\n" + "x".repeat(5000)
        val toolCalls = Collections.synchronizedList(ArrayList<Pair<String, String>>())
        val gateway = FakeGateway { request ->
            if (request.messages.length() == 2) {
                SubagentModelResponse(
                    content = "Создаю файл",
                    toolCalls = listOf(
                        SubagentToolCall(
                            id = "call_1",
                            name = "write_file",
                            arguments = JSONObject()
                                .put("path", "./src/Hello.kt")
                                .put("content", "fun hello() {}")
                                .toString()
                        )
                    ),
                    promptTokens = 50,
                    cachedTokens = 10,
                    completionTokens = 5
                )
            } else {
                SubagentModelResponse(
                    content = "<tool_call>мусор</tool_call>Готово: создан файл src/Hello.kt",
                    promptTokens = 30,
                    cachedTokens = 0,
                    completionTokens = 7
                )
            }
        }
        val runtime = SubagentRuntime(
            gateway = gateway,
            modelId = "deepseek-v4",
            toolRunner = { name, arguments ->
                toolCalls += name to arguments
                longResult
            },
            battery = BatterySnapshot(percent = 80, powerSaveMode = false),
            projectName = "Falke Code",
            toolDefinitions = toolDefinitions("read_file", "write_file", "web_search"),
            lineCountProvider = { 12 }
        )

        val result = runtime.run(
            listOf(SubagentCall(SubagentRole.CODER, "создай файл приветствия", "контекст"))
        ).single()
        assertTrue(result.ok)
        assertEquals("Готово: создан файл src/Hello.kt", result.summary)
        assertEquals(listOf(SubagentChangedFile("src/Hello.kt", 12)), result.files)
        assertEquals(1, toolCalls.size)
        assertEquals("write_file", toolCalls.single().first)

        assertEquals(2, gateway.requests.size)
        val first = gateway.requests[0]
        assertEquals(SubagentRole.CODER, first.role)
        assertEquals("deepseek-v4", first.model)
        assertEquals("medium", first.reasoningEffort)
        assertEquals("falke-subagent-coder", first.promptCacheKey)
        assertNull(first.maxTokens)
        val toolNames = (0 until first.tools!!.length()).map {
            first.tools!!.getJSONObject(it).getJSONObject("function").getString("name")
        }
        assertEquals(setOf("read_file", "write_file"), toolNames.toSet())
        val systemMessage = first.messages.getJSONObject(0).getString("content")
        assertTrue(systemMessage.startsWith(SubagentPrompts.CODER_PROMPT))
        assertTrue(systemMessage.contains("АКТУАЛЬНАЯ ДАТА И ГОД"))
        val userMessage = first.messages.getJSONObject(1).getString("content")
        assertTrue(userMessage.contains("Falke Code"))
        assertTrue(userMessage.contains("создай файл приветствия"))
        assertTrue(userMessage.contains("контекст"))

        val second = gateway.requests[1]
        assertEquals("falke-subagent-coder", second.promptCacheKey)
        val toolMessage = (0 until second.messages.length())
            .map { second.messages.getJSONObject(it) }
            .first { it.getString("role") == "tool" }
        val compressed = toolMessage.getString("content")
        assertTrue(compressed.length < longResult.length)
        assertTrue(compressed.contains("обрезано"))
        assertEquals(SubagentRuntime.TOOL_RESULT_LIMIT, compressed.substringBefore("\n…").length)
    }

    @Test
    fun exploreStopsAfterMaxRoundsAndAsksSummaryWithoutTools() = runBlocking {
        val gateway = FakeGateway { request ->
            val hasToolResult = (0 until request.messages.length()).any {
                request.messages.getJSONObject(it).optString("role") == "tool"
            }
            if (request.tools != null) {
                SubagentModelResponse(
                    content = "шаг",
                    toolCalls = listOf(SubagentToolCall("id", "read_file", """{"path":"src/A.kt"}"""))
                )
            } else {
                assertTrue(hasToolResult)
                SubagentModelResponse(content = "Итог разведки")
            }
        }
        val runtime = SubagentRuntime(
            gateway = gateway,
            modelId = "m",
            toolRunner = { _, _ -> "ok" },
            battery = BatterySnapshot(percent = 80, powerSaveMode = false),
            toolDefinitions = toolDefinitions("read_file", "list_files", "write_file")
        )
        val result = runtime.run(listOf(SubagentCall(SubagentRole.EXPLORE, "изучи"))).single()
        assertTrue(result.ok)
        assertEquals("Итог разведки", result.summary)
        assertEquals(SubagentRuntime.EXPLORE_MAX_ROUNDS + 1, gateway.requests.size)
        assertTrue(gateway.requests.take(SubagentRuntime.EXPLORE_MAX_ROUNDS).all { it.tools != null })
        val tail = gateway.requests.last()
        assertNull(tail.tools)
        assertEquals("low", tail.reasoningEffort)
        assertEquals("falke-subagent-explore", tail.promptCacheKey)
        assertNull(tail.maxTokens)
        val exploreTools = gateway.requests.first().tools!!
        val names = (0 until exploreTools.length()).map {
            exploreTools.getJSONObject(it).getJSONObject("function").getString("name")
        }
        assertEquals(setOf("read_file", "list_files"), names.toSet())
        assertEquals(SubagentRuntime.CODER_MAX_ROUNDS, 8)
    }

    @Test
    fun reviewerWithoutFilesReturnsExactErrorWithoutLlm() = runBlocking {
        val gateway = FakeGateway { error("LLM не должен вызываться") }
        var validated = false
        val updates = mutableListOf<SubagentPanelState>()
        val runtime = SubagentRuntime(
            gateway = gateway,
            modelId = "m",
            toolRunner = { _, _ -> "ok" },
            localValidator = {
                validated = true
                SyntaxCheckResult(true, it)
            },
            onUpdate = { updates += it }
        )
        val result = runtime.run(
            listOf(SubagentCall(SubagentRole.REVIEWER, "Проверь всё внимательно", "без файлов"))
        ).single()
        runtime.finishTurn(false)
        assertFalse(result.ok)
        assertEquals(
            "Reviewer: не найдены файлы для проверки. Вызови reviewer после coder или укажи путь в задаче.",
            result.error
        )
        assertEquals("", result.summary)
        assertEquals("Нет файлов", updates.last().agent(SubagentRole.REVIEWER).detail)
        assertEquals(SubagentStatus.ERROR, updates.last().agent(SubagentRole.REVIEWER).status)
        assertFalse(validated)
        assertTrue(gateway.requests.isEmpty())
    }

    @Test
    fun reviewerLocalOkSkipsLlmAndExtractsPaths() = runBlocking {
        val gateway = FakeGateway { error("LLM не должен вызываться") }
        val validated = mutableListOf<String>()
        val updates = mutableListOf<SubagentPanelState>()
        val runtime = SubagentRuntime(
            gateway = gateway,
            modelId = "m",
            toolRunner = { _, _ -> "ok" },
            localValidator = { path ->
                validated += path
                SyntaxCheckResult(true, path)
            },
            onUpdate = { updates += it }
        )
        val result = runtime.run(
            listOf(
                SubagentCall(
                    SubagentRole.REVIEWER,
                    "Проверь ./src/Main.kt и docs\\README.md",
                    "контекст: src\\Util.kt"
                )
            )
        ).single()
        runtime.finishTurn(false)
        assertTrue(result.ok)
        assertTrue(result.summary.startsWith("Локальная проверка: OK ("))
        assertTrue(result.summary.endsWith(" мс)"))
        assertEquals(listOf("src/Main.kt", "docs/README.md", "src/Util.kt"), validated)
        val last = updates.last()
        assertFalse(last.active)
        val reviewer = last.agent(SubagentRole.REVIEWER)
        assertEquals(SubagentStatus.DONE, reviewer.status)
        assertTrue(reviewer.detail.startsWith("OK · "))
        assertTrue(gateway.requests.isEmpty())
    }

    @Test
    fun reviewerFixFlowUsesOneLlmCallWithLimit900AndLowEffort() = runBlocking {
        val gateway = FakeGateway { request ->
            assertEquals(SubagentRole.REVIEWER, request.role)
            assertEquals(SubagentRuntime.FIX_MAX_TOKENS, request.maxTokens)
            assertEquals("low", request.reasoningEffort)
            assertEquals("falke-subagent-reviewer", request.promptCacheKey)
            val system = request.messages.getJSONObject(0).getString("content")
            assertTrue(system.startsWith(SubagentPrompts.REVIEWER_FIX_PROMPT))
            assertTrue(system.contains("АКТУАЛЬНАЯ ДАТА И ГОД"))
            val user = request.messages.getJSONObject(1).getString("content")
            assertTrue(user.contains("src/Main.kt"))
            assertTrue(user.contains("line 2"))
            assertTrue(user.contains("1: fun main() {"))
            assertNotNull(request.tools)
            SubagentModelResponse(
                content = "Исправляю",
                toolCalls = listOf(
                    SubagentToolCall(
                        id = "fix_1",
                        name = "write_file",
                        arguments = JSONObject()
                            .put("path", "src/Main.kt")
                            .put("content", "fun main() {}")
                            .toString()
                    )
                ),
                promptTokens = 200,
                cachedTokens = 100,
                completionTokens = 20
            )
        }
        val validatedPaths = mutableListOf<List<String>>()
        val currentValidation = mutableListOf<String>()
        val validationCalls = mutableListOf<String>()
        val toolCalls = mutableListOf<String>()
        val updates = Collections.synchronizedList(ArrayList<SubagentPanelState>())
        val runtime = SubagentRuntime(
            gateway = gateway,
            modelId = "m",
            toolRunner = { name, _ ->
                toolCalls += name
                "Записан файл src/Main.kt"
            },
            toolDefinitions = toolDefinitions("read_file", "write_file", "edit_file", "web_search"),
            onUpdate = { updates += it },
            lineCountProvider = { 1 },
            localValidator = { path ->
                validationCalls += path
                if (validationCalls.size == 1) {
                    SyntaxCheckResult(false, path, line = 2, message = "line 2: незакрытая скобка")
                } else {
                    currentValidation += path
                    SyntaxCheckResult(true, path)
                }
            },
            fileReader = { path ->
                if (path == "src/Main.kt") "fun main() {\n  broken\n}" else null
            }
        )
        val result = runtime.run(listOf(SubagentCall(SubagentRole.REVIEWER, "Проверь src/Main.kt"))).single()
        runtime.finishTurn(false)
        assertTrue(result.ok)
        assertTrue(result.summary.startsWith("Локальная проверка: OK после Fixing ("))
        assertTrue(result.summary.endsWith(" мс)"))
        assertEquals(1, gateway.requests.size)
        assertEquals(1, toolCalls.size)
        assertEquals("write_file", toolCalls.single())
        assertEquals(listOf("src/Main.kt", "src/Main.kt"), validationCalls)
        assertEquals(listOf("src/Main.kt"), currentValidation)
        assertEquals(listOf(SubagentChangedFile("src/Main.kt", 1)), result.files)
        val fixUpdates = updates.filter {
            it.agent(SubagentRole.REVIEWER).detail.startsWith("Fixing: ")
        }
        assertTrue(fixUpdates.isNotEmpty())
        assertTrue(fixUpdates.last().agent(SubagentRole.REVIEWER).detail.contains("line 2"))
        val last = updates.last()
        assertFalse(last.active)
        assertEquals(SubagentStatus.DONE, last.agent(SubagentRole.REVIEWER).status)
        assertTrue(last.agent(SubagentRole.REVIEWER).detail.startsWith("OK · "))
        assertEquals(200, last.promptTokens)
        assertEquals(100, last.cachedTokens)
        assertEquals(50f, last.cacheHitPercent, 0.01f)
        assertEquals(SubagentRuntime.FIX_TIMEOUT_MS, 25_000L)
    }

    @Test
    fun reviewerRemainingErrorsFailWithoutSecondLlmCall() = runBlocking {
        val gateway = FakeGateway {
            SubagentModelResponse(
                content = "Не могу исправить",
                toolCalls = listOf(
                    SubagentToolCall(
                        id = "fix_1",
                        name = "edit_file",
                        arguments = JSONObject().put("path", "src/Main.kt").put("old", "a").put("new", "b").toString()
                    )
                )
            )
        }
        var validations = 0
        val updates = mutableListOf<SubagentPanelState>()
        val runtime = SubagentRuntime(
            gateway = gateway,
            modelId = "m",
            toolRunner = { _, _ -> "Файл не изменён: строка не найдена" },
            localValidator = { path ->
                validations++
                SyntaxCheckResult(false, path, line = 3, message = "line 3: всё ещё сломано")
            },
            onUpdate = { updates += it }
        )
        val result = runtime.run(listOf(SubagentCall(SubagentRole.REVIEWER, "Проверь src/Main.kt"))).single()
        runtime.finishTurn(false)
        assertFalse(result.ok)
        assertEquals("Локальная проверка: остались ошибки (1)", result.summary)
        assertTrue(result.error.orEmpty().startsWith("Локальная проверка: остались ошибки (1):"))
        assertTrue(result.error.orEmpty().contains("line 3"))
        assertEquals(1, gateway.requests.size)
        assertEquals(2, validations)
        val reviewer = updates.last().agent(SubagentRole.REVIEWER)
        assertEquals(SubagentStatus.ERROR, reviewer.status)
        assertEquals("Осталось ошибок: 1", reviewer.detail)
    }

    @Test
    fun reviewerUsesGlobalFilesFromPreviousCoderRun() = runBlocking {
        val gateway = FakeGateway { request ->
            if (request.role == SubagentRole.CODER) {
                if ((0 until request.messages.length()).any {
                        request.messages.getJSONObject(it).optString("role") == "tool"
                    }
                ) {
                    SubagentModelResponse(content = "Файл создан")
                } else {
                    SubagentModelResponse(
                        content = "",
                        toolCalls = listOf(
                            SubagentToolCall(
                                id = "w1",
                                name = "write_file",
                                arguments = JSONObject().put("path", "src/App.kt").put("content", "fun app() {}").toString()
                            )
                        )
                    )
                }
            } else {
                error("Reviewer не должен звать LLM при успешной локальной проверке")
            }
        }
        val validatedPaths = mutableListOf<String>()
        val runtime = SubagentRuntime(
            gateway = gateway,
            modelId = "m",
            toolRunner = { _, _ -> "Записан файл src/App.kt" },
            battery = BatterySnapshot(percent = 80, powerSaveMode = false),
            lineCountProvider = { 3 },
            localValidator = { path ->
                validatedPaths += path
                SyntaxCheckResult(true, path)
            }
        )
        val coderResult = runtime.run(listOf(SubagentCall(SubagentRole.CODER, "создай файл"))).single()
        assertTrue(coderResult.ok)
        assertEquals(listOf(SubagentChangedFile("src/App.kt", 3)), coderResult.files)
        val reviewerResult = runtime.run(
            listOf(SubagentCall(SubagentRole.REVIEWER, "Проверь изменения после coder"))
        ).single()
        assertTrue(reviewerResult.ok)
        assertEquals(listOf("src/App.kt"), validatedPaths)
        assertTrue(reviewerResult.files.isEmpty())
    }

    @Test
    fun finishTurnMarksRunningStoppedFreezesElapsedAndIsIdempotent() = runBlocking {
        val gate = CompletableDeferred<SubagentModelResponse>()
        val startedSignal = CompletableDeferred<Unit>()
        val updates: MutableList<SubagentPanelState> = Collections.synchronizedList(ArrayList())
        val runtime = SubagentRuntime(
            gateway = FakeGateway { gate.await() },
            modelId = "m",
            toolRunner = { _, _ -> "ok" },
            onUpdate = { state ->
                updates += state
                if (state.agents.any { it.role == SubagentRole.EXPLORE && it.status == SubagentStatus.RUNNING }) {
                    startedSignal.complete(Unit)
                }
            }
        )
        val job = launch(Dispatchers.Default) {
            runtime.run(listOf(SubagentCall(SubagentRole.EXPLORE, "долгая задача")))
        }
        withTimeout(5_000) { startedSignal.await() }
        runtime.finishTurn(cancelled = true)
        val afterCancel = updates.last()
        assertFalse(afterCancel.active)
        val explore = afterCancel.agent(SubagentRole.EXPLORE)
        assertEquals(SubagentStatus.ERROR, explore.status)
        assertEquals("Остановлено", explore.detail)
        val frozenElapsed = afterCancel.elapsedMs
        assertTrue(frozenElapsed >= 0L)

        val countBefore = updates.size
        runtime.finishTurn(cancelled = false)
        assertEquals(countBefore, updates.size)

        job.cancelAndJoin()
        assertEquals("Состояние после отмены корутины не должно меняться", countBefore, updates.size)
        assertEquals(frozenElapsed, updates.last().elapsedMs)
    }

    @Test
    fun finishTurnWithoutRunDoesNotEmit() {
        val updates = mutableListOf<SubagentPanelState>()
        val runtime = SubagentRuntime(
            gateway = FakeGateway { SubagentModelResponse(content = "ok") },
            modelId = "m",
            toolRunner = { _, _ -> "ok" },
            onUpdate = { updates += it }
        )
        runtime.finishTurn(cancelled = true)
        runtime.finishTurn(cancelled = false)
        assertTrue(updates.isEmpty())
    }

    @Test
    fun toolRunnerExceptionIsCapturedAsToolError() = runBlocking {
        val gateway = FakeGateway { request ->
            val hasTool = (0 until request.messages.length()).any {
                request.messages.getJSONObject(it).optString("role") == "tool"
            }
            if (hasTool) {
                val toolContent = (0 until request.messages.length())
                    .map { request.messages.getJSONObject(it) }
                    .first { it.optString("role") == "tool" }
                    .getString("content")
                assertTrue(toolContent.startsWith("Ошибка инструмента read_file:"))
                SubagentModelResponse(content = "Не удалось прочитать файл")
            } else {
                SubagentModelResponse(
                    content = "",
                    toolCalls = listOf(SubagentToolCall("t1", "read_file", """{"path":"нет.kt"}"""))
                )
            }
        }
        val runtime = SubagentRuntime(
            gateway = gateway,
            modelId = "m",
            toolRunner = { _, _ -> throw IllegalStateException("нет доступа") }
        )
        val result = runtime.run(listOf(SubagentCall(SubagentRole.EXPLORE, "прочитай файл"))).single()
        assertTrue(result.ok)
        assertEquals("Не удалось прочитать файл", result.summary)
    }

    @Test
    fun runEmptyCallsReturnsEmptyWithoutPanelEmission() = runBlocking {
        val updates = mutableListOf<SubagentPanelState>()
        val runtime = SubagentRuntime(
            gateway = FakeGateway { SubagentModelResponse(content = "ok") },
            modelId = "m",
            toolRunner = { _, _ -> "ok" },
            onUpdate = { updates += it }
        )
        val results: List<SubagentCallResult> = runtime.run(emptyList())
        assertTrue(results.isEmpty())
        runtime.finishTurn(false)
        assertTrue(updates.isEmpty())
    }
}
