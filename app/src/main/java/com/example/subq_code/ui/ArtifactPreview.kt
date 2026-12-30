package com.example.subq_code.ui

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.webkit.JavascriptInterface
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.annotation.Keep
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import com.example.subq_code.data.PreviewErrorBridge
import com.example.subq_code.data.PreviewLocalServer
import com.example.subq_code.tools.PreviewBackendLauncher
import com.example.subq_code.ui.theme.CodeFontFamily
import com.example.subq_code.ui.theme.SubQAccent
import com.example.subq_code.ui.theme.SubQBlack
import com.example.subq_code.ui.theme.SubQBorder
import com.example.subq_code.ui.theme.SubQCanvas
import com.example.subq_code.ui.theme.SubQError
import com.example.subq_code.ui.theme.SubQSurfaceHigh
import com.example.subq_code.ui.theme.SubQMuted
import com.example.subq_code.ui.theme.SubQText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Содержимое живого предпросмотра: код артефакта, язык (html / svg) и рабочая
 * папка проекта, файлы которой раздаёт локальный сервер предпросмотра.
 */
data class PreviewContent(
    val code: String,
    val language: String = "html",
    val projectDir: String? = null
)

/**
 * Полноэкранное стеклянное окно живого предпросмотра на системном WebView:
 * HTML, SVG, Canvas и JS рендерятся «как в браузере», с pinch-to-zoom и
 * переключением на исходный код. Страница грузится с лёгкого локального
 * HTTP-сервера 127.0.0.1, который раздаёт файлы проекта и проксирует /api/....
 */
@Composable
fun ArtifactPreviewSheet(
    content: PreviewContent,
    onClose: () -> Unit,
    onFixError: ((String) -> Unit)? = null
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        var showSource by remember { mutableStateOf(false) }
        var reloadKey by remember { mutableIntStateOf(0) }
        var previewError by remember { mutableStateOf<String?>(null) }
        val context = LocalContext.current
        val html = remember(content.code, content.language) { buildPreviewHtml(content) }
        val projectDir = remember(content.projectDir) {
            content.projectDir?.let { File(it) }?.takeIf { it.isDirectory }
        }

        LaunchedEffect(reloadKey) { previewError = null }

        // Локальный HTTP-сервер на 127.0.0.1: статика проекта + /__preview.html + /api/....
        val server by produceState<PreviewLocalServer?>(
            initialValue = null,
            content.code,
            content.language,
            projectDir
        ) {
            val dir = projectDir
                ?: File(context.cacheDir, "preview_sandbox").apply { mkdirs() }
            val backendPort = if (projectDir != null) {
                withContext(Dispatchers.IO) {
                    runCatching { PreviewBackendLauncher.ensureBackend(context, projectDir) }.getOrNull()
                }
            } else {
                null
            }
            val started = withContext(Dispatchers.IO) {
                runCatching { PreviewLocalServer.start(dir, html, backendPort) }.getOrNull()
            }
            value = started
            awaitDispose { started?.stop() }
        }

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
                    server?.let { srv ->
                        Text(
                            if (srv.backendPort != null) {
                                "127.0.0.1:${srv.port} · api→${srv.backendPort}"
                            } else {
                                "127.0.0.1:${srv.port} · mock api"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = SubQMuted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                    }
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
                    previewError?.let { errorText ->
                        PreviewErrorBar(
                            errorText = errorText,
                            onDismiss = { previewError = null },
                            onFix = onFixError?.let { fix -> { fix(errorText) } }
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                    Surface(
                        color = SubQBlack,
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, SubQBorder),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                    ) {
                        val activeServer = server
                        if (activeServer == null) {
                            Box(
                                Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    "Запуск локального сервера предпросмотра…",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SubQMuted
                                )
                            }
                        } else {
                            key(reloadKey) {
                                PreviewWebView(
                                    url = activeServer.previewUrl,
                                    onError = { message ->
                                        if (previewError != message) previewError = message
                                    }
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

/** Компактная панель перехваченной JS/сетевой ошибки с кнопкой «Исправить ошибку». */
@Composable
private fun PreviewErrorBar(
    errorText: String,
    onDismiss: () -> Unit,
    onFix: (() -> Unit)?
) {
    Surface(
        color = SubQSurfaceHigh,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, SubQError.copy(alpha = 0.55f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Ошибка в предпросмотре",
                    style = MaterialTheme.typography.labelSmall,
                    color = SubQError,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    errorText,
                    fontFamily = CodeFontFamily,
                    fontSize = 10.sp,
                    lineHeight = 13.sp,
                    color = SubQText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (onFix != null) {
                Spacer(Modifier.width(6.dp))
                Surface(
                    color = SubQAccent.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, SubQAccent.copy(alpha = 0.65f)),
                    modifier = Modifier.clickable(onClick = onFix)
                ) {
                    Text(
                        "Исправить ошибку",
                        style = MaterialTheme.typography.labelSmall,
                        color = SubQAccent,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.padding(start = 0.dp)
            ) {
                Icon(
                    Icons.Default.Close,
                    contentDescription = "Скрыть ошибку",
                    tint = SubQMuted,
                    modifier = Modifier.width(14.dp).height(14.dp)
                )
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

/** JS-мост перехватчика ошибок: window.FalkePreview.reportError(message). */
@Keep
private class PreviewJsBridge(private val onError: (String) -> Unit) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun reportError(message: String?) {
        val text = message?.trim().orEmpty()
        if (text.isEmpty()) return
        Log.d("FalkePreview", "JS error: $text")
        mainHandler.post { onError(text.take(4000)) }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun PreviewWebView(url: String, onError: (String) -> Unit) {
    val latestOnError by rememberUpdatedState(onError)
    AndroidView(
        factory = { ctx ->
            WebView(ctx).apply {
                webViewClient = object : WebViewClient() {
                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        if (request == null || error == null) return
                        val failedUrl = request.url?.toString().orEmpty()
                        if (failedUrl.endsWith("/favicon.ico")) return
                        latestOnError("Сетевая ошибка: $failedUrl — ${error.description}")
                    }

                    override fun onReceivedHttpError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        errorResponse: WebResourceResponse?
                    ) {
                        if (request == null || errorResponse == null) return
                        val failedUrl = request.url?.toString().orEmpty()
                        if (failedUrl.endsWith("/favicon.ico")) return
                        // Ошибки ресурсов ловит и JS-перехватчик; HTTP-статус показываем для
                        // главной страницы и API, чтобы не дублировать одну и ту же ошибку.
                        val important = request.isForMainFrame || failedUrl.contains("/api/") ||
                            failedUrl.endsWith("/__preview.html")
                        if (important && errorResponse.statusCode >= 400) {
                            latestOnError("HTTP ${errorResponse.statusCode}: $failedUrl")
                        }
                    }
                }
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = true
                settings.builtInZoomControls = true
                settings.displayZoomControls = false
                settings.setSupportZoom(true)
                settings.mediaPlaybackRequiresUserGesture = false
                settings.allowFileAccess = false
                addJavascriptInterface(
                    PreviewJsBridge { message -> latestOnError(message) },
                    PreviewErrorBridge.JS_INTERFACE_NAME
                )
                loadUrl(url)
            }
        },
        modifier = Modifier.fillMaxSize(),
        onRelease = { webView ->
            // WebView держит Activity-контекст и нативный рендерер: без destroy() это утечка на каждом открытии превью.
            runCatching { webView.stopLoading() }
            runCatching { webView.removeJavascriptInterface(PreviewErrorBridge.JS_INTERFACE_NAME) }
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
