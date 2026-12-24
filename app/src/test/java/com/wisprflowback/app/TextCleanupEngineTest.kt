package com.wisprflowback.app

import com.wisprflowback.app.core.util.TextCleanupEngine
import org.junit.Assert.assertEquals
import org.junit.Test

class TextCleanupEngineTest {

    private val engine = TextCleanupEngine()

    @Test
    fun removesFillersCapitalizesAndAddsPeriod() {
        val raw = "um uh i think we should meet tomorrow at five"
        val cleaned = engine.localCleanup(raw)
        assertEquals("I think we should meet tomorrow at five.", cleaned)
    }

    @Test
    fun collapsesRepeatedStutterWords() {
        val raw = "the the meeting is confirmed"
        val cleaned = engine.localCleanup(raw)
        assertEquals("The meeting is confirmed.", cleaned)
    }

    @Test
    fun preservesHinglishWithoutTranslating() {
        val raw = "um bhai kal subah call kar dena please"
        val cleaned = engine.localCleanup(raw)
        assertEquals("Bhai kal subah call kar dena please.", cleaned)
    }

    @Test
    fun addsDevanagariDandaForHindiSentences() {
        val raw = "मैं कल ऑफिस आ जाऊंगा"
        val cleaned = engine.localCleanup(raw)
        assertEquals("मैं कल ऑफिस आ जाऊंगा।", cleaned)
    }
}
