package com.example.subq_code.data

/** Тембр голоса: мягкий женский или нейтрально-мужской. */
enum class VoiceTimbre { FEMALE_SOFT, MALE_NEUTRAL }

/** Движок озвучки: платный нейросетевой ElevenLabs или бесплатный системный Google TTS. */
enum class VoiceEngineKind { ELEVENLABS, GOOGLE }

/**
 * Один голос «Голосового чата».
 * [elevenId] заполнен для голосов ElevenLabs, [ttsVoiceName] — для системных
 * голосов Google. Edge и системный TTS остаются фолбэком для ElevenLabs.
 */
data class VoiceProfile(
    val id: String,
    val name: String,
    val tagline: String,
    val timbre: VoiceTimbre,
    val edgeVoice: String,
    val openAiVoice: String,
    val ratePercent: Int,
    val pitchHz: Int,
    val engine: VoiceEngineKind = VoiceEngineKind.ELEVENLABS,
    val elevenId: String? = null,
    val ttsVoiceName: String? = null
) {
    /** Женский или мягкий голос: у жучка милая мордочка с румянцем. */
    val isSoft: Boolean get() = timbre == VoiceTimbre.FEMALE_SOFT

    /** Готовый фрагмент SSML-prosody для Edge Neural TTS. */
    val edgeProsody: String
        get() = "rate='${signed(ratePercent)}%' pitch='${signed(pitchHz)}Hz' volume='+0%'"

    /** Множитель высоты для системного TextToSpeech (1.0 — натуральный). */
    val ttsPitch: Float get() = (1f + pitchHz / 100f).coerceIn(0.5f, 2f)

    /** Множитель скорости для системного TextToSpeech. */
    val ttsRate: Float get() = (1f + ratePercent / 100f).coerceIn(0.5f, 2f)

    private fun signed(value: Int): String = if (value >= 0) "+$value" else "$value"
}

object VoiceCatalog {

    /**
     * Десять проверенных встроенных голосов ElevenLabs (Free API): работают
     * на бесплатном ключе сразу. Женские дают жучку милую мордочку,
     * мужские — живые глазки.
     */
    val freeVoices: List<VoiceProfile> = listOf(
        premade("Jessica", "cgSgspJ2msm6clMCkdW9", female = true),
        premade("Laura", "FGY2WhTYpPnrIDTdsKH5", female = true),
        premade("Bella", "hpp4J3VqNfWAUOO0d1Us", female = true),
        premade("Sarah", "EXAVITQu4vr4xnSDxMaL", female = true),
        premade("Lily", "pFZP5JQG7iQjIQuC4Bku", female = true),
        premade("Brian", "nPczCjzI2devNBz1zQrb", female = false),
        premade("Chris", "iP95p4xoKVk53GoZ742B", female = false),
        premade("Eric", "cjVigY5qzO86Huf0OWal", female = false),
        premade("Charlie", "IKne3meq5aSn9XLyUdCD", female = false),
        premade("George", "JBFqnCBsd6RMkjVDRZzb", female = false)
    )

    /** Четыре пресета тембра/скорости для бесплатного Google TTS. */
    val googlePresets: List<VoiceProfile> = listOf(
        googlePreset("Google Мягкий женский", pitch = 8, rate = -5, female = true),
        googlePreset("Google Бодрый женский", pitch = 15, rate = 12, female = true),
        googlePreset("Google Спокойный мужской", pitch = -10, rate = -8, female = false),
        googlePreset("Google Глубокий мужской", pitch = -22, rate = -10, female = false)
    )

    /** Системный русский голос Android (имя из tts.voices) → профиль Google-движка. */
    fun googleSystemVoice(voiceName: String, female: Boolean): VoiceProfile = VoiceProfile(
        id = "g_sys_${if (female) "f" else "m"}_$voiceName",
        name = voiceName,
        tagline = "Google TTS",
        timbre = if (female) VoiceTimbre.FEMALE_SOFT else VoiceTimbre.MALE_NEUTRAL,
        edgeVoice = if (female) "ru-RU-SvetlanaNeural" else "ru-RU-DmitryNeural",
        openAiVoice = if (female) "nova" else "onyx",
        ratePercent = 0,
        pitchHz = 0,
        engine = VoiceEngineKind.GOOGLE,
        ttsVoiceName = voiceName
    )

    fun byId(id: String): VoiceProfile {
        (freeVoices + googlePresets).firstOrNull { it.id == id }?.let { return it }
        if (id.startsWith("g_sys_")) {
            val female = id.startsWith("g_sys_f_")
            val name = id.removePrefix(if (female) "g_sys_f_" else "g_sys_m_")
            return googleSystemVoice(name, female)
        }
        return freeVoices.first()
    }

    fun next(id: String): VoiceProfile {
        val list = freeVoices + googlePresets
        val index = list.indexOfFirst { it.id == id }
        return list[(index + 1).mod(list.size)]
    }

    /** Короткая фраза-превью голоса. */
    fun sampleLine(voice: VoiceProfile): String =
        "Привет! Меня зовут ${voice.name} — ${voice.tagline} голос. Так я звучаю в голосовом чате."

    private fun premade(name: String, voiceId: String, female: Boolean): VoiceProfile =
        VoiceProfile(
            id = "el_$voiceId",
            name = name,
            tagline = "Free API",
            timbre = if (female) VoiceTimbre.FEMALE_SOFT else VoiceTimbre.MALE_NEUTRAL,
            edgeVoice = if (female) "ru-RU-SvetlanaNeural" else "ru-RU-DmitryNeural",
            openAiVoice = if (female) "nova" else "onyx",
            ratePercent = 0,
            pitchHz = 0,
            engine = VoiceEngineKind.ELEVENLABS,
            elevenId = voiceId
        )

    private fun googlePreset(name: String, pitch: Int, rate: Int, female: Boolean): VoiceProfile =
        VoiceProfile(
            id = "g_preset_${name.lowercase().replace(' ', '_')}",
            name = name,
            tagline = "Google TTS",
            timbre = if (female) VoiceTimbre.FEMALE_SOFT else VoiceTimbre.MALE_NEUTRAL,
            edgeVoice = if (female) "ru-RU-SvetlanaNeural" else "ru-RU-DmitryNeural",
            openAiVoice = if (female) "nova" else "onyx",
            ratePercent = rate,
            pitchHz = pitch,
            engine = VoiceEngineKind.GOOGLE
        )
}
