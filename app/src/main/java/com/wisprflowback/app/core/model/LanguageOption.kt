package com.wisprflowback.app.core.model

/**
 * Extensible catalog of supported dictation and read-aloud languages.
 * Additional languages can be appended here without changing service logic.
 */
data class LanguageOption(
    val code: String,
    val displayName: String,
    val nativeName: String,
    val speechRecognizerTag: String,
    val ttsLocaleTag: String,
    val supportsCodeSwitching: Boolean = false
)

object SupportedLanguages {
    const val AUTO_CODE = "auto"

    val AUTO = LanguageOption(
        code = AUTO_CODE,
        displayName = "Auto-detect (EN / HI / Hinglish)",
        nativeName = "Auto • स्वचालित",
        speechRecognizerTag = "en-IN",
        ttsLocaleTag = "en-IN",
        supportsCodeSwitching = true
    )

    val ENGLISH_IN = LanguageOption(
        code = "en-IN",
        displayName = "English (India)",
        nativeName = "English",
        speechRecognizerTag = "en-IN",
        ttsLocaleTag = "en-IN",
        supportsCodeSwitching = true
    )

    val ENGLISH_US = LanguageOption(
        code = "en-US",
        displayName = "English (US)",
        nativeName = "English (US)",
        speechRecognizerTag = "en-US",
        ttsLocaleTag = "en-US"
    )

    val HINDI = LanguageOption(
        code = "hi-IN",
        displayName = "Hindi",
        nativeName = "हिन्दी",
        speechRecognizerTag = "hi-IN",
        ttsLocaleTag = "hi-IN",
        supportsCodeSwitching = true
    )

    val HINGLISH = LanguageOption(
        code = "hinglish",
        displayName = "Hinglish (Code-switched)",
        nativeName = "Hinglish",
        speechRecognizerTag = "en-IN",
        ttsLocaleTag = "en-IN",
        supportsCodeSwitching = true
    )

    val all: List<LanguageOption> = listOf(AUTO, HINGLISH, ENGLISH_IN, ENGLISH_US, HINDI)

    fun fromCode(code: String): LanguageOption =
        all.firstOrNull { it.code == code } ?: AUTO
}

enum class ScriptKind {
    ENGLISH,
    HINDI,
    HINGLISH
}

data class SpeechSegment(
    val text: String,
    val script: ScriptKind,
    val localeTag: String
)
