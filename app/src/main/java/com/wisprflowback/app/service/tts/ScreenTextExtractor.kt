package com.wisprflowback.app.service.tts

import android.view.accessibility.AccessibilityNodeInfo

/**
 * Walks the AccessibilityNodeInfo tree of the foreground app window and pulls
 * readable body text (e.g., chat threads, emails, notes), filtering out tiny
 * navigation chrome, duplicates, and password fields.
 */
object ScreenTextExtractor {

    private const val MAX_NODES = 600
    private const val MAX_CHARS = 8000

    private val ignoreExact = setOf(
        "back", "navigate up", "more options", "send", "attach", "emoji", "camera",
        "search", "menu", "home", "close", "done", "cancel", "share", "like", "reply",
        "settings", "ok", "yes", "no", "call", "video call", "voice message"
    )

    fun extractReadableText(root: AccessibilityNodeInfo?): String {
        if (root == null) return ""
        val collected = LinkedHashSet<String>()
        var visited = 0
        var totalChars = 0

        fun walk(node: AccessibilityNodeInfo?) {
            if (node == null || visited >= MAX_NODES || totalChars >= MAX_CHARS) return
            visited++

            if (!node.isVisibleToUser || node.isPassword) return

            val candidate = node.text?.toString()?.trim()
            if (!candidate.isNullOrEmpty() && isMeaningful(candidate, node)) {
                if (collected.add(candidate)) {
                    totalChars += candidate.length
                }
            }

            for (i in 0 until node.childCount) {
                val child = node.getChild(i) ?: continue
                walk(child)
            }
        }

        walk(root)
        return collected.joinToString(separator = "\n")
    }

    private fun isMeaningful(text: String, node: AccessibilityNodeInfo): Boolean {
        if (text.length < 3) return false
        val lower = text.lowercase()
        if (lower in ignoreExact) return false
        // Skip lone timestamps like "12:04" or "12:04 PM".
        if (Regex("^\\d{1,2}:\\d{2}(\\s?[ap]m)?$", RegexOption.IGNORE_CASE).matches(text)) return false
        // Skip lone numeric counters or unread badges.
        if (text.all { it.isDigit() || it == '+' || it == ',' }) return false
        // Skip class names that are almost always buttons with short labels.
        val className = node.className?.toString().orEmpty()
        if (className.endsWith("Button") && text.length < 24) return false
        return true
    }
}
