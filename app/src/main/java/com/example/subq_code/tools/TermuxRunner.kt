package com.example.subq_code.tools

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.os.Environment
import androidx.core.content.ContextCompat
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Запуск javac / python / ./gradlew test / node на телефоне через Termux RUN_COMMAND.
 * Проект копируется в общую папку Download/FalkeCode/<проект>, чтобы Termux (другой UID)
 * мог читать исходники и собирать их.
 */
object TermuxRunner {
    const val TERMUX_PACKAGE = "com.termux"
    const val SERVICE_CLASS = "com.termux.app.RunCommandService"
    const val ACTION_RUN_COMMAND = "com.termux.RUN_COMMAND"

    const val EXTRA_COMMAND_PATH = "com.termux.RUN_COMMAND_PATH"
    const val EXTRA_ARGUMENTS = "com.termux.RUN_COMMAND_ARGUMENTS"
    const val EXTRA_WORKDIR = "com.termux.RUN_COMMAND_WORKDIR"
    const val EXTRA_RUNNER = "com.termux.RUN_COMMAND_RUNNER"
    const val EXTRA_BACKGROUND = "com.termux.RUN_COMMAND_BACKGROUND"
    const val EXTRA_SESSION_ACTION = "com.termux.RUN_COMMAND_SESSION_ACTION"
    const val EXTRA_PENDING_INTENT = "com.termux.RUN_COMMAND_PENDING_INTENT"
    const val EXTRA_COMMAND_LABEL = "com.termux.RUN_COMMAND_COMMAND_LABEL"

    const val RUNNER_APP_SHELL = "app-shell"
    const val RUNNER_TERMINAL_SESSION = "terminal-session"
    const val TERMUX_BASH = "/data/data/com.termux/files/usr/bin/bash"

    /** Ключи результата, которые Termux кладёт в Bundle "result". */
    const val RESULT_BUNDLE = "result"
    const val RESULT_STDOUT = "stdout"
    const val RESULT_STDERR = "stderr"
    const val RESULT_EXIT_CODE = "exitCode"
    const val RESULT_ERRMSG = "errmsg"

    const val ACTION_RESULT = "com.example.subq_code.TERMUX_COMMAND_RESULT"

    /** Готовые примеры для кнопки «Запустить в Termux». */
    val COMMAND_PRESETS = listOf(
        "./gradlew test",
        "javac -version",
        "python --version",
        "node --version"
    )

    const val NOT_INSTALLED_HINT =
        "Termux не установлен. Установите Termux из F-Droid (https://f-droid.org/packages/com.termux/), " +
            "затем включите внешние команды: добавьте allow-external-apps=true в " +
            "~/.termux/termux.properties и выполните termux-setup-storage."

    private val requestCounter = AtomicInteger(1000)

    fun isInstalled(context: Context): Boolean = runCatching {
        context.packageManager.getPackageInfo(TERMUX_PACKAGE, 0)
        true
    }.getOrDefault(false)

    fun buildCommandIntent(
        command: String,
        workDir: String,
        runner: String,
        pendingIntent: PendingIntent? = null
    ): Intent = Intent().apply {
        setClassName(TERMUX_PACKAGE, SERVICE_CLASS)
        action = ACTION_RUN_COMMAND
        putExtra(EXTRA_COMMAND_PATH, TERMUX_BASH)
        putExtra(EXTRA_ARGUMENTS, arrayOf("-lc", command))
        putExtra(EXTRA_WORKDIR, workDir)
        putExtra(EXTRA_RUNNER, runner)
        putExtra(EXTRA_COMMAND_LABEL, "Falke Code: ${command.take(60)}")
        if (runner == RUNNER_TERMINAL_SESSION) {
            putExtra(EXTRA_SESSION_ACTION, "0")
            putExtra(EXTRA_BACKGROUND, false)
        } else {
            putExtra(EXTRA_BACKGROUND, true)
        }
        if (pendingIntent != null) putExtra(EXTRA_PENDING_INTENT, pendingIntent)
    }

    /**
     * Копирует проект в /storage/emulated/0/Download/FalkeCode/<имя>,
     * исключая .git, build и .gradle. Если общая память недоступна — возвращает исходную папку.
     */
    fun exportProject(projectDir: File, projectName: String): File {
        val safeName = projectName.trim()
            .replace(Regex("[^\\p{L}\\p{N}._ -]"), "_")
            .ifBlank { "project" }
        val target = File(Environment.getExternalStorageDirectory(), "Download/FalkeCode/$safeName")
        val copied = runCatching {
            target.mkdirs()
            copyProjectFiltered(projectDir, target)
        }.isSuccess
        return if (copied && target.isDirectory) target else projectDir
    }

    /** Копия проекта без .git, build и .gradle: Termux собирает её, не мешая песочнице. */
    private fun copyProjectFiltered(source: File, destination: File) {
        if (!source.exists()) return
        if (source.isDirectory) {
            val name = source.name
            if (name == ".git" || name == "build" || name == ".gradle") return
            destination.mkdirs()
            source.listFiles()?.forEach { child ->
                copyProjectFiltered(child, File(destination, child.name))
            }
        } else {
            destination.parentFile?.mkdirs()
            source.copyTo(destination, overwrite = true)
        }
    }

    /**
     * Видимый запуск в Termux (кнопка «Запустить в Termux»): открывает терминал
     * с командой в рабочей папке проекта. Возвращает сообщение для UI.
     */
    fun runInteractive(
        context: Context,
        command: String,
        projectDir: File,
        projectName: String
    ): String {
        if (!isInstalled(context)) return NOT_INSTALLED_HINT
        val cmd = command.trim()
        if (cmd.isEmpty()) return "Введите команду, например ./gradlew test"
        val workDir = runCatching { exportProject(projectDir, projectName) }
            .getOrDefault(projectDir)
        val intent = buildCommandIntent(
            command = cmd,
            workDir = workDir.absolutePath,
            runner = RUNNER_TERMINAL_SESSION
        )
        return runCatching {
            context.startService(intent)
            "Команда отправлена в Termux: $cmd\nРабочая папка: ${workDir.absolutePath}"
        }.getOrElse { t ->
            "Termux не принял команду: ${t.message ?: t.javaClass.simpleName}\n$NOT_INSTALLED_HINT"
        }
    }

    /**
     * Фоновый запуск для агента: команда выполняется через app-shell,
     * stdout/stderr/код выхода возвращаются через PendingIntent.
     */
    fun runCaptured(
        context: Context,
        command: String,
        projectDir: File,
        projectName: String,
        timeoutMs: Long = 60_000L
    ): String {
        if (!isInstalled(context)) return NOT_INSTALLED_HINT
        val cmd = command.trim()
        if (cmd.isEmpty()) return "Пустая команда"

        val workDir = runCatching { exportProject(projectDir, projectName) }
            .getOrDefault(projectDir)
        val requestCode = requestCounter.incrementAndGet()
        val latch = CountDownLatch(1)
        var resultBundle: Bundle? = null
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                resultBundle = intent?.getBundleExtra(RESULT_BUNDLE)
                latch.countDown()
            }
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter(ACTION_RESULT),
            ContextCompat.RECEIVER_EXPORTED
        )
        try {
            val resultIntent = Intent(ACTION_RESULT).setPackage(context.packageName)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                requestCode,
                resultIntent,
                PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_MUTABLE
            )
            val intent = buildCommandIntent(
                command = cmd,
                workDir = workDir.absolutePath,
                runner = RUNNER_APP_SHELL,
                pendingIntent = pendingIntent
            )
            context.startService(intent)
            val finished = latch.await(timeoutMs, TimeUnit.MILLISECONDS)
            if (!finished) {
                return "Таймаут Termux (${timeoutMs / 1000} с). Проверьте, что Termux запущен и " +
                    "в ~/.termux/termux.properties включено allow-external-apps=true.\n" +
                    "Команда: $cmd\nПапка: ${workDir.absolutePath}"
            }
            val bundle = resultBundle
            val stdout = bundle?.getString(RESULT_STDOUT).orEmpty()
            val stderr = bundle?.getString(RESULT_STDERR).orEmpty()
            val exitCode = bundle?.getInt(RESULT_EXIT_CODE, -1) ?: -1
            val errmsg = bundle?.getString(RESULT_ERRMSG)
            return buildString {
                appendLine("$ $cmd")
                if (stdout.isNotBlank()) appendLine(stdout.trimEnd())
                if (stderr.isNotBlank()) appendLine(stderr.trimEnd())
                if (stdout.isBlank() && stderr.isBlank() && !errmsg.isNullOrBlank()) {
                    appendLine(errmsg)
                }
                if (stdout.isBlank() && stderr.isBlank() && errmsg.isNullOrBlank()) {
                    appendLine("(нет вывода)")
                }
                append("[Termux, код выхода $exitCode]")
            }
        } catch (t: Throwable) {
            return "Termux не принял команду: ${t.message ?: t.javaClass.simpleName}\n$NOT_INSTALLED_HINT"
        } finally {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }
}
