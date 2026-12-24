package com.wisprflowback.app.data.firebase

import android.content.Context
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import com.wisprflowback.app.core.model.HistoryEntry
import kotlinx.coroutines.tasks.await

/**
 * Opt-in Firestore sync repository. Never uploads history unless the user
 * explicitly enables Cloud Sync and signs into a Firebase account.
 */
class CloudSyncRepository(private val context: Context) {

    suspend fun syncHistoryEntries(
        uid: String,
        entries: List<HistoryEntry>
    ): Result<List<Long>> {
        if (!FirebaseRuntime.isConfigured(context) || entries.isEmpty()) {
            return Result.success(emptyList())
        }
        return runCatching {
            val firestore = FirebaseFirestore.getInstance()
            val collection = firestore.collection("users").document(uid).collection("history")
            val syncedIds = mutableListOf<Long>()
            val batch = firestore.batch()
            for (entry in entries.take(100)) {
                val docRef = collection.document(entry.id.toString())
                val data = mapOf(
                    "type" to entry.type.name,
                    "text" to entry.text,
                    "languageCode" to entry.languageCode,
                    "targetPackage" to (entry.targetPackage ?: ""),
                    "wordCount" to entry.wordCount,
                    "isOffline" to entry.isOffline,
                    "createdAtMillis" to entry.createdAtMillis
                )
                batch.set(docRef, data, SetOptions.merge())
                syncedIds += entry.id
            }
            batch.commit().await()
            syncedIds
        }
    }

    suspend fun deleteAllCloudHistory(uid: String): Result<Unit> {
        if (!FirebaseRuntime.isConfigured(context)) return Result.success(Unit)
        return runCatching {
            val firestore = FirebaseFirestore.getInstance()
            val snapshot = firestore.collection("users")
                .document(uid)
                .collection("history")
                .get()
                .await()
            val batch = firestore.batch()
            snapshot.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Unit
        }
    }
}
