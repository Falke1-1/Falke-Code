package com.example.subq_code.mcp

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Имена MCP-инструментов и политика доступа.
 *
 * Пространство имён: mcp__<server>__<tool>, только a-zA-Z0-9_-, не длиннее 64
 * символов. Имя детерминировано, поэтому список инструментов сессии можно
 * отсортировать и сравнить между запусками.
 */
object McpNaming {
    const val PREFIX = "mcp__"
    const val SEPARATOR = "__"
    const val MAX_TOOL_NAME = 64
    const val TIMEOUT_MS = 30_000L

    fun sanitize(raw: String): String = raw.trim()
        .replace(Regex("[^a-zA-Z0-9_-]"), "_")
        .trim('_')
        .ifEmpty { "server" }

    fun toolName(serverName: String, toolName: String): String {
        val server = sanitize(serverName)
        val tool = sanitize(toolName)
        val prefix = "$PREFIX$server$SEPARATOR"
        if (prefix.length + tool.length <= MAX_TOOL_NAME) return prefix + tool

        val room = MAX_TOOL_NAME - PREFIX.length - server.length - SEPARATOR.length
        if (room >= 1) return prefix + tool.take(room)

        val maxServer = MAX_TOOL_NAME - PREFIX.length - SEPARATOR.length - 1
        return "$PREFIX${server.take(maxServer)}$SEPARATOR${tool.take(1)}"
    }

    /** Стабильный порядок инструментов сессии: по имени, без учёта регистра. */
    fun sorted(names: Collection<String>): List<String> =
        names.sortedWith(String.CASE_INSENSITIVE_ORDER.thenBy { it })

    /** Неизвестные и изменяющие данные MCP-инструменты требуют карточки подтверждения. */
    fun requiresConfirmation(isKnown: Boolean, isMutating: Boolean): Boolean = !isKnown || isMutating

    /** Ключ секрета в зашифрованном хранилище: по имени сервера, не по URL. */
    fun secretKey(serverName: String): String = "mcp_token_${serverName.trim().lowercase()}"
}

/**
 * AES-256-GCM для MCP-токенов и заголовков авторизации. Ключ приходит из
 * Android Keystore в приложении; в тестах используется обычный SecretKey.
 * Формат: hex(IV[12] + ciphertext + tag) — без зависимостей от Base64,
 * поэтому одинаково работает на API 24 и в JVM-тестах.
 */
object McpSecrets {
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_SIZE = 12
    private const val TAG_BITS = 128
    private val random = SecureRandom()

    fun encrypt(plain: String, key: SecretKey): String {
        val iv = ByteArray(IV_SIZE).also(random::nextBytes)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        val encrypted = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        return (iv + encrypted).toHex()
    }

    fun decrypt(encoded: String, key: SecretKey): String? = runCatching {
        val data = encoded.hexToBytes()
        require(data.size > IV_SIZE)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, data.copyOfRange(0, IV_SIZE)))
        String(cipher.doFinal(data.copyOfRange(IV_SIZE, data.size)), Charsets.UTF_8)
    }.getOrNull()

    private fun ByteArray.toHex(): String =
        joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }

    private fun String.hexToBytes(): ByteArray {
        require(length % 2 == 0)
        return ByteArray(length / 2) { index ->
            substring(index * 2, index * 2 + 2).toInt(16).toByte()
        }
    }
}
