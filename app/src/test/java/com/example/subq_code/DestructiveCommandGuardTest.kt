package com.example.subq_code

import com.example.subq_code.tools.DestructiveCommandGuard
import com.example.subq_code.tools.ToolExecutor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * v4.3: обязательное подтверждение перед деструктивными bash-командами
 * (rm -rf, git reset --hard, git push --force) даже в режиме «Полный доступ».
 */
class DestructiveCommandGuardTest {

    @Test
    fun detectsDestructiveCommands() {
        listOf(
            "rm -rf build",
            "rm -fr build",
            "rm -r -f build",
            "rm --recursive --force build",
            "sudo rm -rf /storage/emulated/0/Download/tmp",
            "echo ok && rm -rf app/build",
            "git reset --hard",
            "git reset --hard HEAD~1",
            "git push --force origin main",
            "git push -f",
            "git push --force-with-lease origin feature",
            "bash -c \"rm -rf build\"",
            "ls; git reset --hard"
        ).forEach { command ->
            assertTrue("Должна быть деструктивной: $command", DestructiveCommandGuard.isDestructive(command))
            assertTrue(DestructiveCommandGuard.reasons(command).isNotEmpty())
        }
        assertTrue(DestructiveCommandGuard.reasons("rm -rf build").any { it.contains("rm -rf") })
        assertTrue(DestructiveCommandGuard.reasons("git reset --hard").any { it.contains("git reset --hard") })
        assertTrue(DestructiveCommandGuard.reasons("git push --force").any { it.contains("git push --force") })
    }

    @Test
    fun safeCommandsDoNotTriggerFalsePositives() {
        listOf(
            "",
            "ls -la",
            "rm build.txt",
            "echo \"rm -rf\"",
            "git status",
            "git reset HEAD file.kt",
            "git push origin main",
            "git push -u origin feature",
            "git clean -n",
            "gradlew test"
        ).forEach { command ->
            assertFalse("Безопасная команда: $command", DestructiveCommandGuard.isDestructive(command))
        }
    }

    @Test
    fun executorFlagsOnlyShellCommandsAndProvidesReason() {
        val temp = File(System.getProperty("java.io.tmpdir"), "falke-destructive-test")
        temp.mkdirs()
        val executor = ToolExecutor(projectRoot = temp)
        assertTrue(
            executor.isDestructive("run_shell", """{"command":"rm -rf app/build"}""")
        )
        assertTrue(
            executor.isDestructive("run_termux", """{"command":"git reset --hard"}""")
        )
        assertFalse(executor.isDestructive("run_shell", """{"command":"ls -la"}"""))
        assertFalse(executor.isDestructive("read_file", """{"path":"main.py"}"""))
        assertTrue(executor.requiresApproval("run_shell", """{"command":"git push --force"}"""))
        val reason = executor.approvalReason("run_shell", """{"command":"rm -rf build"}""")
        assertTrue(reason, reason.contains("Деструктивная команда"))
        assertTrue(reason, reason.contains("rm -rf"))
        val safeReason = executor.approvalReason("read_file", """{"path":"main.py"}""")
        assertEquals("Действие повышенного доступа", safeReason)
    }
}
