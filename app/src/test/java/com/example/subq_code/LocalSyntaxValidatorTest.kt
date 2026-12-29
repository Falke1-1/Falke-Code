package com.example.subq_code

import com.example.subq_code.data.LocalSyntaxValidator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Локальный валидатор синтаксиса: 0.1 сек, без сети и без LLM. */
class LocalSyntaxValidatorTest {

    @Test
    fun validPythonCalculatorPasses() {
        val code = """
            # Калькулятор
            def calculate(a, b, op):
                if op == "+":
                    return a + b
                elif op == "-":
                    return a - b
                # Скобки и двоеточия в строках не ломают проверку
                label = "результат: (ok)"
                data = [
                    1,
                    2,
                ]
                return None

            def main():
                print("Введите выражение")

            if __name__ == "__main__":
                main()
        """.trimIndent()
        val result = LocalSyntaxValidator.validate("calculator.py", code)
        assertTrue(result.ok)
        assertTrue(result.message.isEmpty())
        assertTrue(result.elapsedMs >= 0L)
    }

    @Test
    fun unclosedBracketReportsLineAndMessage() {
        val code = "def area(r):\n    return (3.14 * r * r\n"
        val result = LocalSyntaxValidator.validate("calc.py", code)
        assertFalse(result.ok)
        assertEquals(2, result.line)
        assertTrue(result.message.contains("незакрытая скобка '('"))
    }

    @Test
    fun unexpectedClosingBracketIsReported() {
        val code = "x = (1 + 2))\n"
        val result = LocalSyntaxValidator.validate("calc.py", code)
        assertFalse(result.ok)
        assertEquals(1, result.line)
        assertTrue(result.message.contains("непревзойдённая закрывающая скобка ')'"))
    }

    @Test
    fun unclosedStringIsReported() {
        val code = "print(\"hello)\n"
        val result = LocalSyntaxValidator.validate("calc.py", code)
        assertFalse(result.ok)
        assertNotNull(result.line)
        assertTrue(result.message.contains("незакрытая строка"))
    }

    @Test
    fun unclosedTripleQuotesAreReported() {
        val code = "text = \"\"\"начало\nбез конца\n"
        val result = LocalSyntaxValidator.validate("calc.py", code)
        assertFalse(result.ok)
        assertEquals(1, result.line)
        assertTrue(result.message.contains("незакрытая строка"))
    }

    @Test
    fun missingIndentedBlockAfterDefIsReported() {
        val code = "def foo():\nprint(1)\n"
        val result = LocalSyntaxValidator.validate("calc.py", code)
        assertFalse(result.ok)
        assertEquals(2, result.line)
        assertTrue(result.message.contains("IndentationError"))
        assertTrue(result.message.contains("строка 2"))
        assertTrue(result.message.contains("ожидается вложенный блок после 'def foo():'"))
    }

    @Test
    fun unexpectedIndentWithoutColonIsReported() {
        val code = "x = 1\n    y = 2\n"
        val result = LocalSyntaxValidator.validate("calc.py", code)
        assertFalse(result.ok)
        assertEquals(2, result.line)
        assertTrue(result.message.contains("неожиданный отступ"))
    }

    @Test
    fun validJsonObjectAndArrayPass() {
        assertTrue(LocalSyntaxValidator.validate("data.json", """{"a": 1, "b": [true, null]}""").ok)
        assertTrue(LocalSyntaxValidator.validate("list.json", """[1, 2, 3]""").ok)
    }

    @Test
    fun invalidJsonFailsWithLine() {
        val result = LocalSyntaxValidator.validate("broken.json", "{\n  \"a\": \n}")
        assertFalse(result.ok)
        assertNotNull(result.line)
        assertTrue(result.message.contains("некорректный JSON"))
    }

    @Test
    fun htmlIsTreatedAsNonValidatedText() {
        val html = "<html><body><h1>Калькулятор</h1></body></html>"
        assertTrue(LocalSyntaxValidator.validate("index.html", html).ok)
        assertTrue(LocalSyntaxValidator.validate("README.md", "# Заметки\nбез проверки").ok)
    }

    @Test
    fun kotlinBracketsAndStringsAreChecked() {
        val valid = """
            fun main() {
                val s = "} /* не комментарий */"
                // } закрывающая скобка в комментарии
                println(s)
            }
        """.trimIndent()
        assertTrue(LocalSyntaxValidator.validate("Main.kt", valid).ok)

        val broken = "fun main() {\n    println(1)\n"
        val result = LocalSyntaxValidator.validate("Main.kt", broken)
        assertFalse(result.ok)
        assertEquals(1, result.line)
        assertTrue(result.message.contains("незакрытая скобка '{'"))
    }
}
