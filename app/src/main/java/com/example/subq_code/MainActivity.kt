package com.example.subq_code

import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.subq_code.ui.SubQApp
import com.example.subq_code.ui.theme.SubQCodeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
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
        const val TAG = "SubQStartup"
    }
}
