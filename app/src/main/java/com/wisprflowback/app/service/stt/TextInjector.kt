package com.wisprflowback.app.service.stt

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Pure helper + Android injector that inserts dictated text into a focused
 * editable AccessibilityNodeInfo while preserving existing text and cursor position.
 */
object TextInjector {

    data class MergeResult(
        val text: String,
        val newCursorIndex: Int
    )

    /**
     * Merges dictated text into existing field content at [selectionStart]..[selectionEnd],
     * automatically adding a separating space when needed.
     */
    fun mergeAtCursor(
        existing: String,
        insertion: String,
        selectionStart: Int,
        selectionEnd: Int
    ): MergeResult {
        val cleanInsert = insertion.trim()
        if (cleanInsert.isEmpty()) {
            return MergeResult(existing, selectionEnd.coerceIn(0, existing.length))
        }
        if (existing.isEmpty()) {
            return MergeResult(cleanInsert, cleanInsert.length)
        }

        val start = if (selectionStart in 0..existing.length) selectionStart else existing.length
        val end = if (selectionEnd in start..existing.length) selectionEnd else start

        val prefix = existing.substring(0, start)
        val suffix = existing.substring(end)

        val needsLeadingSpace = prefix.isNotEmpty() && !prefix.last().isWhitespace() &&
            !cleanInsert.first().isPunctuation()
        val needsTrailingSpace = suffix.isNotEmpty() && !suffix.first().isWhitespace() &&
            !suffix.first().isPunctuation()

        val middle = buildString {
            if (needsLeadingSpace) append(' ')
            append(cleanInsert)
            if (needsTrailingSpace) append(' ')
        }

        val merged = prefix + middle + suffix
        val newCursor = prefix.length + middle.length - if (needsTrailingSpace) 1 else 0
        return MergeResult(merged, newCursor.coerceIn(0, merged.length))
    }

    fun injectIntoNode(
        context: Context,
        node: AccessibilityNodeInfo?,
        dictatedText: String
    ): Boolean {
        if (node == null || !node.isEditable || dictatedText.isBlank()) return false

        // Note: Avoid overwriting placeholder hint text when the field is actually empty.
        val isShowingHint = try {
            node.isShowingHintText
        } catch (_: Throwable) {
            false
        }
        val existingText = if (isShowingHint) "" else node.text?.toString().orEmpty()
        val selStart = node.textSelectionStart
        val selEnd = node.textSelectionEnd

        val merged = mergeAtCursor(
            existing = existingText,
            insertion = dictatedText,
            selectionStart = selStart,
            selectionEnd = selEnd
        )

        val setTextArgs = Bundle().apply {
            putCharSequence(
                AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                merged.text
            )
        }
        val setSuccess = runCatching {
            node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, setTextArgs)
        }.getOrDefault(false)

        if (setSuccess) {
            val selArgs = Bundle().apply {
                putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, merged.newCursorIndex)
                putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, merged.newCursorIndex)
            }
            runCatching { node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, selArgs) }
            return true
        }

        // Fallback: clipboard paste (some custom chat inputs ignore ACTION_SET_TEXT).
        return runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val previousClip = clipboard.primaryClip
            val insertWithSpace = if (existingText.isNotEmpty() && !existingText.last().isWhitespace()) {
                " ${dictatedText.trim()}"
            } else {
                dictatedText.trim()
            }
            clipboard.setPrimaryClip(ClipData.newPlainText("wispr_dictation", insertWithSpace))
            val pasted = node.performAction(AccessibilityNodeInfo.ACTION_PASTE)
            if (previousClip != null) {
                Handler(Looper.getMainLooper()).postDelayed({
                    runCatching { clipboard.setPrimaryClip(previousClip) }
                }, CLIPBOARD_RESTORE_DELAY_MS)
            }
            pasted
        }.getOrDefault(false)
    }

    private const val CLIPBOARD_RESTORE_DELAY_MS = 500L

    private fun Char.isPunctuation(): Boolean =
        this == '.' || this == ',' || this == '!' || this == '?' || this == ';' || this == ':' || this == '।'
}
