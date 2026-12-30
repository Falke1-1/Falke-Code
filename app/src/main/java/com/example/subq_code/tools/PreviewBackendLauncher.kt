package com.example.subq_code.tools

import android.content.Context
import android.util.Log
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket

/**
 * Запуск локального бэкенда веб-проекта для живого предпросмотра.
 *
 * Если в папке проекта есть `server.py`, `app.py` или `server.js`, приложение пытается
 * поднять его в Termux на свободном локальном порту (передавая порт через переменную
 * окружения `PORT`). Сам предпросмотр проксирует `/api/...` на этот порт; если Termux
 * недоступен или сервер не ответил — отвечает встроенный mock-роутер.
 */
object PreviewBackendLauncher {
    val ENTRY_NAMES = listOf("server.py", "app.py", "server.js")

    private val launchedPorts = LinkedHashMap<String, Int>()

    /** Находит точку входа бэкенда в корне проекта. */
    fun findEntry(projectDir: File): File? =
        ENTRY_NAMES.map { File(projectDir, it) }.firstOrNull { it.isFile }

    /** Свободный локальный порт на 127.0.0.1. */
    fun allocatePort(): Int = runCatching {
        ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { it.localPort }
    }.getOrDefault(8765)

    /**
     * Гарантирует, что бэкенд проекта (если он есть) запущен в Termux.
     * Возвращает порт для проксирования `/api/...` или null, если бэкенда нет / Termux недоступен.
     */
    fun ensureBackend(context: Context, projectDir: File): Int? {
        val entry = findEntry(projectDir) ?: return null
        if (!TermuxRunner.isInstalled(context)) {
            Log.i(TAG, "Termux не установлен — /api/* обслуживает mock-роутер")
            return null
        }
        val key = runCatching { projectDir.canonicalPath }.getOrDefault(projectDir.absolutePath) +
            "|" + entry.name
        synchronized(launchedPorts) {
            launchedPorts[key]?.let { return it }
        }
        val port = allocatePort()
        val workDir = runCatching { TermuxRunner.exportProject(projectDir, projectDir.name) }
            .getOrDefault(projectDir)
        val command = when (entry.name.lowercase()) {
            "server.py" -> "PORT=$port python server.py >/dev/null 2>&1 &"
            "app.py" -> "PORT=$port python app.py >/dev/null 2>&1 &"
            "server.js" -> "PORT=$port node server.js >/dev/null 2>&1 &"
            else -> return null
        }
        val sent = runCatching {
            val intent = TermuxRunner.buildCommandIntent(
                command = command,
                workDir = workDir.absolutePath,
                runner = TermuxRunner.RUNNER_APP_SHELL
            )
            context.startService(intent)
            true
        }.getOrDefault(false)
        if (!sent) {
            Log.w(TAG, "Не удалось отправить запуск ${entry.name} в Termux")
            return null
        }
        synchronized(launchedPorts) {
            launchedPorts[key] = port
        }
        Log.i(TAG, "Бэкенд ${entry.name} запускается в Termux на порту $port (папка ${workDir.absolutePath})")
        return port
    }

    private const val TAG = "FalkePreviewBackend"
}
