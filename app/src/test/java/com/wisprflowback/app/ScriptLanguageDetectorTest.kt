package com.wisprflowback.app

import com.wisprflowback.app.core.model.ScriptKind
import com.wisprflowback.app.core.util.ScriptLanguageDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScriptLanguageDetectorTest {

    @Test
    fun detectsEnglish() {
        val kind = ScriptLanguageDetector.detectScript("Let's meet tomorrow at 5 PM near the office.")
        assertEquals(ScriptKind.ENGLISH, kind)
    }

    @Test
    fun detectsDevanagariHindi() {
        val kind = ScriptLanguageDetector.detectScript("कल शाम को मिलते हैं।")
        assertEquals(ScriptKind.HINDI, kind)
    }

    @Test
    fun detectsRomanizedHinglish() {
        val kind = ScriptLanguageDetector.detectScript("bhai aaj shaam ko meeting hai kya?")
        assertEquals(ScriptKind.HINGLISH, kind)
    }

    @Test
    fun segmentsMixedEnglishAndHindiMessagesForTts() {
        val input = "Hey Rahul, please send the invoice.\nमैं अभी भेज रहा हूँ।"
        val segments = ScriptLanguageDetector.segmentForTts(input, preferredLocaleTag = "auto", autoDetect = true)

        assertTrue(segments.size >= 2)
        assertEquals("en-IN", segments[0].localeTag)
        assertEquals("hi-IN", segments[1].localeTag)
    }
}
