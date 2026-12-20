package com.example.subq_code.ui

import androidx.compose.runtime.staticCompositionLocalOf

/** Язык интерфейса Falke Code. */
enum class AppLanguage(val code: String) {
    RU("ru"),
    EN("en");

    companion object {
        fun fromCode(code: String?): AppLanguage? = when (code?.trim()?.lowercase()?.substringBefore('-')) {
            "ru" -> RU
            "en" -> EN
            else -> null
        }
    }
}

/**
 * Язык по умолчанию: русский, если русский стоит хотя бы в конфигурации ресурсов
 * или в Locale по умолчанию, иначе английский.
 *
 * Проверяются оба источника: на прошивках iQOO/vivo OriginOS системный Locale
 * может быть китайским, а язык приложения (resources configuration) — русским.
 */
fun detectAppLanguage(resourcesLanguage: String?, localeLanguage: String?): AppLanguage {
    val candidates = listOf(resourcesLanguage, localeLanguage)
    return if (candidates.any { AppLanguage.fromCode(it) == AppLanguage.RU }) {
        AppLanguage.RU
    } else {
        AppLanguage.EN
    }
}

/**
 * Лёгкая локализация на месте: `t("Сохранить", "Save")`.
 * Нет перевода для строки — остаётся русский оригинал.
 */
class AppStrings(val language: AppLanguage) {
    fun t(ru: String, en: String): String = if (language == AppLanguage.EN) en else ru
}

val LocalAppStrings = staticCompositionLocalOf { AppStrings(AppLanguage.RU) }
