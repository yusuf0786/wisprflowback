package com.wisprflowback.app.service.tts

import android.graphics.Rect
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import com.wisprflowback.app.BuildConfig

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
 * Key reliability guarantees:
 * 1) Finds the dominant scrollable message container first (RecyclerView,
 *    ListView, ScrollView, WebView, or `isScrollable == true`), skipping
 *    keyboard/toolbar/emoji/carousel false positives.
 * 2) Reads both `node.text` and meaningful `node.contentDescription` (critical
 *    for Jetpack Compose, WebView/Gmail, and custom chat bubble layouts).
 * 3) Never kills an entire subtree just because a wrapper container reports
 *    `isVisibleToUser == false` or a loose substring like "footer".
 * 4) If the primary scoped pass yields nothing, runs a safe fallback pass from
 *    root so real content is never silently dropped.
 * 5) Diagnostic logs are strictly gated behind [BuildConfig.DEBUG].
 */
object ScreenTextExtractor {

    private const val TAG = "TTS_DEBUG"
    private const val MAX_SCAN_NODES = 1000
    private const val MAX_EXTRACT_NODES_VISIBLE = 500
    private const val MAX_EXTRACT_NODES_FULL = 1400
    private const val MAX_CHARS_VISIBLE = 4500
    private const val MAX_CHARS_FULL = 16000
    private const val MIN_CONTAINER_HEIGHT_RATIO = 0.16f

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
        "emoji_picker",
        "emoji_btn",
        "sticker_picker",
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
        "bottom_navigation",
        "search_bar",
        "search_plate",
        "collapsing_toolbar",
        "conversation_contact_name",
        "conversation_contact_status",
        "compose_bar",
        "entry_bar"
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
        if (root == null) {
            debugLog("extractReadableText: root is null")
            return ""
        }

        val effectiveBottom = if (keyboardTopPx in 100..screenHeight) keyboardTopPx else screenHeight
        val viewport = Rect(0, 0, screenWidth.coerceAtLeast(1), effectiveBottom.coerceAtLeast(1))

        val chatContainer = findDominantScrollableContainer(
            root = root,
            screenHeight = screenHeight,
            viewport = viewport
        )

        if (BuildConfig.DEBUG) {
            if (chatContainer != null) {
                val b = Rect().also { chatContainer.getBoundsInScreen(it) }
                debugLog(
                    "container FOUND class=${chatContainer.className} " +
                        "id=${chatContainer.viewIdResourceName} bounds=$b"
                )
            } else {
                debugLog("container NOT found, using root fallback (childCount=${root.childCount})")
            }
        }

        val primaryResult = collectText(
            startNode = chatContainer ?: root,
            scope = scope,
            viewport = viewport,
            screenHeight = screenHeight,
            effectiveBottom = effectiveBottom,
            filterEdgeChrome = (chatContainer == null),
            enforceViewportIntersection = (scope == ReadScope.VISIBLE_ONLY && chatContainer != null)
        )

        if (primaryResult.isNotBlank()) {
            debugLog("primary extraction succeeded chars=${primaryResult.length}")
            return primaryResult
        }

        // Second-chance fallback: if container scoping or viewport clipping yielded nothing
        // (e.g., unusual WebView/Compose bounds or stale keyboardTopPx), scan from root.
        debugLog("primary extraction empty — running safe root fallback")
        val fallbackResult = collectText(
            startNode = root,
            scope = ReadScope.FULL_THREAD,
            viewport = Rect(0, 0, screenWidth.coerceAtLeast(1), screenHeight.coerceAtLeast(1)),
            screenHeight = screenHeight,
            effectiveBottom = screenHeight,
            filterEdgeChrome = false,
            enforceViewportIntersection = false
        )
        debugLog("fallback extraction chars=${fallbackResult.length}")
        return fallbackResult
    }

    private fun collectText(
        startNode: AccessibilityNodeInfo,
        scope: ReadScope,
        viewport: Rect,
        screenHeight: Int,
        effectiveBottom: Int,
        filterEdgeChrome: Boolean,
        enforceViewportIntersection: Boolean
    ): String {
        val maxNodes = if (scope == ReadScope.FULL_THREAD) MAX_EXTRACT_NODES_FULL else MAX_EXTRACT_NODES_VISIBLE
        val maxChars = if (scope == ReadScope.FULL_THREAD) MAX_CHARS_FULL else MAX_CHARS_VISIBLE

        val collected = LinkedHashSet<String>()
        var visited = 0
        var totalChars = 0

        fun walk(node: AccessibilityNodeInfo?) {
            if (node == null || visited >= maxNodes || totalChars >= maxChars) return
            visited++

            if (node.isPassword) return

            val resId = node.viewIdResourceName
            if (isChromeResourceId(resId)) return

            val bounds = Rect()
            node.getBoundsInScreen(bounds)

            // Skip thin horizontal chrome bars near top/bottom edges during fallback passes.
            if (filterEdgeChrome && isEdgeChromeBar(bounds, screenHeight, effectiveBottom)) return

            val isVisible = node.isVisibleToUser
            val hasValidBounds = bounds.width() > 0 && bounds.height() > 0
            val intersectsViewport = !enforceViewportIntersection ||
                (hasValidBounds && Rect.intersects(bounds, viewport))

            val canCollectNodeText = (scope == ReadScope.FULL_THREAD || isVisible) && intersectsViewport
            if (canCollectNodeText) {
                val className = node.className?.toString().orEmpty()
                val textCandidate = node.text?.toString()?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?: node.contentDescription?.toString()?.trim()
                        ?.takeIf { it.isNotEmpty() && !className.endsWith("ImageView") && !className.endsWith("ImageButton") }

                if (textCandidate != null && isMeaningfulText(textCandidate, className)) {
                    if (collected.add(textCandidate)) {
                        totalChars += textCandidate.length
                    }
                }
            }

            // Always continue into children even if a wrapper container reported isVisibleToUser=false.
            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                walk(child)
            }
        }

        walk(startNode)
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

            if (node.isPassword) return
            if (isChromeResourceId(node.viewIdResourceName)) return

            val className = node.className?.toString().orEmpty()
            val isCandidate = node.isScrollable || isScrollableContainerClass(className)

            if (isCandidate && node.isVisibleToUser) {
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

    private fun debugLog(message: String) {
        if (BuildConfig.DEBUG) {
            Log.d(TAG, message)
        }
    }

    // endregion
}
