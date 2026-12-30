package com.example.subq_code.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Единый источник актуальной даты и года для главного агента, субагентов и веб-поиска.
 *
 * База — системная дата Android. При первом сетевом запросе ответ содержит HTTP-заголовок
 * `Date`: если часы устройства сбиты сильнее [CLOCK_SKEW_TOLERANCE_MS], доверяем заголовку
 * и дальше используем его как актуальную дату. Если сети нет, остаётся системная дата.
 */
object CurrentDateContext {

    /** Допустимое расхождение часов устройства с HTTP Date, после которого верим серверу. */
    const val CLOCK_SKEW_TOLERANCE_MS: Long = 10 * 60 * 1000L

    const val SOURCE_SYSTEM = "системная дата Android"
    const val SOURCE_HTTP = "HTTP-заголовок Date"

    data class DateStamp(
        val epochMs: Long,
        val iso: String,
        val human: String,
        val year: Int,
        val source: String
    ) {
        /** Короткая строка для промпта и логов. */
        val short: String get() = "$iso (год $year)"
    }

    @Volatile
    private var networkEpochMs: Long? = null

    @Volatile
    private var networkObserved: Boolean = false

    private val monthsRu = arrayOf(
        "января", "февраля", "марта", "апреля", "мая", "июня",
        "июля", "августа", "сентября", "октября", "ноября", "декабря"
    )

    /**
     * Маркеры тем, где пользователь ждёт свежих данных: версии SDK, модели, новости,
     * документация, релизы. Для таких запросов год подставляется или обновляется автоматически.
     */
    private val freshnessMarkers = listOf(
        "последн", "свеж", "актуальн", "новост", "новин", "обнов", "релиз", "вышел",
        "выход", "верси", "документац", "текущ", "сейчас",
        "latest", "newest", "current", "fresh", "news", "release", "update", "changelog",
        "version", "docs", "documentation", "sdk", "api", "model", "модел", "llm",
        "нейросет", "gpt", "claude", "gemini", "deepseek", "qwen", "llama",
        "mistral", "kotlin", "compose", "gradle", "python", "node", "npm", "pip",
        "library", "библиотек", "framework", "фреймворк"
    )

    private val yearRegex = Regex("""(?<!\d)(?:19|20)\d{2}(?!\d)""")

    /** Актуальная дата с учётом уже полученного HTTP Date (если часы были сбиты). */
    fun current(
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): DateStamp {
        val httpEpoch = networkEpochMs
        return if (httpEpoch != null && kotlin.math.abs(httpEpoch - nowMs) > CLOCK_SKEW_TOLERANCE_MS) {
            stampFromEpoch(httpEpoch, SOURCE_HTTP, timeZone)
        } else {
            stampFromEpoch(nowMs, SOURCE_SYSTEM, timeZone)
        }
    }

    /** Дата была ли уже сверена с сетевым HTTP-заголовком Date. */
    fun isNetworkVerified(): Boolean = networkObserved

    /**
     * Разбирает HTTP-заголовок Date (RFC 1123) в миллисекунды эпохи. Понимает также
     * старые форматы RFC 850 и asctime на случай нестандартных серверов.
     */
    fun parseHttpDate(header: String?): Long? {
        val raw = header?.trim().orEmpty()
        if (raw.isEmpty()) return null
        val patterns = arrayOf(
            "EEE, dd MMM yyyy HH:mm:ss zzz",
            "EEEE, dd-MMM-yy HH:mm:ss zzz",
            "EEE MMM d HH:mm:ss yyyy"
        )
        for (pattern in patterns) {
            val parsed = runCatching {
                val format = SimpleDateFormat(pattern, Locale.US).apply {
                    isLenient = false
                    timeZone = TimeZone.getTimeZone("GMT")
                }
                format.parse(raw)?.time
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }

    /**
     * Фиксирует HTTP-заголовок Date из первого сетевого ответа.
     * Возвращает актуальную дату после сверки.
     */
    fun observeHttpDate(
        header: String?,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): DateStamp {
        val parsed = parseHttpDate(header)
        if (parsed == null) return current(nowMs, timeZone)
        networkEpochMs = parsed
        networkObserved = true
        return current(nowMs, timeZone)
    }

    /** Сброс состояния (нужен юнит-тестам и смене сетевого окружения). */
    fun reset() {
        networkEpochMs = null
        networkObserved = false
    }

    /** Нужно ли автоматически подставлять текущий год в поисковый запрос. */
    fun isFreshnessQuery(query: String): Boolean {
        val lower = query.lowercase(Locale.ROOT)
        if (lower.isBlank()) return false
        return freshnessMarkers.any { lower.contains(it) }
    }

    /**
     * Автоматическая подстановка актуального года в поисковые запросы о свежих версиях SDK,
     * моделей, новостей и документации. Для обычных запросов ничего не меняет.
     */
    fun applyToQuery(query: String, stamp: DateStamp = current()): String {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return trimmed
        if (!isFreshnessQuery(trimmed)) return trimmed
        val year = stamp.year.toString()
        val withYear = if (yearRegex.containsMatchIn(trimmed)) {
            yearRegex.replace(trimmed) { match ->
                val value = match.value.toIntOrNull()
                // Заменяем устаревшие/любые годы на актуальный, кроме уже актуального.
                if (value == stamp.year) match.value else year
            }
        } else {
            "$trimmed $year"
        }
        return withYear.replace(Regex("""[ \t]{2,}"""), " ").trim()
    }

    /** Жёсткое правило + актуальная дата для системного промпта главного агента и субагентов. */
    fun promptBlock(stamp: DateStamp = current()): String =
        "АКТУАЛЬНАЯ ДАТА И ГОД (обязательная сверка): сегодня ${stamp.human} (${stamp.iso}), " +
            "текущий год ${stamp.year}. Источник: ${stamp.source}.\n" +
            "ЖЁСТКОЕ ПРАВИЛО: перед любым поиском в интернете (web_search, fetch_url) сверяй " +
            "точную текущую дату и год — системная дата Android и уточнение по HTTP-заголовку Date " +
            "при первом сетевом запросе, если время на устройстве сбито. В каждом поисковом запросе " +
            "о свежих версиях SDK, моделей, новостей и документации обязательно указывай текущий год " +
            "${stamp.year} (например: «последняя версия SDK ${stamp.year}»). Никогда не опирайся " +
            "на устаревшие данные прошлых лет."

    /** Готовая строка для статуса/лога. */
    fun statusLine(stamp: DateStamp = current()): String =
        "Дата: ${stamp.iso}, год ${stamp.year} · источник: ${stamp.source}"

    private fun stampFromEpoch(epochMs: Long, source: String, timeZone: TimeZone): DateStamp {
        val calendar = Calendar.getInstance(timeZone).apply { timeInMillis = epochMs }
        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH)
        val day = calendar.get(Calendar.DAY_OF_MONTH)
        val iso = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, day)
        val human = "$day ${monthsRu[month]} $year года"
        return DateStamp(epochMs = epochMs, iso = iso, human = human, year = year, source = source)
    }
}
