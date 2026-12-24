package com.wisprflowback.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.wisprflowback.app.core.model.HistoryEntry
import com.wisprflowback.app.core.model.HistoryType

@Entity(tableName = "history_entries")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val text: String,
    val rawText: String?,
    val languageCode: String,
    val targetPackage: String?,
    val wordCount: Int,
    val isOffline: Boolean,
    val syncedToCloud: Boolean,
    val createdAtMillis: Long
) {
    fun toDomain(): HistoryEntry = HistoryEntry(
        id = id,
        type = runCatching { HistoryType.valueOf(type) }.getOrDefault(HistoryType.DICTATION),
        text = text,
        rawText = rawText,
        languageCode = languageCode,
        targetPackage = targetPackage,
        wordCount = wordCount,
        isOffline = isOffline,
        syncedToCloud = syncedToCloud,
        createdAtMillis = createdAtMillis
    )

    companion object {
        fun fromDomain(entry: HistoryEntry): HistoryEntity = HistoryEntity(
            id = entry.id,
            type = entry.type.name,
            text = entry.text,
            rawText = entry.rawText,
            languageCode = entry.languageCode,
            targetPackage = entry.targetPackage,
            wordCount = entry.wordCount,
            isOffline = entry.isOffline,
            syncedToCloud = entry.syncedToCloud,
            createdAtMillis = entry.createdAtMillis
        )
    }
}
