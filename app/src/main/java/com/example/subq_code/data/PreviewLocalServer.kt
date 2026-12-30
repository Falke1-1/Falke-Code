package com.example.subq_code.data

import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URL
import java.net.URLDecoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/**
 * Лёгкий локальный HTTP-сервер предпросмотра на 127.0.0.1:
 *
 * - отдаёт все файлы текущей рабочей папки проекта (.html, .css, .js, .json, картинки, аудио);
 * - `/__preview.html` — склеенный документ из блоков кода чата;
 * - `/api/...` проксируется на локальный бэкенд проекта (server.py / app.py / server.js),
 *   а если бэкенд не запущен — отвечает mock-роутером с JSON `{ok:true, mock:true, ...}`;
 * - в каждый HTML-ответ вставляет мост ошибок window.onerror / unhandledrejection.
 *
 * Сервер слушает только петлевой интерфейс и потоки-демоны, поэтому не держит процесс.
 */
class PreviewLocalServer private constructor(
    private val serverSocket: ServerSocket,
    private val projectDir: File,
    @Volatile private var previewHtml: String?,
    val backendPort: Int?
) {
    private val running = AtomicBoolean(true)

    val port: Int get() = serverSocket.localPort
    val baseUrl: String get() = "http://127.0.0.1:$port"
    val previewUrl: String get() = baseUrl + PREVIEW_PATH
    val backendMode: String get() = if (backendPort != null) "backend:$backendPort" else "mock"

    /** Подменяет код предпросмотра без перезапуска сервера. */
    fun updatePreviewHtml(html: String?) {
        previewHtml = html
    }

    fun stop() {
        if (running.compareAndSet(true, false)) {
            runCatching { serverSocket.close() }
        }
    }

    private fun acceptLoop() {
        while (running.get()) {
            val socket: Socket = try {
                serverSocket.accept()
            } catch (e: IOException) {
                break
            }
            thread(start = true, isDaemon = true, name = "falke-preview-${socket.port}") {
                runCatching {
                    socket.soTimeout = 8000
                    socket.use { handleConnection(it) }
                }
            }
        }
    }

    private fun handleConnection(socket: Socket) {
        val input = BufferedInputStream(socket.getInputStream())
        val output = socket.getOutputStream()
        val requestLine = readLine(input) ?: return
        if (requestLine.isBlank()) return
        val parts = requestLine.trim().split(" ", limit = 3)
        if (parts.size < 2) return
        val method = parts[0].uppercase(Locale.ROOT)
        val target = parts[1]
        val headers = LinkedHashMap<String, String>()
        while (true) {
            val line = readLine(input) ?: break
            if (line.isEmpty()) break
            val idx = line.indexOf(':')
            if (idx <= 0) continue
            val name = line.substring(0, idx).trim().lowercase(Locale.ROOT)
            val value = line.substring(idx + 1).trim()
            headers[name] = if (headers.containsKey(name)) headers[name] + ", " + value else value
        }
        val body = readBody(input, headers)
        val response = try {
            route(method, target, headers, body)
        } catch (e: Exception) {
            Response(
                500,
                "Internal Server Error",
                "text/plain; charset=utf-8",
                ("Ошибка локального предпросмотра: ${e.message ?: e.javaClass.simpleName}").toByteArray(Charsets.UTF_8)
            )
        }
        writeResponse(output, method, response)
    }

    private fun route(
        method: String,
        target: String,
        headers: Map<String, String>,
        body: ByteArray
    ): Response {
        val path = decodePath(target.substringBefore('?'))
        val query = target.substringAfter('?', "")
        return when {
            path == PREVIEW_PATH || path == "/__falke/preview.html" -> {
                val html = previewHtml
                    ?: return textResponse(404, "Not Found", "Нет кода для предпросмотра")
                Response(200, "OK", "text/html; charset=utf-8", PreviewErrorBridge.inject(html).toByteArray(Charsets.UTF_8))
            }

            path == STATUS_PATH -> {
                val topFiles = projectDir.listFiles()
                    ?.map { it.name }
                    ?.sorted()
                    .orEmpty()
                val json = JSONObject().apply {
                    put("ok", true)
                    put("service", "Falke Code Preview Local Server")
                    put("baseUrl", baseUrl)
                    put("projectDir", projectDir.absolutePath)
                    put("projectFiles", org.json.JSONArray(topFiles))
                    put("previewReady", previewHtml != null)
                    put("backendPort", backendPort ?: JSONObject.NULL)
                    put("backendMode", backendMode)
                    put("date", CurrentDateContext.current().iso)
                }
                Response(200, "OK", "application/json; charset=utf-8", json.toString().toByteArray(Charsets.UTF_8))
            }

            path == "/api" || path.startsWith("/api/") ->
                handleApi(method, target, headers, body)

            else -> serveStatic(method, path)
        }
    }

    private fun serveStatic(method: String, path: String): Response {
        if (method != "GET" && method != "HEAD") {
            return textResponse(405, "Method Not Allowed", "Только GET/HEAD для статических файлов")
        }
        val root = runCatching { projectDir.canonicalFile }.getOrElse { projectDir.absoluteFile }
        val rel = path.trimStart('/')
        if (path == "/" || path.isEmpty()) {
            val index = listOf("index.html", "index.htm")
                .map { File(root, it) }
                .firstOrNull { it.isFile }
            if (index != null) return serveFile(index)
            val preview = previewHtml
            if (preview != null) {
                return Response(
                    200, "OK", "text/html; charset=utf-8",
                    PreviewErrorBridge.inject(preview).toByteArray(Charsets.UTF_8)
                )
            }
            return directoryListing(root)
        }
        val target = runCatching { File(root, rel).canonicalFile }.getOrNull()
            ?: return textResponse(400, "Bad Request", "Некорректный путь")
        if (target != root && !target.path.startsWith(root.path + File.separator)) {
            return textResponse(403, "Forbidden", "Выход за пределы папки проекта запрещён")
        }
        if (target.isDirectory) {
            val index = File(target, "index.html")
            if (index.isFile) return serveFile(index)
            return directoryListing(target)
        }
        if (!target.exists() || !target.isFile) {
            // Удобный фолбэк: /index.html без файла показывает склеенный предпросмотр из чата.
            if (path == "/index.html" || path == "/index.htm") {
                val preview = previewHtml
                if (preview != null) {
                    return Response(
                        200, "OK", "text/html; charset=utf-8",
                        PreviewErrorBridge.inject(preview).toByteArray(Charsets.UTF_8)
                    )
                }
            }
            return textResponse(404, "Not Found", "Файл не найден: /$rel")
        }
        return serveFile(target)
    }

    private fun serveFile(file: File): Response {
        val bytes = runCatching { file.readBytes() }.getOrNull()
            ?: return textResponse(404, "Not Found", "Файл недоступен: ${file.name}")
        val mime = mimeTypeFor(file.name)
        val out = if (mime.startsWith("text/html", ignoreCase = true)) {
            PreviewErrorBridge.inject(String(bytes, Charsets.UTF_8)).toByteArray(Charsets.UTF_8)
        } else {
            bytes
        }
        return Response(200, "OK", mime, out)
    }

    private fun directoryListing(dir: File): Response {
        val root = runCatching { projectDir.canonicalFile }.getOrElse { projectDir.absoluteFile }
        val files = dir.listFiles()?.sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() })).orEmpty()
        val items = files.joinToString("\n") { entry ->
            val rel = entry.relativeTo(root).path.replace(File.separatorChar, '/')
            val encoded = rel.split('/').joinToString("/") { segment ->
                java.net.URLEncoder.encode(segment, "UTF-8").replace("+", "%20")
            }
            val suffix = if (entry.isDirectory) "/" else ""
            val label = escapeHtml(entry.name + suffix)
            "<li><a href=\"/$encoded\">$label</a></li>"
        }
        val html = """
            <!DOCTYPE html>
            <html><head><meta charset="utf-8">
            <meta name="viewport" content="width=device-width, initial-scale=1.0">
            <title>Falke Preview · ${escapeHtml(dir.name)}</title>
            <style>body{margin:0;padding:16px;background:#07090F;color:#E8ECF4;font-family:serif;}
            h1{font-size:18px;font-weight:500;margin:0 0 12px;}
            ul{list-style:none;padding:0;margin:0;display:flex;flex-direction:column;gap:8px;}
            a{display:block;padding:12px 14px;border:1px solid #1E2433;border-radius:14px;color:#E8ECF4;text-decoration:none;background:#12151E;}
            a:active{background:#171B26;}</style>
            </head><body>
            <h1>Файлы проекта: ${escapeHtml(dir.name)}</h1>
            <ul>$items</ul>
            </body></html>
        """.trimIndent()
        return Response(200, "OK", "text/html; charset=utf-8", html.toByteArray(Charsets.UTF_8))
    }

    private fun handleApi(
        method: String,
        target: String,
        headers: Map<String, String>,
        body: ByteArray
    ): Response {
        val port = backendPort
        if (port != null) {
            val proxied = runCatching { proxyToBackend(port, method, target, headers, body) }.getOrNull()
            if (proxied != null) {
                return Response(
                    proxied.status,
                    proxied.statusText,
                    proxied.contentType,
                    proxied.body,
                    proxied.extraHeaders
                )
            }
        }
        return mockApi(method, target, body, port)
    }

    private fun mockApi(method: String, target: String, body: ByteArray, failedBackendPort: Int?): Response {
        val path = target.substringBefore('?')
        val query = target.substringAfter('?', "")
        val json = JSONObject().apply {
            put("ok", true)
            put("mock", true)
            put("method", method)
            put("path", path)
            if (query.isNotEmpty()) put("query", query)
            if (method == "GET" || method == "HEAD") {
                put("data", org.json.JSONArray())
            }
            put("date", CurrentDateContext.current().iso)
            put("service", "Falke Code mock API")
            if (failedBackendPort != null) {
                put(
                    "message",
                    "Локальный бэкенд на 127.0.0.1:$failedBackendPort не ответил — отвечает mock-роутер Falke Code"
                )
            } else {
                put("message", "Локальный бэкенд не запущен — отвечает mock-роутер Falke Code")
            }
            if (body.isNotEmpty()) {
                val text = String(body, Charsets.UTF_8)
                val parsed = runCatching { JSONObject(text) }.getOrNull()
                if (parsed != null) put("body", parsed) else put("body", text.take(4000))
            }
        }
        return Response(200, "OK", "application/json; charset=utf-8", json.toString().toByteArray(Charsets.UTF_8))
    }

    private fun proxyToBackend(
        port: Int,
        method: String,
        target: String,
        headers: Map<String, String>,
        body: ByteArray
    ): Response? {
        val connection = URL("http://127.0.0.1:$port$target").openConnection() as HttpURLConnection
        connection.connectTimeout = 3500
        connection.readTimeout = 15000
        connection.instanceFollowRedirects = false
        connection.requestMethod = method
        headers.forEach { (name, value) ->
            if (name in HOP_BY_HOP || name == "host" || name == "content-length" || name == "connection") return@forEach
            runCatching { connection.setRequestProperty(name, value) }
        }
        connection.setRequestProperty("X-Forwarded-By", "FalkePreview")
        if (method != "GET" && method != "HEAD") {
            connection.doOutput = true
            connection.outputStream.use { out ->
                if (body.isNotEmpty()) out.write(body)
            }
        }
        return try {
            val status = connection.responseCode
            val stream: InputStream? = if (status in 200..399) connection.inputStream else connection.errorStream
            val responseBody = stream?.use { input ->
                val buf = ByteArrayOutputStream()
                val chunk = ByteArray(8192)
                var total = 0
                while (total < MAX_PROXY_BYTES) {
                    val read = input.read(chunk)
                    if (read < 0) break
                    buf.write(chunk, 0, read)
                    total += read
                }
                buf.toByteArray()
            } ?: ByteArray(0)
            val contentType = connection.contentType
                ?: connection.getHeaderField("Content-Type")
                ?: "application/octet-stream"
            val extra = mutableMapOf<String, String>()
            connection.getHeaderField("Location")?.let { extra["Location"] = it }
            Response(status, statusText(status), contentType, responseBody, extra)
        } finally {
            runCatching { connection.disconnect() }
        }
    }

    private fun readBody(input: InputStream, headers: Map<String, String>): ByteArray {
        val length = headers["content-length"]?.trim()?.toIntOrNull() ?: 0
        if (length <= 0) return ByteArray(0)
        val capped = length.coerceAtMost(MAX_REQUEST_BODY_BYTES)
        val buf = ByteArray(capped)
        var offset = 0
        while (offset < capped) {
            val read = input.read(buf, offset, capped - offset)
            if (read < 0) break
            offset += read
        }
        return if (offset == capped) buf else buf.copyOf(offset)
    }

    private fun writeResponse(
        output: OutputStream,
        method: String,
        response: Response
    ) {
        val sb = StringBuilder()
        sb.append("HTTP/1.1 ").append(response.status).append(' ').append(response.statusText).append("\r\n")
        sb.append("Content-Type: ").append(response.contentType).append("\r\n")
        sb.append("Content-Length: ").append(response.body.size).append("\r\n")
        sb.append("Cache-Control: no-store, no-cache, must-revalidate\r\n")
        sb.append("Pragma: no-cache\r\n")
        sb.append("Access-Control-Allow-Origin: *\r\n")
        sb.append("Connection: close\r\n")
        sb.append("Date: ").append(httpDate()).append("\r\n")
        response.extraHeaders.forEach { (k, v) ->
            sb.append(k).append(": ").append(v).append("\r\n")
        }
        sb.append("\r\n")
        output.write(sb.toString().toByteArray(Charsets.ISO_8859_1))
        if (!method.equals("HEAD", ignoreCase = true) && response.body.isNotEmpty()) {
            output.write(response.body)
        }
        output.flush()
    }

    private fun readLine(input: InputStream): String? {
        val out = ByteArrayOutputStream()
        while (true) {
            val b = input.read()
            if (b < 0) return if (out.size() == 0) null else out.toString("ISO-8859-1")
            if (b == '\n'.code) {
                val bytes = out.toByteArray()
                val len = if (bytes.isNotEmpty() && bytes[bytes.size - 1] == '\r'.code.toByte()) bytes.size - 1 else bytes.size
                return String(bytes, 0, len, Charsets.ISO_8859_1)
            }
            if (out.size() > MAX_HEADER_LINE) return out.toString("ISO-8859-1")
            out.write(b)
        }
    }

    private fun textResponse(status: Int, statusText: String, text: String): Response =
        Response(status, statusText, "text/plain; charset=utf-8", text.toByteArray(Charsets.UTF_8))

    private fun decodePath(raw: String): String {
        val decoded = runCatching { URLDecoder.decode(raw.replace("+", "%2B"), "UTF-8") }.getOrDefault(raw)
        return decoded.replace('\u0000', ' ')
    }

    private fun escapeHtml(text: String): String = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    private fun httpDate(): String {
        val format = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss 'GMT'", Locale.US)
        format.timeZone = TimeZone.getTimeZone("GMT")
        return format.format(Date())
    }

    private data class Response(
        val status: Int,
        val statusText: String,
        val contentType: String,
        val body: ByteArray,
        val extraHeaders: Map<String, String> = emptyMap()
    )

    companion object {
        const val PREVIEW_PATH = "/__preview.html"
        const val STATUS_PATH = "/__falke/status"

        private const val MAX_HEADER_LINE = 16 * 1024
        private const val MAX_REQUEST_BODY_BYTES = 4 * 1024 * 1024
        private const val MAX_PROXY_BYTES = 32 * 1024 * 1024

        private val HOP_BY_HOP = setOf(
            "connection", "keep-alive", "proxy-authenticate", "proxy-authorization",
            "te", "trailer", "transfer-encoding", "upgrade", "accept-encoding"
        )

        /**
         * Поднимает сервер на свободном локальном порту 127.0.0.1.
         *
         * @param projectDir рабочая папка проекта (файлы раздаются как есть)
         * @param previewHtml склеенный HTML чата для `/__preview.html` (может быть null)
         * @param backendPort порт локального бэкенда проекта, если он запущен; иначе mock /api/...
         */
        fun start(
            projectDir: File,
            previewHtml: String? = null,
            backendPort: Int? = null
        ): PreviewLocalServer {
            if (!projectDir.exists()) projectDir.mkdirs()
            val socket = ServerSocket(
                0,
                32,
                InetAddress.getByName("127.0.0.1")
            )
            val server = PreviewLocalServer(socket, projectDir, previewHtml, backendPort)
            thread(start = true, isDaemon = true, name = "falke-preview-accept") {
                server.acceptLoop()
            }
            return server
        }

        fun mimeTypeFor(name: String): String {
            val ext = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
            return when (ext) {
                "html", "htm", "xhtml" -> "text/html; charset=utf-8"
                "css" -> "text/css; charset=utf-8"
                "js", "mjs", "cjs" -> "application/javascript; charset=utf-8"
                "json" -> "application/json; charset=utf-8"
                "map" -> "application/json; charset=utf-8"
                "xml" -> "application/xml; charset=utf-8"
                "txt", "md", "log" -> "text/plain; charset=utf-8"
                "csv" -> "text/csv; charset=utf-8"
                "svg" -> "image/svg+xml"
                "png" -> "image/png"
                "jpg", "jpeg" -> "image/jpeg"
                "gif" -> "image/gif"
                "webp" -> "image/webp"
                "bmp" -> "image/bmp"
                "ico" -> "image/x-icon"
                "mp3" -> "audio/mpeg"
                "wav" -> "audio/wav"
                "ogg" -> "audio/ogg"
                "m4a" -> "audio/mp4"
                "aac" -> "audio/aac"
                "mp4" -> "video/mp4"
                "webm" -> "video/webm"
                "woff" -> "font/woff"
                "woff2" -> "font/woff2"
                "ttf" -> "font/ttf"
                "otf" -> "font/otf"
                "wasm" -> "application/wasm"
                "pdf" -> "application/pdf"
                else -> "application/octet-stream"
            }
        }

        fun statusText(code: Int): String = when (code) {
            200 -> "OK"
            201 -> "Created"
            204 -> "No Content"
            301 -> "Moved Permanently"
            302 -> "Found"
            304 -> "Not Modified"
            400 -> "Bad Request"
            401 -> "Unauthorized"
            403 -> "Forbidden"
            404 -> "Not Found"
            405 -> "Method Not Allowed"
            500 -> "Internal Server Error"
            502 -> "Bad Gateway"
            else -> "Status"
        }
    }
}
