package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.MessageHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MessageHistoryDao {

    @Query("SELECT * FROM message_history ORDER BY sentAt DESC")
    fun observeAllHistory(): Flow<List<MessageHistoryEntity>>

    @Query("SELECT * FROM message_history WHERE normalizedPhone = :normalizedPhone ORDER BY sentAt DESC LIMIT :limit")
    fun observeRecentForContact(
        normalizedPhone: String,
        limit: Int = 3,
    ): Flow<List<MessageHistoryEntity>>

    @Query("SELECT * FROM message_history WHERE normalizedPhone = :normalizedPhone ORDER BY sentAt DESC LIMIT 3")
    suspend fun getLastThreeForContactSync(normalizedPhone: String): List<MessageHistoryEntity>

    @Query("SELECT messageBody FROM message_history WHERE normalizedPhone = :normalizedPhone ORDER BY sentAt DESC LIMIT :limit")
    suspend fun getRecentBodiesForContactSync(
        normalizedPhone: String,
        limit: Int = 3,
    ): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: MessageHistoryEntity): Long

    @Query(
        """
        DELETE FROM message_history 
        WHERE normalizedPhone = :normalizedPhone 
        AND id NOT IN (
            SELECT id FROM message_history 
            WHERE normalizedPhone = :normalizedPhone 
            ORDER BY sentAt DESC 
            LIMIT :keepCount
        )
        """
    )
    suspend fun trimContactHistoryKeepLatest(
        normalizedPhone: String,
        keepCount: Int = 50,
    )

    @Query("DELETE FROM message_history WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM message_history")
    suspend fun clearAll()
}
