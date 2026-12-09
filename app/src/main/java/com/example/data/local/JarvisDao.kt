package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ConversationDao {
    @Query("SELECT * FROM conversation_entries ORDER BY timestamp ASC")
    fun observeAll(): Flow<List<ConversationEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: ConversationEntryEntity): Long

    @Query("DELETE FROM conversation_entries")
    suspend fun clearAll()
}

@Dao
interface PrivateNoteDao {
    @Query("SELECT * FROM private_notes ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<PrivateNoteEntity>>

    @Query("SELECT * FROM private_notes ORDER BY createdAt DESC LIMIT :limit")
    suspend fun getRecent(limit: Int = 5): List<PrivateNoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(note: PrivateNoteEntity): Long

    @Query("DELETE FROM private_notes WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface CustomWebhookDao {
    @Query("SELECT * FROM custom_webhooks ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<CustomWebhookEntity>>

    @Query("SELECT * FROM custom_webhooks ORDER BY createdAt DESC")
    suspend fun getAllSnapshot(): List<CustomWebhookEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(webhook: CustomWebhookEntity): Long

    @Update
    suspend fun update(webhook: CustomWebhookEntity)

    @Query("UPDATE custom_webhooks SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Delete
    suspend fun delete(webhook: CustomWebhookEntity)

    @Query("DELETE FROM custom_webhooks WHERE id = :id")
    suspend fun deleteById(id: Long)
}
