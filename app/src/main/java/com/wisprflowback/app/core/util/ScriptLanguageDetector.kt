package com.wisprflowback.app.core.util

import com.wisprflowback.app.core.model.ScriptKind
import com.wisprflowback.app.core.model.SpeechSegment

/**
 * Lightweight, zero-latency script and language detector tailored for English,
 * Hindi (Devanagari), and Hinglish (Romanized Hindi code-switched with English).
 *
 * Used to:
 * 1) Split TTS text into segments so Devanagari Hindi reads in a Hindi voice
 *    and English reads in an English voice automatically.
 * 2) Tag dictation history with accurate language codes.
 */
object ScriptLanguageDetector {

    private val sentenceSplitRegex = Regex("(?<=[.!?।\\n])\\s+")

    /**
     * Common high-frequency Romanized Hindi function words that strongly
     * indicate Hinglish when mixed with Latin English words.
     */
    private val romanHindiTokens = setOf(
        "hai", "hain", "hoon", "hun", "tha", "thi", "the", "hoga", "hogi", "honge",
        "nahi", "nahin", "mat", "kya", "kyun", "kyu", "kaise", "kaisa", "kaisi",
        "kab", "kahan", "kaun", "kitna", "kitni", "mera", "meri", "mere",
        "tera", "teri", "tere", "humara", "hamara", "apna", "apni", "apne",
        "mujhe", "tujhe", "usse", "unhe", "hame", "hum", "tum", "aap", "yeh", "woh",
        "bhai", "yaar", "dost", "abhi", "aaj", "kal", "parso", "subah", "shaam", "raat",
        "kar", "karo", "karna", "karni", "karke", "karta", "karti", "raha", "rahi", "rahe",
        "gaya", "gayi", "gaye", "aaya", "aayi", "aaye", "chalo", "chal", "dekh", "dekho",
        "batao", "bata", "sun", "suno", "bohot", "bahut", "thoda", "zyada", "accha", "acha",
        "theek", "thik", "bilkul", "shukriya", "dhanyavad", "bas", "toh", "phir", "fir",
        "lekin", "magar", "aur", "matlab", "samajh", "milega", "milte", "paise", "ghar",
        "kaam", "baat", "bhej", "bhejo", "bhejna", "wala", "wali", "wale", "liye", "saath",
        "mein", "par", "se", "ko", "ne", "ka", "ki", "ke", "bhi", "hi", "sirf"
    )

    fun containsDevanagari(text: String): Boolean =
        text.any { it in '\u0900'..'\u097F' }

    fun devanagariRatio(text: String): Float {
        var devanagari = 0
        var letters = 0
        for (ch in text) {
            if (ch.isLetter()) {
                letters++
                if (ch in '\u0900'..'\u097F') devanagari++
            }
        }
        return if (letters == 0) 0f else devanagari.toFloat() / letters.toFloat()
    }

    fun detectScript(text: String): ScriptKind {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return ScriptKind.ENGLISH

        val devRatio = devanagariRatio(trimmed)
        if (devRatio >= 0.6f) return ScriptKind.HINDI
        if (devRatio > 0.1f) return ScriptKind.HINGLISH

        val tokens = trimmed.lowercase()
            .split(Regex("[^a-z]+"))
            .filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return ScriptKind.ENGLISH

        val hindiHits = tokens.count { it in romanHindiTokens }
        val ratio = hindiHits.toFloat() / tokens.size.toFloat()
        return when {
            hindiHits >= 2 && ratio >= 0.18f -> ScriptKind.HINGLISH
            hindiHits >= 1 && tokens.size <= 3 -> ScriptKind.HINGLISH
            else -> ScriptKind.ENGLISH
        }
    }

    fun recommendedLanguageCode(text: String): String = when (detectScript(text)) {
        ScriptKind.HINDI -> "hi-IN"
        ScriptKind.HINGLISH -> "hinglish"
        ScriptKind.ENGLISH -> "en-IN"
    }

    /**
     * Splits text into sentence/paragraph chunks and assigns the best TTS locale
     * to each chunk. Hinglish Romanized text uses `en-IN` voice so English-Indian
     * pronunciation sounds natural rather than spelling out letters.
     */
    fun segmentForTts(
        text: String,
        preferredLocaleTag: String = "auto",
        autoDetect: Boolean = true
    ): List<SpeechSegment> {
        val cleaned = text.replace(Regex("[ \t]+"), " ").trim()
        if (cleaned.isEmpty()) return emptyList()

        if (!autoDetect && preferredLocaleTag != "auto") {
            val script = when {
                preferredLocaleTag.startsWith("hi") -> ScriptKind.HINDI
                preferredLocaleTag == "hinglish" -> ScriptKind.HINGLISH
                else -> ScriptKind.ENGLISH
            }
            val locale = if (preferredLocaleTag == "hinglish") "en-IN" else preferredLocaleTag
            return cleaned.split(Regex("\\n+"))
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .map { SpeechSegment(it, script, locale) }
        }

        val rawChunks = cleaned.split(sentenceSplitRegex)
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val segments = mutableListOf<SpeechSegment>()
        for (chunk in rawChunks) {
            val devRatio = devanagariRatio(chunk)
            // Split mixed single sentences where Devanagari and Latin appear in long runs.
            if (devRatio in 0.15f..0.85f && chunk.length > 24) {
                segments += splitByScriptRuns(chunk)
            } else {
                val script = detectScript(chunk)
                val locale = when (script) {
                    ScriptKind.HINDI -> "hi-IN"
                    ScriptKind.HINGLISH -> "en-IN"
                    ScriptKind.ENGLISH -> if (preferredLocaleTag.startsWith("en-US")) "en-US" else "en-IN"
                }
                segments += SpeechSegment(chunk, script, locale)
            }
        }
        return mergeTinySegments(segments)
    }

    private fun splitByScriptRuns(sentence: String): List<SpeechSegment> {
        val words = sentence.split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()

        val result = mutableListOf<SpeechSegment>()
        var currentIsDevanagari = containsDevanagari(words.first())
        val buffer = mutableListOf<String>()

        for (word in words) {
            val wordHasDev = containsDevanagari(word)
            val wordIsPunctOnly = word.none { it.isLetterOrDigit() }
            if (wordIsPunctOnly || wordHasDev == currentIsDevanagari) {
                buffer += word
            } else {
                if (buffer.isNotEmpty()) {
                    val joined = buffer.joinToString(" ")
                    result += SpeechSegment(
                        text = joined,
                        script = if (currentIsDevanagari) ScriptKind.HINDI else ScriptKind.ENGLISH,
                        localeTag = if (currentIsDevanagari) "hi-IN" else "en-IN"
                    )
                }
                buffer.clear()
                currentIsDevanagari = wordHasDev
                buffer += word
            }
        }
        if (buffer.isNotEmpty()) {
            val joined = buffer.joinToString(" ")
            result += SpeechSegment(
                text = joined,
                script = if (currentIsDevanagari) ScriptKind.HINDI else ScriptKind.ENGLISH,
                localeTag = if (currentIsDevanagari) "hi-IN" else "en-IN"
            )
        }
        return result
    }

    private fun mergeTinySegments(segments: List<SpeechSegment>): List<SpeechSegment> {
        if (segments.size <= 1) return segments
        val merged = mutableListOf<SpeechSegment>()
        for (segment in segments) {
            val last = merged.lastOrNull()
            if (last != null && last.localeTag == segment.localeTag && last.text.length + segment.text.length < 180) {
                merged[merged.lastIndex] = last.copy(text = "${last.text} ${segment.text}")
            } else {
                merged += segment
            }
        }
        return merged
    }
}
