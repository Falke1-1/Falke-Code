package com.example.subq_code

import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.subq_code.ui.SubQApp
import com.example.subq_code.ui.theme.SubQCodeTheme
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching { enableEdgeToEdge() }
            .onFailure { Log.w(TAG, "enableEdgeToEdge недоступен", it) }
        // Чтение прошлого стектрейса — только на IO: холодный старт не должен
        // блокировать UI-поток файловыми операциями.
        Thread({
            val previous = readPreviousCrash()
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (previous != null) {
                    showCrashScreen(previous)
                } else {
                    startComposeUi()
                }
            }
        }, "falke-cold-start").start()
    }

    private data class PreviousCrash(val file: File, val text: String)

    private fun startComposeUi() {
        try {
            setContent {
                SubQCodeTheme {
                    SubQApp()
                }
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Композиция не запустилась", t)
            showStartupFallback(t)
        }
    }

    /** Последний falke_crash_*.txt из SubQApplication (читается на фоновом потоке). */
    private fun readPreviousCrash(): PreviousCrash? {
        val dir = getExternalFilesDir(null) ?: filesDir
        val crash = dir.listFiles { file ->
            file.name.startsWith("falke_crash_") && file.name.endsWith(".txt")
        }?.maxByOrNull { it.lastModified() } ?: return null
        val text = runCatching { crash.readText() }.getOrNull() ?: return null
        return PreviousCrash(crash, text)
    }

    private fun showCrashScreen(previous: PreviousCrash) {
        val logView = TextView(this).apply {
            this.text = previous.text
            textSize = 12f
            setTextIsSelectable(true)
            setPadding(32, 32, 32, 32)
        }
        val continueButton = Button(this).apply {
            this.text = "Продолжить"
            setOnClickListener {
                runCatching { previous.file.delete() }
                recreate()
            }
        }
        setContentView(
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                addView(ScrollView(this@MainActivity).apply { addView(logView) }, weightParams())
                addView(continueButton)
            }
        )
    }

    private fun weightParams() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        0,
        1f
    )

    /** Минимальный экран вместо краша, если Compose не смог стартовать на прошивке. */
    private fun showStartupFallback(error: Throwable) {
        val reason = error.message ?: error.javaClass.simpleName
        val message = TextView(this).apply {
            text = getString(R.string.app_name) + "\n\nНе удалось запустить интерфейс.\n" + reason
            gravity = Gravity.CENTER
            setPadding(48, 48, 48, 48)
        }
        setContentView(
            LinearLayout(this).apply {
                gravity = Gravity.CENTER
                addView(message)
            }
        )
    }

    private companion object {
        const val TAG = "FalkeStartup"
    }
}
