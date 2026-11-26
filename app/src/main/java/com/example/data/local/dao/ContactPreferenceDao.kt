package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.example.data.local.entity.ContactPreferenceEntity
import com.example.data.model.ReplyTone
import kotlinx.coroutines.flow.Flow

@Dao
interface ContactPreferenceDao {

    @Query("SELECT * FROM contact_preferences ORDER BY updatedAt DESC")
    fun observeAllPreferences(): Flow<List<ContactPreferenceEntity>>

    @Query("SELECT * FROM contact_preferences WHERE normalizedPhone = :normalizedPhone LIMIT 1")
    fun observeByPhone(normalizedPhone: String): Flow<ContactPreferenceEntity?>

    @Query("SELECT * FROM contact_preferences WHERE normalizedPhone = :normalizedPhone LIMIT 1")
    suspend fun getByPhone(normalizedPhone: String): ContactPreferenceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(preference: ContactPreferenceEntity)

    @Query("UPDATE contact_preferences SET preferredTone = :tone, updatedAt = :updatedAt WHERE normalizedPhone = :normalizedPhone")
    suspend fun updatePreferredTone(
        normalizedPhone: String,
        tone: ReplyTone,
        updatedAt: Long = System.currentTimeMillis(),
    )

    @Query("DELETE FROM contact_preferences WHERE normalizedPhone = :normalizedPhone")
    suspend fun deleteByPhone(normalizedPhone: String)

    @Query("DELETE FROM contact_preferences")
    suspend fun deleteAll()

    /**
     * يسجل اختيار المستخدم لتصنيف معين لهذه الجهة، ويرفع التصنيف المختار
     * تلقائياً إلى السطور الأولى بناءً على تكرار الاستخدام.
     */
    @Transaction
    suspend fun recordCategorySelection(
        normalizedPhone: String,
        displayName: String,
        category: String,
        preferredTone: ReplyTone? = null,
    ) {
        val existing = getByPhone(normalizedPhone)
            ?: ContactPreferenceEntity(
                normalizedPhone = normalizedPhone,
                displayName = displayName,
                preferredTone = preferredTone ?: ReplyTone.FRIENDLY,
            )
        val updated = existing.withCategorySelected(
            category = category,
            newTone = preferredTone,
            updatedName = displayName,
        )
        upsert(updated)
    }
}
