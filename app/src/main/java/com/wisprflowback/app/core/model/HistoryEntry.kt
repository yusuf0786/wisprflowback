package com.wisprflowback.app.core.model

enum class HistoryType {
    DICTATION,
    READ_ALOUD
}

data class HistoryEntry(
    val id: Long = 0,
    val type: HistoryType,
    val text: String,
    val rawText: String? = null,
    val languageCode: String,
    val targetPackage: String? = null,
    val wordCount: Int,
    val isOffline: Boolean,
    val syncedToCloud: Boolean = false,
    val createdAtMillis: Long
)

data class WeeklyStats(
    val wordsDictated: Int = 0,
    val dictationsCount: Int = 0,
    val messagesReadAloud: Int = 0,
    val wordsReadAloud: Int = 0
)

data class PermissionStatus(
    val overlayGranted: Boolean = false,
    val accessibilityEnabled: Boolean = false,
    val microphoneGranted: Boolean = false,
    val notificationsGranted: Boolean = false
) {
    val allCoreGranted: Boolean
        get() = overlayGranted && accessibilityEnabled && microphoneGranted

    val missingCoreLabels: List<String>
        get() = buildList {
            if (!overlayGranted) add("Display over other apps")
            if (!accessibilityEnabled) add("Accessibility service")
            if (!microphoneGranted) add("Microphone")
        }
}
