package com.wisprflowback.app

import com.wisprflowback.app.service.tts.ScreenTextExtractor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenTextExtractorTest {

    @Test
    fun recognizesScrollableChatContainerClasses() {
        assertTrue(ScreenTextExtractor.isScrollableContainerClass("androidx.recyclerview.widget.RecyclerView"))
        assertTrue(ScreenTextExtractor.isScrollableContainerClass("android.widget.ListView"))
        assertTrue(ScreenTextExtractor.isScrollableContainerClass("androidx.core.widget.NestedScrollView"))
        assertFalse(ScreenTextExtractor.isScrollableContainerClass("android.widget.LinearLayout"))
    }

    @Test
    fun filtersChromeAndKeyboardResourceIds() {
        assertTrue(ScreenTextExtractor.isChromeResourceId("com.whatsapp:id/toolbar"))
        assertTrue(ScreenTextExtractor.isChromeResourceId("com.google.android.inputmethod.latin:id/keyboard_holder"))
        assertTrue(ScreenTextExtractor.isChromeResourceId("com.android.systemui:id/status_bar"))
        assertTrue(ScreenTextExtractor.isChromeResourceId("com.whatsapp:id/conversation_contact_name"))
        assertTrue(ScreenTextExtractor.isChromeResourceId("com.whatsapp:id/emoji_picker_btn"))
        assertFalse(ScreenTextExtractor.isChromeResourceId("com.whatsapp:id/conversation_list"))
        assertFalse(ScreenTextExtractor.isChromeResourceId("com.google.android.gm:id/message_body"))
    }

    @Test
    fun prefersLargeVerticalChatOverThinOrHorizontalStrips() {
        val chatScore = ScreenTextExtractor.computeContainerScore(
            top = 220,
            bottom = 1480,
            left = 0,
            right = 1080,
            screenHeight = 2400,
            viewportBottom = 1500
        )
        val thinToolbarScore = ScreenTextExtractor.computeContainerScore(
            top = 0,
            bottom = 180,
            left = 0,
            right = 1080,
            screenHeight = 2400,
            viewportBottom = 1500
        )
        val emojiCarouselScore = ScreenTextExtractor.computeContainerScore(
            top = 1200,
            bottom = 1450,
            left = 0,
            right = 1080,
            screenHeight = 2400,
            viewportBottom = 1500
        )

        assertTrue(chatScore > 0L)
        assertEquals(0L, thinToolbarScore)
        assertEquals(0L, emojiCarouselScore)
    }

    @Test
    fun filtersTimestampsButtonsAndUiNoise() {
        assertFalse(ScreenTextExtractor.isMeaningfulText("12:04 PM"))
        assertFalse(ScreenTextExtractor.isMeaningfulText("24/12/2026"))
        assertFalse(ScreenTextExtractor.isMeaningfulText("Send", "android.widget.Button"))
        assertFalse(ScreenTextExtractor.isMeaningfulText("More options"))
        assertFalse(ScreenTextExtractor.isMeaningfulText("Type a message"))
        assertTrue(ScreenTextExtractor.isMeaningfulText("Bhai kal subah meeting 10 baje hai."))
        assertTrue(ScreenTextExtractor.isMeaningfulText("Please review the attached invoice."))
    }
}
