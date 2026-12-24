package com.wisprflowback.app.service.tts

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Controls how much text [ScreenTextExtractor] pulls when the user triggers
 * Text-to-Speech from the overlay.
 */
enum class ReadScope {
    /** Default (tap Speaker): read only visible messages inside the main chat/content container. */
    VISIBLE_ONLY,

    /** Explicit opt-in (long-press Speaker): read the full scrollable container subtree. */
    FULL_THREAD
}

/**
 * Selective, chat-aware AccessibilityNodeInfo text extractor.
 *
 * Strategy:
 * 1) Locate the dominant scrollable message container (e.g., RecyclerView,
 *    ListView, ScrollView, or `isScrollable == true`) with the largest visible
 *    area, excluding chrome/IME/emoji/toolbar false positives.
 * 2) Extract text strictly within that container's subtree (falling back to
 *    chrome-filtered root extraction only when no scrollable container exists).
 * 3) In [ReadScope.VISIBLE_ONLY] mode, keep only nodes whose bounds intersect
 *    the currently visible content viewport (above the soft keyboard).
 */
object ScreenTextExtractor {

    private const val MAX_SCAN_NODES = 1000
    private const val MAX_EXTRACT_NODES_VISIBLE = 500
    private const val MAX_EXTRACT_NODES_FULL = 1400
    private const val MAX_CHARS_VISIBLE = 4500
    private const val MAX_CHARS_FULL = 16000
    private const val MIN_CONTAINER_HEIGHT_RATIO = 0.18f

    private val scrollableClassKeywords = listOf(
        "recyclerview",
        "listview",
        "scrollview",
        "nestedscrollview",
        "abslistview",
        "gridview",
        "webview"
    )

    private val chromeResourceKeywords = listOf(
        "keyboard",
        "input_method",
        "suggestion",
        "emoji",
        "sticker",
        "gif_picker",
        "toolbar",
        "action_bar",
        "actionbar",
        "status_bar",
        "statusbar",
        "navigation_bar",
        "navigationbar",
        "nav_bar",
        "tab_layout",
        "tablayout",
        "bottom_bar",
        "bottom_navigation",
        "search_bar",
        "search_plate",
        "appbar",
        "app_bar",
        "collapsing_toolbar",
        "header_bar",
        "conversation_contact_name",
        "conversation_contact_status",
        "compose_bar",
        "entry_bar",
        "footer"
    )

    private val ignoreExact = setOf(
        "back", "navigate up", "more options", "send", "attach", "emoji", "camera",
        "search", "menu", "home", "close", "done", "cancel", "share", "like", "reply",
        "settings", "ok", "yes", "no", "call", "video call", "voice message",
        "type a message", "message", "compose", "forward", "copy", "delete", "star",
        "pin", "mute", "archive", "today", "yesterday", "typing…", "typing...", "online"
    )

    private val timestampRegex = Regex("^\\d{1,2}:\\d{2}(\\s?[ap]m)?$", RegexOption.IGNORE_CASE)
    private val dateStampRegex = Regex("^\\d{1,2}[/-]\\d{1,2}([/-]\\d{2,4})?$")

    fun extractReadableText(
        root: AccessibilityNodeInfo?,
        scope: ReadScope = ReadScope.VISIBLE_ONLY,
        screenWidth: Int = 1080,
        screenHeight: Int = 2400,
        keyboardTopPx: Int = -1
    ): String {
        if (root == null) return ""

        val effectiveBottom = if (keyboardTopPx > 0) keyboardTopPx.coerceAtMost(screenHeight) else screenHeight
        val viewport = Rect(0, 0, screenWidth.coerceAtLeast(1), effectiveBottom.coerceAtLeast(1))

        val chatContainer = findDominantScrollableContainer(
            root = root,
            screenHeight = screenHeight,
            viewport = viewport
        )

        val extractionRoot = chatContainer ?: root
        val isFallbackPass = (chatContainer == null)

        val maxNodes = if (scope == ReadScope.FULL_THREAD) MAX_EXTRACT_NODES_FULL else MAX_EXTRACT_NODES_VISIBLE
        val maxChars = if (scope == ReadScope.FULL_THREAD) MAX_CHARS_FULL else MAX_CHARS_VISIBLE

        val collected = LinkedHashSet<String>()
        var visited = 0
        var totalChars = 0

        fun walk(node: AccessibilityNodeInfo?) {
            if (node == null || visited >= maxNodes || totalChars >= maxChars) return
            visited++

            if (node.isPassword) return
            if (scope == ReadScope.VISIBLE_ONLY && !node.isVisibleToUser) return

            val resId = node.viewIdResourceName
            if (isChromeResourceId(resId)) return

            val bounds = Rect()
            node.getBoundsInScreen(bounds)

            // Skip thin horizontal chrome bars near top/bottom screen edges during fallback passes.
            if (isFallbackPass && isEdgeChromeBar(bounds, screenHeight, effectiveBottom)) return

            val intersectsViewport = scope == ReadScope.FULL_THREAD ||
                (bounds.width() > 0 && bounds.height() > 0 && Rect.intersects(bounds, viewport))

            val candidate = node.text?.toString()?.trim()
            if (intersectsViewport && !candidate.isNullOrEmpty()) {
                val className = node.className?.toString().orEmpty()
                if (isMeaningfulText(candidate, className)) {
                    if (collected.add(candidate)) {
                        totalChars += candidate.length
                    }
                }
            }

            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                walk(child)
            }
        }

        walk(extractionRoot)
        return collected.joinToString(separator = "\n")
    }

    private fun findDominantScrollableContainer(
        root: AccessibilityNodeInfo,
        screenHeight: Int,
        viewport: Rect
    ): AccessibilityNodeInfo? {
        var bestNode: AccessibilityNodeInfo? = null
        var bestArea = 0L
        var visited = 0

        fun search(node: AccessibilityNodeInfo?) {
            if (node == null || visited >= MAX_SCAN_NODES) return
            visited++

            if (!node.isVisibleToUser || node.isPassword) return
            if (isChromeResourceId(node.viewIdResourceName)) return

            val className = node.className?.toString().orEmpty()
            val isCandidate = node.isScrollable || isScrollableContainerClass(className)

            if (isCandidate) {
                val bounds = Rect()
                node.getBoundsInScreen(bounds)
                val score = computeContainerScore(
                    top = bounds.top,
                    bottom = bounds.bottom,
                    left = bounds.left,
                    right = bounds.right,
                    screenHeight = screenHeight,
                    viewportBottom = viewport.bottom
                )
                if (score > bestArea) {
                    bestArea = score
                    bestNode = node
                }
            }

            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                search(child)
            }
        }

        search(root)
        return bestNode
    }

    // region Pure, unit-testable heuristics

    internal fun isScrollableContainerClass(className: String): Boolean {
        val lower = className.lowercase()
        return scrollableClassKeywords.any { lower.contains(it) }
    }

    internal fun isChromeResourceId(resourceId: String?): Boolean {
        if (resourceId.isNullOrBlank()) return false
        val lower = resourceId.lowercase()
        return chromeResourceKeywords.any { lower.contains(it) }
    }

    /**
     * Returns the effective visible area score for a scrollable container, or `0`
     * if it looks like a thin toolbar, emoji strip, or horizontal chip carousel.
     */
    internal fun computeContainerScore(
        top: Int,
        bottom: Int,
        left: Int,
        right: Int,
        screenHeight: Int,
        viewportBottom: Int
    ): Long {
        val width = (right - left).coerceAtLeast(0)
        val rawHeight = (bottom - top).coerceAtLeast(0)
        if (width <= 0 || rawHeight <= 0) return 0L

        val minHeight = (screenHeight * MIN_CONTAINER_HEIGHT_RATIO).toInt()
        if (rawHeight < minHeight) return 0L

        val visibleTop = top.coerceAtLeast(0)
        val visibleBottom = bottom.coerceAtMost(viewportBottom)
        val visibleHeight = (visibleBottom - visibleTop).coerceAtLeast(0)
        if (visibleHeight < (minHeight * 0.6f).toInt()) return 0L

        // Reject wide, short horizontal carousels (e.g., quick-reaction or sticker strips).
        if (width > rawHeight * 3) return 0L

        return width.toLong() * visibleHeight.toLong()
    }

    internal fun isMeaningfulText(text: String, className: String = ""): Boolean {
        val trimmed = text.trim()
        if (trimmed.length < 3) return false
        val lower = trimmed.lowercase()
        if (lower in ignoreExact) return false
        if (timestampRegex.matches(trimmed) || dateStampRegex.matches(trimmed)) return false
        if (trimmed.all { it.isDigit() || it == '+' || it == ',' || it == '.' }) return false
        if (className.endsWith("Button") && trimmed.length < 24) return false
        return true
    }

    private fun isEdgeChromeBar(bounds: Rect, screenHeight: Int, effectiveBottom: Int): Boolean {
        val h = bounds.height()
        val topChromeZone = (screenHeight * 0.11f).toInt()
        val bottomChromeZone = effectiveBottom - (screenHeight * 0.08f).toInt()
        val thinBar = h in 1..(screenHeight * 0.09f).toInt()
        return thinBar && (bounds.bottom <= topChromeZone || bounds.top >= bottomChromeZone)
    }

    // endregion
}
