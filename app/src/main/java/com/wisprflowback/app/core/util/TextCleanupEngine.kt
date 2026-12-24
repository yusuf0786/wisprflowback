package com.wisprflowback.app.core.util

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * Pluggable LLM post-processing interface (OpenAI-compatible chat completions
 * format) used to clean filler words, fix punctuation, and preserve Hinglish
 * code-switching without translating languages.
 */
interface LlmCleanupClient {
    suspend fun cleanup(
        rawText: String,
        languageHint: String,
        endpointUrl: String,
        apiKey: String
    ): Result<String>
}

class OpenAiCompatibleCleanupClient : LlmCleanupClient {

    override suspend fun cleanup(
        rawText: String,
        languageHint: String,
        endpointUrl: String,
        apiKey: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val url = URL(endpointUrl.trim())
            val connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 4500
                readTimeout = 6000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                if (apiKey.isNotBlank()) {
                    setRequestProperty("Authorization", "Bearer ${apiKey.trim()}")
                }
            }

            val systemPrompt = buildString {
                append("You are a dictation cleanup assistant. ")
                append("Remove filler words (um, uh, ah, you know, like when used as filler), ")
                append("fix punctuation and capitalization, and output ONLY the cleaned text. ")
                append("CRITICAL: Do NOT translate. If the input mixes English and Hindi (Hinglish) ")
                append("or uses Devanagari, keep the exact languages and wording intact. ")
                append("Language hint: $languageHint.")
            }

            val payload = JSONObject().apply {
                put("model", "gpt-4o-mini")
                put("temperature", 0.1)
                put(
                    "messages",
                    JSONArray().apply {
                        put(JSONObject().put("role", "system").put("content", systemPrompt))
                        put(JSONObject().put("role", "user").put("content", rawText))
                    }
                )
            }

            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }

            val code = connection.responseCode
            if (code !in 200..299) {
                error("LLM cleanup returned HTTP $code")
            }

            val body = BufferedReader(InputStreamReader(connection.inputStream, Charsets.UTF_8)).use {
                it.readText()
            }
            val json = JSONObject(body)
            val content = json.getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")
                .trim()

            content.ifBlank { rawText }
        }
    }
}

class TextCleanupEngine(
    private val llmClient: LlmCleanupClient = OpenAiCompatibleCleanupClient()
) {
    private val englishFillerRegex = Regex(
        "\\b(um+|uh+|er+|ah+|hmm+|you know|i mean|sort of|kind of)\\b[,.]?",
        RegexOption.IGNORE_CASE
    )
    private val hesitationStutterRegex = Regex(
        "\\b(i|we|the|to|a|and|but|so|yaar|bhai|bas|toh)\\s+\\1\\b",
        RegexOption.IGNORE_CASE
    )
    private val multiSpaceRegex = Regex("\\s{2,}")
    private val spaceBeforePunctRegex = Regex("\\s+([,.!?;:])")

    suspend fun clean(
        rawText: String,
        languageHint: String,
        llmEnabled: Boolean,
        isOnline: Boolean,
        endpointUrl: String,
        apiKey: String
    ): String {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) return ""

        val localCleaned = localCleanup(trimmed)

        val canCallLlm = llmEnabled &&
            isOnline &&
            endpointUrl.isNotBlank() &&
            endpointUrl.startsWith("https://") &&
            trimmed.length >= 6

        if (!canCallLlm) return localCleaned

        return llmClient.cleanup(
            rawText = localCleaned,
            languageHint = languageHint,
            endpointUrl = endpointUrl,
            apiKey = apiKey
        ).getOrElse { localCleaned }
    }

    /**
     * Deterministic offline cleanup pass:
     * - strips verbal fillers
     * - collapses immediate word stutters
     * - normalizes whitespace and punctuation spacing
     * - capitalizes Latin sentence starts (leaves Devanagari untouched)
     * - adds terminal punctuation if missing on multi-word utterances
     */
    fun localCleanup(rawText: String): String {
        var text = rawText.trim()
        if (text.isEmpty()) return ""

        text = englishFillerRegex.replace(text, " ")
        text = hesitationStutterRegex.replace(text) { it.groupValues[1] }
        text = text.replace(Regex("(^|\\s),+"), "$1")
        text = multiSpaceRegex.replace(text, " ").trim()
        text = spaceBeforePunctRegex.replace(text, "$1")
        text = text.replace(Regex("^[,.;:]+\\s*"), "").trim()

        if (text.isEmpty()) return rawText.trim()

        // Normalize standalone lowercase pronoun "i" in English / Hinglish sentences.
        text = text.replace(Regex("\\bi\\b"), "I")

        // Capitalize first letter if Latin, and letters following sentence-ending punctuation.
        text = capitalizeSentences(text)

        val lastChar = text.last()
        val hasTerminalPunct = lastChar == '.' || lastChar == '!' || lastChar == '?' || lastChar == '।'
        val wordCount = text.split(Regex("\\s+")).count { it.isNotBlank() }
        if (!hasTerminalPunct && wordCount >= 4) {
            text = if (ScriptLanguageDetector.devanagariRatio(text) > 0.6f) {
                "$text।"
            } else {
                "$text."
            }
        }
        return text
    }

    private fun capitalizeSentences(input: String): String {
        val sb = StringBuilder(input.length)
        var capitalizeNext = true
        for (ch in input) {
            when {
                capitalizeNext && ch in 'a'..'z' -> {
                    sb.append(ch.uppercaseChar())
                    capitalizeNext = false
                }
                capitalizeNext && (ch.isLetterOrDigit() || ch in '\u0900'..'\u097F') -> {
                    sb.append(ch)
                    capitalizeNext = false
                }
                ch == '.' || ch == '!' || ch == '?' || ch == '।' -> {
                    sb.append(ch)
                    capitalizeNext = true
                }
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }
}
