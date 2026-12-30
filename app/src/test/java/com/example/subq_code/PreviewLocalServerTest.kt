package com.example.subq_code

import com.example.subq_code.data.PreviewErrorBridge
import com.example.subq_code.data.PreviewLocalServer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URL
import java.nio.file.Files
import kotlin.concurrent.thread

/** Проверки локального HTTP-сервера предпросмотра: статика, склейка, mock и proxy /api/.... */
class PreviewLocalServerTest {

    private lateinit var projectDir: File
    private var server: PreviewLocalServer? = null
    private var backendSocket: ServerSocket? = null

    private val previewHtml = """
        <!DOCTYPE html>
        <html>
        <head><title>Falke</title></head>
        <body><div id="app">Привет</div><script>console.log('ok');</script></body>
        </html>
    """.trimIndent()

    @Before
    fun setUp() {
        projectDir = Files.createTempDirectory("falke_preview_test").toFile()
        File(projectDir, "index.html").writeText(
            "<!DOCTYPE html><html><head><link rel=\"stylesheet\" href=\"style.css\"></head>" +
                "<body><h1>Index</h1><script src=\"app.js\"></script></body></html>"
        )
        File(projectDir, "style.css").writeText("body { background: #07090F; color: #E8ECF4; }")
        File(projectDir, "app.js").writeText("console.log('app');")
        File(projectDir, "data.json").writeText("""{"hello":"world"}""")
        File(projectDir, "pic.png").writeBytes(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1, 2, 3))
        File(projectDir, "song.mp3").writeBytes(byteArrayOf(0x49, 0x44, 0x33, 4, 5, 6))
    }

    @After
    fun tearDown() {
        server?.stop()
        runCatching { backendSocket?.close() }
        projectDir.deleteRecursively()
    }

    private data class Reply(val status: Int, val contentType: String?, val bytes: ByteArray) {
        val text: String get() = String(bytes, Charsets.UTF_8)
    }

    private fun request(
        url: String,
        method: String = "GET",
        body: ByteArray? = null,
        contentType: String? = null
    ): Reply {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 4000
        connection.readTimeout = 6000
        connection.requestMethod = method
        if (contentType != null) connection.setRequestProperty("Content-Type", contentType)
        if (body != null) {
            connection.doOutput = true
            connection.outputStream.use { it.write(body) }
        }
        val status = connection.responseCode
        val ct = connection.contentType
        val stream = if (status in 200..399) connection.inputStream else connection.errorStream
        val bytes = stream?.use { it.readBytes() } ?: ByteArray(0)
        connection.disconnect()
        return Reply(status, ct, bytes)
    }

    @Test
    fun servesAssembledPreviewWithErrorBridge() {
        server = PreviewLocalServer.start(projectDir, previewHtml)
        val reply = request(server!!.previewUrl)
        assertEquals(200, reply.status)
        assertTrue(reply.contentType.orEmpty().startsWith("text/html"))
        assertTrue(reply.text.contains(PreviewErrorBridge.MARKER_ATTRIBUTE))
        assertTrue(reply.text.contains("window.FalkePreview"))
        assertTrue(reply.text.contains("unhandledrejection"))
        assertTrue(reply.text.contains("<div id=\"app\">Привет</div>"))
        assertTrue(reply.text.indexOf("data-falke-bridge") < reply.text.indexOf("</head>"))
    }

    @Test
    fun servesProjectFilesWithCorrectMimeTypes() {
        server = PreviewLocalServer.start(projectDir, previewHtml)
        val base = server!!.baseUrl

        val index = request("$base/index.html")
        assertEquals(200, index.status)
        assertTrue(index.contentType.orEmpty().startsWith("text/html"))
        assertTrue(index.text.contains("<h1>Index</h1>"))
        assertTrue("Мост ошибок должен быть и в index.html", index.text.contains("data-falke-bridge=\"1\""))

        val css = request("$base/style.css")
        assertEquals(200, css.status)
        assertTrue(css.contentType.orEmpty().startsWith("text/css"))
        assertEquals("body { background: #07090F; color: #E8ECF4; }", css.text)

        val js = request("$base/app.js")
        assertEquals(200, js.status)
        assertTrue(js.contentType.orEmpty().contains("javascript"))
        assertEquals("console.log('app');", js.text)

        val json = request("$base/data.json")
        assertEquals(200, json.status)
        assertTrue(json.contentType.orEmpty().startsWith("application/json"))
        assertEquals("world", JSONObject(json.text).getString("hello"))

        val png = request("$base/pic.png")
        assertEquals(200, png.status)
        assertEquals("image/png", png.contentType)
        assertArrayEquals(byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 1, 2, 3), png.bytes)

        val mp3 = request("$base/song.mp3")
        assertEquals(200, mp3.status)
        assertEquals("audio/mpeg", mp3.contentType)
        assertArrayEquals(byteArrayOf(0x49, 0x44, 0x33, 4, 5, 6), mp3.bytes)

        val root = request("$base/")
        assertEquals(200, root.status)
        assertTrue(root.text.contains("<h1>Index</h1>"))
    }

    @Test
    fun rejectsPathTraversal() {
        val outside = File(projectDir.parentFile, "secret_falke_${System.nanoTime()}.txt")
        outside.writeText("secret")
        try {
            server = PreviewLocalServer.start(projectDir, previewHtml)
            val reply = request("${server!!.baseUrl}/%2e%2e/${outside.name}")
            assertEquals(403, reply.status)
        } finally {
            outside.delete()
        }
    }

    @Test
    fun mockApiRouterAnswersGetAndPost() {
        server = PreviewLocalServer.start(projectDir, previewHtml)
        val base = server!!.baseUrl

        val get = request("$base/api/users?role=admin")
        assertEquals(200, get.status)
        assertTrue(get.contentType.orEmpty().startsWith("application/json"))
        val getJson = JSONObject(get.text)
        assertEquals(true, getJson.getBoolean("ok"))
        assertEquals(true, getJson.getBoolean("mock"))
        assertEquals("GET", getJson.getString("method"))
        assertEquals("/api/users", getJson.getString("path"))
        assertEquals("role=admin", getJson.getString("query"))

        val post = request(
            "$base/api/echo",
            method = "POST",
            body = """{"name":"Falke"}""".toByteArray(Charsets.UTF_8),
            contentType = "application/json"
        )
        assertEquals(200, post.status)
        val postJson = JSONObject(post.text)
        assertEquals("POST", postJson.getString("method"))
        assertEquals("Falke", postJson.getJSONObject("body").getString("name"))

        val status = request("$base${PreviewLocalServer.STATUS_PATH}")
        assertEquals(200, status.status)
        val statusJson = JSONObject(status.text)
        assertEquals("mock", statusJson.getString("backendMode"))
        assertEquals(true, statusJson.getBoolean("previewReady"))
    }

    @Test
    fun proxiesApiToLocalBackendWhenAvailable() {
        backendSocket = ServerSocket(0, 4, InetAddress.getByName("127.0.0.1"))
        val backendPort = backendSocket!!.localPort
        val backendThread = thread(start = true, isDaemon = true) {
            while (!backendSocket!!.isClosed) {
                val accepted = runCatching { backendSocket!!.accept() }.getOrNull() ?: break
                runCatching {
                    accepted.use { socket ->
                        val reader = socket.getInputStream().bufferedReader(Charsets.ISO_8859_1)
                        var requestLine = reader.readLine()
                        while (requestLine != null) {
                            if (requestLine.isEmpty()) break
                            requestLine = reader.readLine()
                        }
                        val body = """{"backend":true,"from":"python"}"""
                        val response = "HTTP/1.1 201 Created\r\n" +
                            "Content-Type: application/json; charset=utf-8\r\n" +
                            "Content-Length: ${body.toByteArray().size}\r\n" +
                            "Connection: close\r\n\r\n" + body
                        socket.getOutputStream().write(response.toByteArray(Charsets.ISO_8859_1))
                        socket.getOutputStream().flush()
                    }
                }
            }
        }
        server = PreviewLocalServer.start(projectDir, previewHtml, backendPort = backendPort)
        val reply = request("${server!!.baseUrl}/api/items")
        assertEquals(201, reply.status)
        assertTrue(reply.contentType.orEmpty().startsWith("application/json"))
        val json = JSONObject(reply.text)
        assertEquals(true, json.getBoolean("backend"))
        assertEquals("python", json.getString("from"))

        val status = request("${server!!.baseUrl}${PreviewLocalServer.STATUS_PATH}")
        assertEquals("backend:$backendPort", JSONObject(status.text).getString("backendMode"))
        backendThread.join(200)
    }

    @Test
    fun unreachableBackendFallsBackToMock() {
        // Заранее закрытый порт: прокси получит отказ и отдаст mock-ответ.
        val freePort = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1")).use { it.localPort }
        server = PreviewLocalServer.start(projectDir, previewHtml, backendPort = freePort)
        val reply = request("${server!!.baseUrl}/api/data")
        assertEquals(200, reply.status)
        val json = JSONObject(reply.text)
        assertEquals(true, json.getBoolean("mock"))
        assertEquals(true, json.getString("message").contains("mock-роутер"))
    }
}
