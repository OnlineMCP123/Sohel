package com.example.data.local

import com.example.data.model.JarvisSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

class JarvisRepository(
    private val database: JarvisDatabase,
    val preferences: JarvisPreferences
) {
    val conversations: Flow<List<ConversationEntryEntity>> = database.conversationDao().observeAll()
    val privateNotes: Flow<List<PrivateNoteEntity>> = database.privateNoteDao().observeAll()
    val customWebhooks: Flow<List<CustomWebhookEntity>> = database.customWebhookDao().observeAll()
    val settings: StateFlow<JarvisSettings> = preferences.settings
    val connectorToggles: StateFlow<Map<String, Boolean>> = preferences.connectorToggles

    suspend fun addConversationEntry(entry: ConversationEntryEntity): Long {
        return database.conversationDao().insert(entry)
    }

    suspend fun clearConversationHistory() {
        database.conversationDao().clearAll()
    }

    suspend fun savePrivateNote(title: String, content: String): Long {
        return database.privateNoteDao().insert(
            PrivateNoteEntity(title = title.trim(), content = content.trim())
        )
    }

    suspend fun getRecentNotes(limit: Int = 5): List<PrivateNoteEntity> {
        return database.privateNoteDao().getRecent(limit)
    }

    suspend fun deleteNote(id: Long) {
        database.privateNoteDao().deleteById(id)
    }

    suspend fun getCustomWebhooksSnapshot(): List<CustomWebhookEntity> {
        return database.customWebhookDao().getAllSnapshot()
    }

    suspend fun addCustomWebhook(webhook: CustomWebhookEntity): Long {
        return database.customWebhookDao().insert(webhook)
    }

    suspend fun setCustomWebhookEnabled(id: Long, enabled: Boolean) {
        database.customWebhookDao().setEnabled(id, enabled)
    }

    suspend fun deleteCustomWebhook(id: Long) {
        database.customWebhookDao().deleteById(id)
    }
}
