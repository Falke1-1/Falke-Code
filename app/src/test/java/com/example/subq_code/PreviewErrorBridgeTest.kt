package com.example.subq_code

import com.example.subq_code.data.PreviewErrorBridge
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Проверки моста ошибок и фонового shim'а живого предпросмотра. */
class PreviewErrorBridgeTest {

    @Test
    fun injectsBridgeBeforeUserScriptsWithErrorHandlersAndRootBackgroundShim() {
        val html = """
            <!DOCTYPE html>
            <html><head><title>Game</title></head>
            <body><script>console.log('user');</script></body></html>
        """.trimIndent()
        val injected = PreviewErrorBridge.inject(html)
        val bridgeIndex = injected.indexOf(PreviewErrorBridge.MARKER_ATTRIBUTE)
        val userScriptIndex = injected.indexOf("<script>console.log('user');</script>")
        assertTrue(bridgeIndex >= 0)
        assertTrue(userScriptIndex > bridgeIndex)
        assertTrue(injected.contains("window.onerror"))
        assertTrue(injected.contains("unhandledrejection"))
        assertTrue(injected.contains("__falke_root_background"))
        assertTrue(injected.contains("gradient"))
        assertTrue(injected.contains("window.innerHeight"))
        assertTrue(injected.contains("width', vw + 'px'"))
        assertTrue(injected.indexOf("data-falke-bridge") < injected.indexOf("</head>"))
    }

    @Test
    fun injectIsIdempotent() {
        val html = "<html><head></head><body>Hi</body></html>"
        val once = PreviewErrorBridge.inject(html)
        val twice = PreviewErrorBridge.inject(once)
        assertEquals(once, twice)
        assertEquals(1, Regex("data-falke-bridge").findAll(twice).count())
    }

    @Test
    fun injectWrapsFragmentWithoutHead() {
        val injected = PreviewErrorBridge.inject("<div>Hello</div>")
        assertTrue(injected.contains(PreviewErrorBridge.MARKER_ATTRIBUTE))
        assertTrue(injected.contains("<div>Hello</div>"))
    }
}
