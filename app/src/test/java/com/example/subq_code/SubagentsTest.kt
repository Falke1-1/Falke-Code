package com.example.subq_code

import com.example.subq_code.data.BatteryPolicy
import com.example.subq_code.data.BatterySnapshot
import com.example.subq_code.data.SubagentAnimationPolicy
import com.example.subq_code.data.SubagentOutputSanitizer
import com.example.subq_code.data.SubagentRole
import com.example.subq_code.data.SubagentStatus
import com.example.subq_code.data.SubagentTool
import com.example.subq_code.data.SubagentToolSets
import com.example.subq_code.data.russianLinesWord
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Чистые JVM-проверки инструмента spawn_subagent, ролей, батареи и санитайзера. */
class SubagentsTest {

    @Test
    fun roleFromIdSupportsGeneralAliasAndRejectsUnknown() {
        assertEquals(SubagentRole.EXPLORE, SubagentRole.fromId("explore"))
        assertEquals(SubagentRole.EXPLORE, SubagentRole.fromId(" EXPLORE "))
        assertEquals(SubagentRole.CODER, SubagentRole.fromId("coder"))
        assertEquals(SubagentRole.CODER, SubagentRole.fromId("GENERAL"))
        assertEquals(SubagentRole.REVIEWER, SubagentRole.fromId("reviewer"))
        assertNull(SubagentRole.fromId("architect"))
        assertNull(SubagentRole.fromId(""))
        assertNull(SubagentRole.fromId(null))
    }

    @Test
    fun toolDefinitionExposesNameAndRoles() {
        val def = SubagentTool.definition()
        val fn = def.getJSONObject("function")
        assertEquals("spawn_subagent", fn.getString("name"))
        val props = fn.getJSONObject("parameters").getJSONObject("properties")
        val enum = props.getJSONObject("agent").getJSONArray("enum")
        val roles = (0 until enum.length()).map { enum.getString(it) }
        assertEquals(listOf("explore", "coder", "reviewer"), roles)
        assertEquals("array", props.getJSONObject("subagents").getString("type"))
        assertTrue(fn.getString("description").contains("параллельно"))
    }

    @Test
    fun parseSingleCallTrimsAndTruncates() {
        val longTask = "  " + "a".repeat(SubagentTool.MAX_TASK_CHARS + 120) + "  "
        val longContext = "  " + "b".repeat(SubagentTool.MAX_CONTEXT_CHARS + 80) + "  "
        val json = JSONObject().apply {
            put("agent", " general ")
            put("task", longTask)
            put("context", longContext)
        }.toString()
        val calls = SubagentTool.parse(json)
        assertEquals(1, calls.size)
        val call = calls.single()
        assertEquals(SubagentRole.CODER, call.role)
        assertEquals(SubagentTool.MAX_TASK_CHARS, call.task.length)
        assertEquals(SubagentTool.MAX_CONTEXT_CHARS, call.context.length)
        assertFalse(call.task.startsWith(" "))
        assertFalse(call.context.startsWith(" "))
    }

    @Test
    fun parseBatchIgnoresTopLevelFields() {
        val json = JSONObject().apply {
            put("agent", "explore")
            put("task", "верхняя задача игнорируется")
            put(
                "subagents",
                org.json.JSONArray()
                    .put(JSONObject().put("agent", "explore").put("task", " найти API ").put("context", " контекст "))
                    .put(JSONObject().put("agent", "coder").put("task", " поправить файл "))
                    .put(JSONObject().put("agent", "reviewer").put("task", " проверить src/Main.kt "))
            )
        }.toString()
        val calls = SubagentTool.parse(json)
        assertEquals(3, calls.size)
        assertEquals(SubagentRole.EXPLORE, calls[0].role)
        assertEquals("найти API", calls[0].task)
        assertEquals("контекст", calls[0].context)
        assertEquals(SubagentRole.CODER, calls[1].role)
        assertEquals("поправить файл", calls[1].task)
        assertEquals(SubagentRole.REVIEWER, calls[2].role)
        assertEquals("проверить src/Main.kt", calls[2].task)
    }

    @Test
    fun parseRejectsInvalidArgumentsWithRussianErrors() {
        fun assertBad(arguments: String, expectedPart: String) {
            val error = runCatching { SubagentTool.parse(arguments) }.exceptionOrNull()
            assertTrue("Ожидалась ошибка для $arguments", error is IllegalArgumentException)
            val message = error?.message.orEmpty()
            assertTrue("Сообщение без префикса: $message", message.startsWith("spawn_subagent:"))
            assertTrue("Сообщение «$message» не содержит «$expectedPart»", message.contains(expectedPart))
        }
        assertBad("   ", "пустые аргументы")
        assertBad("{bad json", "некорректный JSON")
        assertBad("{}", "укажи agent и task")
        assertBad("""{"agent":"coder"}""", "пустая задача task")
        assertBad("""{"task":"без роли"}""", "не указана роль agent")
        assertBad("""{"agent":"architect","task":"x"}""", "неизвестная роль")
        assertBad("""{"subagents":[]}""", "пустой список subagents")
        assertBad("""{"subagents":[1]}""", "элемент subagents #1 должен быть объектом")
        assertBad("""{"subagents":[{"agent":"explore"}]}""", "subagents #1: пустая задача task")
        assertBad("""{"subagents":[{"agent":"nope","task":"x"}]}""", "subagents #1: неизвестная роль")
    }

    @Test
    fun batteryPolicyParallelismAndNotices() {
        assertEquals(3, BatteryPolicy.MAX)
        assertEquals(15, BatteryPolicy.LOW)
        assertEquals(1, BatteryPolicy.LOW_POWER)
        assertEquals(BatteryPolicy.MAX, BatteryPolicy.MAX_PARALLELISM)
        assertEquals(BatteryPolicy.LOW, BatteryPolicy.LOW_BATTERY_PERCENT)
        assertEquals(BatteryPolicy.LOW_POWER, BatteryPolicy.LOW_POWER_PARALLELISM)

        assertEquals(3, BatteryPolicy.parallelism(80, false))
        assertEquals(3, BatteryPolicy.parallelism(15, false))
        assertEquals(1, BatteryPolicy.parallelism(14, false))
        assertEquals(1, BatteryPolicy.parallelism(0, false))
        assertEquals(3, BatteryPolicy.parallelism(-1, false))
        assertEquals(1, BatteryPolicy.parallelism(90, true))
        assertEquals(1, BatteryPolicy.parallelism(5, true))

        assertNull(BatteryPolicy.notice(15, false))
        assertNull(BatteryPolicy.notice(-1, false))
        assertEquals(
            "Заряд 14% (меньше 15%): параллелизм снижен до 1 воркера",
            BatteryPolicy.notice(14, false)
        )
        assertEquals(
            "Энергосбережение включено: параллелизм снижен до 1 воркера",
            BatteryPolicy.notice(90, true)
        )
        assertEquals(
            "Энергосбережение включено, заряд 10%: параллелизм снижен до 1 воркера",
            BatteryPolicy.notice(10, true)
        )
    }

    @Test
    fun batterySnapshotDelegatesToPolicy() {
        val low = BatterySnapshot(percent = 10, powerSaveMode = false)
        assertTrue(low.lowBattery)
        assertEquals(1, low.parallelism)
        assertTrue(low.notice.orEmpty().contains("10%"))
        val ok = BatterySnapshot(percent = 50, powerSaveMode = false)
        assertFalse(ok.lowBattery)
        assertEquals(3, ok.parallelism)
        assertNull(ok.notice)
    }

    @Test
    fun animationPolicyRequiresActiveRunningAndAbove20Percent() {
        assertFalse(SubagentAnimationPolicy.shouldAnimate(SubagentStatus.RUNNING, 20, true))
        assertTrue(SubagentAnimationPolicy.shouldAnimate(SubagentStatus.RUNNING, 21, true))
        assertTrue(SubagentAnimationPolicy.shouldAnimate(SubagentStatus.RUNNING, 80, true))
        assertFalse(SubagentAnimationPolicy.shouldAnimate(SubagentStatus.RUNNING, -1, true))
        assertFalse(SubagentAnimationPolicy.shouldAnimate(SubagentStatus.RUNNING, 80, false))
        assertFalse(SubagentAnimationPolicy.shouldAnimate(SubagentStatus.DONE, 80, true))
        assertFalse(SubagentAnimationPolicy.shouldAnimate(SubagentStatus.ERROR, 80, true))
        assertFalse(SubagentAnimationPolicy.shouldAnimate(SubagentStatus.WAITING, 80, true))
    }

    @Test
    fun sanitizerStripsToolMarkupAndExtraBlankLines() {
        val raw = "Начало\r\n\r\n\r\n<｜DSML｜tool_calls>служебное</｜DSML｜tool_calls>" +
            "<tool_call>{\"name\":\"read_file\"}</tool_call>конец</invoke>"
        val clean = SubagentOutputSanitizer.clean(raw)
        assertEquals("Начало\n\nконец", clean)
        assertEquals("обычный текст", SubagentOutputSanitizer.clean("  обычный текст  "))
    }

    @Test
    fun russianLinesWordDeclension() {
        assertEquals("строка", russianLinesWord(1))
        assertEquals("строки", russianLinesWord(2))
        assertEquals("строки", russianLinesWord(4))
        assertEquals("строк", russianLinesWord(5))
        assertEquals("строк", russianLinesWord(11))
        assertEquals("строк", russianLinesWord(12))
        assertEquals("строк", russianLinesWord(14))
        assertEquals("строка", russianLinesWord(21))
        assertEquals("строки", russianLinesWord(22))
        assertEquals("строк", russianLinesWord(25))
        assertEquals("строка", russianLinesWord(101))
    }

    @Test
    fun toolSetsMatchRoles() {
        val explore = SubagentToolSets.forRole(SubagentRole.EXPLORE)
        assertTrue(explore.containsAll(listOf("read_file", "list_files", "search_text", "web_search", "fetch_url")))
        assertFalse(explore.contains("write_file"))
        assertFalse(explore.contains("edit_file"))
        assertFalse(explore.contains("run_shell"))

        val coder = SubagentToolSets.forRole(SubagentRole.CODER)
        assertTrue(coder.containsAll(listOf("read_file", "write_file", "edit_file", "list_files", "search_text", "run_shell")))
        assertFalse(coder.contains("web_search"))
        assertFalse(coder.contains("fetch_url"))

        val reviewer = SubagentToolSets.forRole(SubagentRole.REVIEWER)
        assertTrue(reviewer.containsAll(listOf("read_file", "write_file", "edit_file", "list_files", "search_text", "run_shell")))
        assertFalse(reviewer.contains("web_search"))
    }
}
