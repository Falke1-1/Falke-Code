package com.example.subq_code

import com.example.subq_code.ui.AppLanguage
import com.example.subq_code.ui.detectAppLanguage
import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageTest {

    @Test
    fun russianSystemLocaleSelectsRussian() {
        assertEquals(AppLanguage.RU, detectAppLanguage("ru", "ru"))
    }

    @Test
    fun russianResourceLanguageWinsOnChineseRom() {
        // iQOO/vivo OriginOS: Locale китайский, но язык приложения русский.
        assertEquals(AppLanguage.RU, detectAppLanguage("ru", "zh"))
    }

    @Test
    fun russianDefaultLocaleSelectsRussian() {
        assertEquals(AppLanguage.RU, detectAppLanguage("en", "ru"))
    }

    @Test
    fun regionSuffixIsIgnored() {
        assertEquals(AppLanguage.RU, detectAppLanguage("ru-RU", "zh-CN"))
    }

    @Test
    fun anyOtherLanguageFallsBackToEnglish() {
        assertEquals(AppLanguage.EN, detectAppLanguage("zh", "zh"))
        assertEquals(AppLanguage.EN, detectAppLanguage("de", "en"))
        assertEquals(AppLanguage.EN, detectAppLanguage(null, null))
    }

    @Test
    fun fromCodeOnlyAcceptsSupportedLanguages() {
        assertEquals(AppLanguage.RU, AppLanguage.fromCode("ru"))
        assertEquals(AppLanguage.EN, AppLanguage.fromCode("en-US"))
        assertEquals(null, AppLanguage.fromCode("kz"))
    }
}
