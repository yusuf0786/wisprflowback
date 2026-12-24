package com.wisprflowback.app.service

import kotlin.math.roundToInt

/**
 * Pure, unit-testable positioning calculator for the floating overlay bubble.
 * Keeps the bubble neatly above the soft keyboard and nudges it above the
 * focused input field whenever they would overlap.
 */
object OverlayPositionCalculator {

    data class Bounds(val top: Int, val bottom: Int)
    data class Point(val x: Int, val y: Int)

    fun computeInitialPosition(
        screenWidth: Int,
        screenHeight: Int,
        bubblePx: Int,
        marginPx: Int,
        savedX: Int,
        savedY: Int,
        keyboardTopPx: Int,
        focusedField: Bounds?
    ): Point {
        val maxX = (screenWidth - bubblePx).coerceAtLeast(0)
        val defaultX = (screenWidth - bubblePx - marginPx).coerceIn(0, maxX)
        val resolvedKeyboardTop = if (keyboardTopPx > 0) keyboardTopPx else (screenHeight * 0.62f).roundToInt()
        val defaultY = resolvedKeyboardTop - bubblePx - marginPx

        val x = if (savedX >= 0) savedX.coerceIn(0, maxX) else defaultX
        val y = resolveSafeY(
            desiredY = if (savedY >= 0) savedY else defaultY,
            screenHeight = screenHeight,
            bubblePx = bubblePx,
            marginPx = marginPx,
            keyboardTopPx = keyboardTopPx,
            focusedField = focusedField
        )
        return Point(x = x, y = y)
    }

    fun resolveSafeY(
        desiredY: Int,
        screenHeight: Int,
        bubblePx: Int,
        marginPx: Int,
        keyboardTopPx: Int,
        focusedField: Bounds?
    ): Int {
        val minY = marginPx * 3
        val resolvedKeyboardTop = if (keyboardTopPx > 0) keyboardTopPx else (screenHeight * 0.62f).roundToInt()
        val maxAboveKeyboard = (resolvedKeyboardTop - bubblePx - marginPx).coerceAtLeast(minY)
        var y = desiredY.coerceIn(minY, maxAboveKeyboard)

        if (focusedField != null && focusedField.bottom > focusedField.top) {
            val bubbleBottom = y + bubblePx
            val overlapsField = bubbleBottom > focusedField.top && y < focusedField.bottom
            if (overlapsField) {
                val aboveField = focusedField.top - bubblePx - marginPx
                if (aboveField >= minY) {
                    y = aboveField
                }
            }
        }
        return y.coerceIn(minY, maxAboveKeyboard)
    }

    fun clampDrag(
        currentX: Int,
        currentY: Int,
        dx: Float,
        dy: Float,
        screenWidth: Int,
        screenHeight: Int,
        bubblePx: Int
    ): Point {
        val maxX = (screenWidth - bubblePx).coerceAtLeast(0)
        val maxY = (screenHeight - bubblePx).coerceAtLeast(0)
        return Point(
            x = (currentX + dx.roundToInt()).coerceIn(0, maxX),
            y = (currentY + dy.roundToInt()).coerceIn(0, maxY)
        )
    }
}
