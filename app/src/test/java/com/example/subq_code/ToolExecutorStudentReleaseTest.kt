package com.example.subq_code

import com.example.subq_code.tools.ToolExecutor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * v3.7: нативное чтение Word .docx и генератор учебных проектов NetBeans.
 * Приватные инструменты вызываются через рефлексию, чтобы не зависеть от
 * Android-заглушек org.json в JVM-тестах.
 */
class ToolExecutorStudentReleaseTest {

    private fun executor(root: File): ToolExecutor = ToolExecutor(projectRoot = root)

    private fun makeDocx(file: File, documentXml: String) {
        ZipOutputStream(file.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("word/document.xml"))
            zip.write(documentXml.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
    }

    private fun invoke(executor: ToolExecutor, name: String, vararg args: Any?): Any? {
        val method = ToolExecutor::class.java.declaredMethods.first { m ->
            m.name == name && m.parameterCount == args.size
        }
        method.isAccessible = true
        return method.invoke(executor, *args)
    }

    @Test
    fun docxParagraphsAndEntitiesAreDecoded() {
        val root = createTempDir(prefix = "subq-docx")
        val docx = File(root, "Практическая.docx")
        val xml = """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
              <w:body>
                <w:p><w:r><w:t>Практическая работа №13</w:t></w:r></w:p>
                <w:p><w:r><w:t>Условие: a &lt; b &amp; c &gt; d</w:t></w:r></w:p>
              </w:body>
            </w:document>
        """.trimIndent()
        makeDocx(docx, xml)

        val text = invoke(executor(root), "readDocx", docx) as String
        assertTrue(text, text.contains("Практическая работа №13"))
        assertTrue(text, text.contains("Условие: a < b & c > d"))
        assertTrue(text, text.contains("\n"))
    }

    @Test
    fun brokenDocxReportsFriendlyError() {
        val root = createTempDir(prefix = "subq-docx-broken")
        val broken = File(root, "broken.docx").apply { writeText("not a zip") }
        val message = invoke(executor(root), "readDocx", broken) as String
        assertTrue(message, message.startsWith("Не удалось прочитать .docx"))
    }

    @Test
    fun netbeansProjectHasAllFilesAndMainClass() {
        val root = createTempDir(prefix = "subq-nb-root")
        val base = File(root, "usb").apply { mkdirs() }
        val code = """
            public class Pr13 {
                public static void main(String[] args) {
                    System.out.println("Практическая 13");
                }
            }
        """.trimIndent()

        val result = invoke(
            executor(root), "createNetbeansProject",
            base.absolutePath, "Pr13", "pr13", "Pr13", code
        ) as String
        assertTrue(result, result.contains("Создан проект NetBeans"))

        val dir = File(base, "Pr13")
        listOf(
            "build.xml",
            "manifest.mf",
            "src/pr13/Pr13.java",
            "nbproject/project.xml",
            "nbproject/project.properties",
            "nbproject/genfiles.properties",
            "nbproject/private/private.properties",
            "nbproject/build-impl.xml"
        ).forEach { relative ->
            assertTrue("Нет файла $relative", File(dir, relative).isFile)
        }

        val properties = File(dir, "nbproject/project.properties").readText()
        assertTrue(properties, properties.contains("main.class=pr13.Pr13"))
        assertTrue(properties, properties.contains("javac.source=1.8"))
        assertTrue(properties, properties.contains("javac.target=1.8"))
        assertTrue(properties, properties.contains("source.encoding=UTF-8"))

        val buildImpl = File(dir, "nbproject/build-impl.xml").readText()
        assertTrue(buildImpl, buildImpl.contains("<target name=\"run\""))
        assertTrue(buildImpl, buildImpl.contains("<target name=\"jar\""))

        val java = File(dir, "src/pr13/Pr13.java").readText()
        assertTrue(java, java.startsWith("package pr13;"))
        assertEquals("package pr13;\n\n$code\n", java)
    }

    @Test
    fun studentCodeBlankLinesAreNormalized() {
        val root = createTempDir(prefix = "subq-nb-style")
        val base = File(root, "out").apply { mkdirs() }
        val code = "public class Pr14 {\n\n    public static void main(String[] args) {   \n" +
            "        int a = 1;\n\n\n        System.out.println(a);\n    }\n}"

        invoke(
            executor(root), "createNetbeansProject",
            base.absolutePath, "Pr14", "pr14", "Pr14", code
        )

        val java = File(base, "Pr14/src/pr14/Pr14.java").readText()
        assertTrue(java, java.contains("public class Pr14 {\n    public static void main"))
        assertTrue(java, !java.contains("\n\n\n"))
        assertTrue(java, !java.contains("{   "))
    }

    @Test
    fun writeJavaIntoNetbeansProjectAddsPackageAndNormalizes() {
        val root = createTempDir(prefix = "subq-write-java")
        val project = File(root, "Pr15")
        File(project, "nbproject").mkdirs()
        File(project, "src/pr15").mkdirs()
        val code = "import java.util.Random;\n\npublic class A2 {\n\n    public static void main(String[] args) {   \n" +
            "        int a = 1;\n\n\n        System.out.println(a);\n    }\n}"

        invoke(executor(root), "writeFile", "Pr15/src/pr15/A2.java", code)

        val java = File(project, "src/pr15/A2.java").readText()
        assertTrue(java, java.startsWith("package pr15;\n\n"))
        assertTrue(java, !java.contains("\n\n\n"))
        assertTrue(java, !java.contains("{   "))
        assertTrue(java, java.contains("public class A2 {\n    public static void main"))
    }

    @Test
    fun existingProjectFolderIsNotOverwritten() {
        val root = createTempDir(prefix = "subq-nb-busy")
        val occupied = File(root, "Pr13").apply { mkdirs() }
        File(occupied, "keep.txt").writeText("важно")
        val result = invoke(
            executor(root), "createNetbeansProject",
            root.absolutePath, "Pr13", "pr13", "Pr13", "public class Pr13 {}"
        ) as String
        assertTrue(result, result.contains("уже существует"))
        assertEquals("важно", File(occupied, "keep.txt").readText())
    }
}
