package com.example.subq_code.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.widget.Toast
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.example.subq_code.ui.theme.CodeFontFamily
import com.example.subq_code.ui.theme.SubQAccent
import com.example.subq_code.ui.theme.SubQBlack
import com.example.subq_code.ui.theme.SubQBorder
import com.example.subq_code.ui.theme.SubQCanvas
import com.example.subq_code.ui.theme.SubQMuted
import com.example.subq_code.ui.theme.SubQText
import java.io.File

/** Содержимое живого предпросмотра: код артефакта и его язык (html / svg). */
data class PreviewContent(
    val code: String,
    val language: String = "html"
)

/**
 * Полноэкранное стеклянное окно живого предпросмотра на системном WebView:
 * HTML, SVG, Canvas и JS рендерятся «как в браузере», с pinch-to-zoom и
 * переключением на исходный код. WebView уже есть в Android, поэтому APK не растёт.
 */
@Composable
fun ArtifactPreviewSheet(content: PreviewContent, onClose: () -> Unit) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        var showSource by remember { mutableStateOf(false) }
        var reloadKey by remember { mutableIntStateOf(0) }
        val context = LocalContext.current
        val html = remember(content) { buildPreviewHtml(content) }

        Surface(color = SubQCanvas, modifier = Modifier.fillMaxSize()) {
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 6.dp, top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Живой предпросмотр",
                        style = MaterialTheme.typography.titleMedium,
                        color = SubQText,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        content.language.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = SubQAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    IconButton(onClick = onClose) {
                        Icon(Icons.Default.Close, contentDescription = "Закрыть", tint = SubQText)
                    }
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PreviewTab("Превью", selected = !showSource) { showSource = false }
                    Spacer(Modifier.width(6.dp))
                    PreviewTab("Исходный код", selected = showSource) { showSource = true }
                    Spacer(Modifier.weight(1f))
                    if (!showSource) {
                        TextButton(onClick = { reloadKey++ }) {
                            Text("Обновить", style = MaterialTheme.typography.labelSmall, color = SubQAccent)
                        }
                    }
                    TextButton(onClick = { openInBrowser(context, html) }) {
                        Text("Открыть", style = MaterialTheme.typography.labelSmall, color = SubQAccent)
                    }
                }
                Spacer(Modifier.height(6.dp))
                if (showSource) {
                    Surface(
                        color = SubQBlack,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, SubQBorder),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                    ) {
                        SelectionContainer {
                            Text(
                                text = content.code,
                                fontFamily = CodeFontFamily,
                                fontSize = 11.sp,
                                color = SubQText,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(12.dp)
                                    .verticalEdgeFade()
                                    .verticalScroll(rememberScrollState())
                                    .horizontalScroll(rememberScrollState())
                            )
                        }
                    }
                } else {
                    Surface(
                        color = SubQBlack,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, SubQBorder),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                    ) {
                        key(reloadKey) {
                            PreviewWebView(html = html)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun PreviewTab(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        color = if (selected) SubQAccent.copy(alpha = 0.16f) else SubQCanvas,
        shape = RoundedCornerShape(9.dp),
        border = BorderStroke(
            1.dp,
            if (selected) SubQAccent.copy(alpha = 0.55f) else SubQBorder
        ),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) SubQAccent else SubQMuted,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun PreviewWebView(html: String) {
    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                webViewClient = WebViewClient()
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true
                settings.builtInZoomControls = true
                settings.displayZoomControls = false
                settings.setSupportZoom(true)
                settings.mediaPlaybackRequiresUserGesture = false
                loadDataWithBaseURL(null, html, "text/html", "UTF-8", null)
            }
        },
        modifier = Modifier.fillMaxSize(),
        onRelease = { webView ->
            // WebView держит Activity-контекст и нативный рендерер: без destroy() это утечка на каждом открытии превью.
            runCatching { webView.stopLoading() }
            runCatching { webView.loadUrl("about:blank") }
            runCatching { webView.destroy() }
        }
    )
}

/** Собирает самодостаточный документ: SVG оборачивает в тёмную страницу, HTML дополняет viewport. */
private fun buildPreviewHtml(content: PreviewContent): String {
    val code = content.code
    val lang = content.language.lowercase()
    return if (lang == "svg" || code.trimStart().startsWith("<svg", ignoreCase = true)) {
        """
        <!DOCTYPE html>
        <html>
        <head>
        <meta name="viewport" content="width=device-width, initial-scale=1.0">
        <style>
        html, body { margin: 0; padding: 0; background: #07090F; color: #E8ECF4; }
        body { min-height: 100vh; display: flex; align-items: center; justify-content: center; padding: 12px; box-sizing: border-box; }
        svg { max-width: 100%; height: auto; }
        </style>
        </head>
        <body>$code</body>
        </html>
        """.trimIndent()
    } else {
        injectViewport(code)
    }
}

private fun injectViewport(code: String): String {
    val viewport = """<meta name="viewport" content="width=device-width, initial-scale=1.0">"""
    val baseStyle = "<style>body{margin:0;padding:12px;background:#07090F;color:#E8ECF4;font-family:sans-serif;}</style>"
    return when {
        code.contains("name=\"viewport\"", ignoreCase = true) -> code
        code.contains("<head", ignoreCase = true) ->
            code.replaceFirst(Regex("(<head[^>]*>)", RegexOption.IGNORE_CASE), "$1$viewport")
        code.contains("<html", ignoreCase = true) ->
            code.replaceFirst(
                Regex("(<html[^>]*>)", RegexOption.IGNORE_CASE),
                "$1<head>$viewport$baseStyle</head>"
            )
        else -> "<!DOCTYPE html><html><head>$viewport$baseStyle</head><body>$code</body></html>"
    }
}

private fun openInBrowser(context: Context, html: String) {
    runCatching {
        val dir = File(context.cacheDir, "preview").apply { mkdirs() }
        val file = File(dir, "falke-preview.html")
        file.writeText(html)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        context.startActivity(
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "text/html")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )
    }.onFailure {
        Toast.makeText(context, "Нет браузера для предпросмотра", Toast.LENGTH_SHORT).show()
    }
}
