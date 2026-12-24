package com.wisprflowback.app

import com.wisprflowback.app.service.stt.TextInjector
import org.junit.Assert.assertEquals
import org.junit.Test

class TextInjectorTest {

    @Test
    fun insertsIntoEmptyField() {
        val result = TextInjector.mergeAtCursor("", "Hello world.", 0, 0)
        assertEquals("Hello world.", result.text)
        assertEquals(12, result.newCursorIndex)
    }

    @Test
    fun appendsWithSpaceAtEndOfExistingText() {
        val result = TextInjector.mergeAtCursor("Hello", "world.", 5, 5)
        assertEquals("Hello world.", result.text)
        assertEquals(12, result.newCursorIndex)
    }

    @Test
    fun replacesSelectedSpanInMiddle() {
        val result = TextInjector.mergeAtCursor("Meet at five today", "six", 8, 12)
        assertEquals("Meet at six today", result.text)
        assertEquals(11, result.newCursorIndex)
    }
}
