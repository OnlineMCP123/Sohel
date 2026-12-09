package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "conversation_entries")
data class ConversationEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String, // "USER" or "JARVIS"
    val text: String,
    val detectedLanguage: String = "ENGLISH",
    val connectorName: String? = null,
    val actionName: String? = null,
    val success: Boolean = true,
    val engineUsed: String? = null, // "QUICK_RULES", "MEDIAPIPE", "LOCALHOST"
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "private_notes")
data class PrivateNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val content: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_webhooks")
data class CustomWebhookEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val description: String,
    val endpointUrl: String,
    val httpMethod: String = "POST", // "GET" or "POST"
    val authHeader: String = "",
    val triggerKeywords: String = "", // Comma-separated EN/Hinglish/Hindi triggers
    val enabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)
