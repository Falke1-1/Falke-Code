package com.example.subq_code.data

/**
 * Визуальный режим интерфейса:
 * - Liquid Glass: полупрозрачные стеклянные карточки и мягкие градиенты;
 * - Pro Terminal: плотные панели, острые углы и моноширинные акценты.
 */
enum class AppTheme(val id: String, val label: String) {
    LIQUID_GLASS("glass", "Liquid Glass"),
    PRO_TERMINAL("terminal", "Pro Terminal");

    companion object {
        fun fromId(id: String?): AppTheme =
            entries.firstOrNull { it.id == id?.trim()?.lowercase() } ?: LIQUID_GLASS
    }
}
