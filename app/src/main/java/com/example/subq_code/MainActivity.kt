package com.example.subq_code

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.subq_code.ui.SubQApp
import com.example.subq_code.ui.theme.SubQCodeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SubQCodeTheme {
                SubQApp()
            }
        }
    }
}
