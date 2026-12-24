package com.wisprflowback.app

import com.wisprflowback.app.service.OverlayPositionCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayPositionCalculatorTest {

    @Test
    fun defaultsToBottomRightAboveKeyboard() {
        val point = OverlayPositionCalculator.computeInitialPosition(
            screenWidth = 1080,
            screenHeight = 2400,
            bubblePx = 150,
            marginPx = 40,
            savedX = -1,
            savedY = -1,
            keyboardTopPx = 1500,
            focusedField = null
        )

        assertEquals(1080 - 150 - 40, point.x)
        assertEquals(1500 - 150 - 40, point.y)
    }

    @Test
    fun nudgesBubbleAboveOverlappingFocusedField() {
        val safeY = OverlayPositionCalculator.resolveSafeY(
            desiredY = 1310,
            screenHeight = 2400,
            bubblePx = 150,
            marginPx = 40,
            keyboardTopPx = 1500,
            focusedField = OverlayPositionCalculator.Bounds(top = 1280, bottom = 1480)
        )

        assertEquals(1280 - 150 - 40, safeY)
    }

    @Test
    fun clampsDragWithinScreenBounds() {
        val topLeft = OverlayPositionCalculator.clampDrag(
            currentX = 20,
            currentY = 10,
            dx = -100f,
            dy = -50f,
            screenWidth = 1080,
            screenHeight = 2400,
            bubblePx = 150
        )
        assertEquals(0, topLeft.x)
        assertEquals(0, topLeft.y)

        val bottomRight = OverlayPositionCalculator.clampDrag(
            currentX = 900,
            currentY = 2200,
            dx = 200f,
            dy = 200f,
            screenWidth = 1080,
            screenHeight = 2400,
            bubblePx = 150
        )
        assertTrue(bottomRight.x <= 930)
        assertTrue(bottomRight.y <= 2250)
    }
}
