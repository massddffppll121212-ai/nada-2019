package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.AutoReplyRuleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AutoReplyRuleDao {

    @Query("SELECT * FROM auto_reply_rules ORDER BY updatedAt DESC")
    fun observeAllRules(): Flow<List<AutoReplyRuleEntity>>

    @Query("SELECT * FROM auto_reply_rules WHERE isEnabled = 1 ORDER BY updatedAt DESC")
    fun observeEnabledRules(): Flow<List<AutoReplyRuleEntity>>

    @Query("SELECT * FROM auto_reply_rules WHERE isEnabled = 1")
    suspend fun getEnabledRulesSync(): List<AutoReplyRuleEntity>

    @Query("SELECT * FROM auto_reply_rules WHERE id = :id LIMIT 1")
    suspend fun getRuleById(id: Long): AutoReplyRuleEntity?

    @Query("SELECT * FROM auto_reply_rules WHERE normalizedPhone = :normalizedPhone AND isEnabled = 1")
    suspend fun getActiveRulesForPhone(normalizedPhone: String): List<AutoReplyRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rule: AutoReplyRuleEntity): Long

    @Update
    suspend fun update(rule: AutoReplyRuleEntity)

    @Query("UPDATE auto_reply_rules SET isEnabled = :isEnabled, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setEnabled(
        id: Long,
        isEnabled: Boolean,
        updatedAt: Long = System.currentTimeMillis(),
    )

    @Query("DELETE FROM auto_reply_rules WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM auto_reply_rules")
    suspend fun deleteAll()
}
