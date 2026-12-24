package com.wisprflowback.app.data.repository

import com.wisprflowback.app.core.model.HistoryEntry
import com.wisprflowback.app.core.model.HistoryType
import com.wisprflowback.app.core.model.WeeklyStats
import com.wisprflowback.app.data.firebase.CloudSyncRepository
import com.wisprflowback.app.data.local.HistoryDao
import com.wisprflowback.app.data.local.HistoryEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class HistoryRepository(
    private val dao: HistoryDao,
    private val cloudSync: CloudSyncRepository
) {
    val entries: Flow<List<HistoryEntry>> = dao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    fun observeWeeklyStats(): Flow<WeeklyStats> {
        val sevenDaysAgo = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(7)
        return dao.observeSince(sevenDaysAgo).map { rows ->
            var wordsDictated = 0
            var dictationsCount = 0
            var messagesRead = 0
            var wordsRead = 0
            for (row in rows) {
                if (row.type == HistoryType.DICTATION.name) {
                    wordsDictated += row.wordCount
                    dictationsCount++
                } else {
                    messagesRead++
                    wordsRead += row.wordCount
                }
            }
            WeeklyStats(
                wordsDictated = wordsDictated,
                dictationsCount = dictationsCount,
                messagesReadAloud = messagesRead,
                wordsReadAloud = wordsRead
            )
        }
    }

    suspend fun recordDictation(
        text: String,
        rawText: String?,
        languageCode: String,
        targetPackage: String?,
        isOffline: Boolean
    ): Long {
        val wordCount = countWords(text)
        return dao.insert(
            HistoryEntity(
                type = HistoryType.DICTATION.name,
                text = text,
                rawText = rawText,
                languageCode = languageCode,
                targetPackage = targetPackage,
                wordCount = wordCount,
                isOffline = isOffline,
                syncedToCloud = false,
                createdAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun recordReadAloud(
        text: String,
        languageCode: String,
        targetPackage: String?,
        isOffline: Boolean
    ): Long {
        val preview = if (text.length > 1000) text.take(1000) else text
        val wordCount = countWords(text)
        return dao.insert(
            HistoryEntity(
                type = HistoryType.READ_ALOUD.name,
                text = preview,
                rawText = null,
                languageCode = languageCode,
                targetPackage = targetPackage,
                wordCount = wordCount,
                isOffline = isOffline,
                syncedToCloud = false,
                createdAtMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun syncPendingIfAllowed(uid: String?): Result<Int> {
        if (uid.isNullOrBlank()) return Result.success(0)
        val unsynced = dao.getUnsynced().map { it.toDomain() }
        if (unsynced.isEmpty()) return Result.success(0)
        return cloudSync.syncHistoryEntries(uid, unsynced).map { syncedIds ->
            if (syncedIds.isNotEmpty()) dao.markSynced(syncedIds)
            syncedIds.size
        }
    }

    suspend fun deleteById(id: Long) = dao.deleteById(id)

    suspend fun deleteAll(uid: String? = null) {
        dao.deleteAll()
        if (!uid.isNullOrBlank()) {
            cloudSync.deleteAllCloudHistory(uid)
        }
    }

    suspend fun exportAsJson(): String {
        val items = dao.getAllSnapshot()
        val array = JSONArray()
        for (item in items) {
            array.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("type", item.type)
                    put("text", item.text)
                    put("rawText", item.rawText ?: JSONObject.NULL)
                    put("languageCode", item.languageCode)
                    put("targetPackage", item.targetPackage ?: JSONObject.NULL)
                    put("wordCount", item.wordCount)
                    put("isOffline", item.isOffline)
                    put("createdAtMillis", item.createdAtMillis)
                }
            )
        }
        return JSONObject().apply {
            put("app", "Wispr Flow Back")
            put("exportedAtMillis", System.currentTimeMillis())
            put("count", items.size)
            put("entries", array)
        }.toString(2)
    }

    companion object {
        fun countWords(text: String): Int =
            text.trim().split(Regex("\\s+")).count { it.isNotBlank() }
    }
}
