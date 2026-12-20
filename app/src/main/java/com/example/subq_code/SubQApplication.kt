package com.example.subq_code

import android.app.Application
import android.os.Build
import android.util.Log
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Точка входа процесса. Ставит обработчик необработанных исключений, который
 * пишет стектрейс в файл: краш на холодном старте (Android 16 / OriginOS убивал
 * процесс до Activity) можно разобрать даже без logcat.
 */
class SubQApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        try {
            installCrashLogger()
        } catch (t: Throwable) {
            Log.e(TAG, "Не удалось установить обработчик крашей", t)
        }
    }

    private fun installCrashLogger() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { saveStackTrace(thread.name, error) }
                .onFailure { Log.e(TAG, "Не удалось сохранить стектрейс", it) }
            if (previous != null) {
                previous.uncaughtException(thread, error)
            } else {
                android.os.Process.killProcess(android.os.Process.myPid())
                kotlin.system.exitProcess(10)
            }
        }
    }

    private fun saveStackTrace(threadName: String, error: Throwable) {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val dir = getExternalFilesDir(null) ?: filesDir
        val trace = StringWriter().also { writer ->
            PrintWriter(writer).use { error.printStackTrace(it) }
        }.toString()
        val header = "Thread: $threadName\n" +
            "Device: ${Build.MANUFACTURER} ${Build.MODEL}, " +
            "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\n" +
            "Version: ${packageManager.getPackageInfo(packageName, 0).versionName}\n\n"
        File(dir, "falke_crash_$stamp.txt").writeText(header + trace)
        Log.e(TAG, "Стектрейс сохранён в $dir", error)
    }

    private companion object {
        const val TAG = "FalkeApp"
    }
}
